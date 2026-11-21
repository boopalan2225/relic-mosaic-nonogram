package com.clevercorner.relic.data.art

import androidx.compose.runtime.Stable
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.clevercorner.relic.domain.model.ArtAsset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Loads expedition artwork, under the memory rules in section 6.
 *
 * The shape of the problem: a full artwork decodes to about **6.3 MiB** of
 * ARGB_8888 (1254 x 1254 x 4, and the 1024 x 1536 portrait works out the same).
 * Six of those resident at once is 38 MiB of pure waste, since the player can
 * only ever look at one expedition.
 *
 * So the policy is blunt and easy to reason about:
 *
 * - **Exactly one** full artwork is retained, ever. Asking for a different one
 *   drops the previous.
 * - Thumbnails live in a byte-bounded LRU and are decoded downsampled, never
 *   full size.
 * - Every decode happens on [Dispatchers.IO]. A 6 MiB decode on the main thread
 *   is roughly 30 dropped frames.
 *
 * This is why there is no Coil or Glide here. A general image cache is built to
 * *keep* things, and the requirement is to *not* keep things.
 *
 * Nothing is ever `recycle()`d. A recycled bitmap that Compose is still drawing
 * crashes the process, and the window where that can happen is exactly the
 * screen transition where artwork gets swapped. Dropping the reference lets the
 * GC reclaim it once the last frame using it is gone — slightly later, always safe.
 */
/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class ArtImageCache(
    private val assets: AssetManager,
    private val thumbnailBudgetBytes: Int = DEFAULT_THUMBNAIL_BUDGET_BYTES,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    private val fullArtLock = Mutex()
    private var residentId: String? = null
    private var residentArt: ImageBitmap? = null

    private val thumbnails = object : LruCache<String, ImageBitmap>(thumbnailBudgetBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.estimatedBytes()
    }

    /**
     * The full-resolution artwork, decoded at native size.
     *
     * Native size is not negotiable: the board magnifies a single plot to fill
     * the screen, so every source pixel is already spoken for. Downsampling
     * here would spend the sharpness budget that section 6 is worried about.
     *
     * The lock serialises decodes, which also collapses the common double
     * request — map and reveal screen both wanting the same image at once.
     */
    suspend fun fullArtwork(asset: ArtAsset): ImageBitmap = fullArtLock.withLock {
        residentArt?.let { cached -> if (residentId == asset.id) return@withLock cached }

        // Drop the outgoing artwork *before* decoding the incoming one, so peak
        // usage is one artwork plus change rather than two.
        residentId = null
        residentArt = null

        val decoded = decode(asset.path, sampleSize = 1)
        residentId = asset.id
        residentArt = decoded
        decoded
    }

    /**
     * A downsampled image for list and card use.
     *
     * [targetWidthPx] should be the real on-screen width in physical pixels.
     * Decoding a 512px thumbnail for a 120px card wastes 16x the memory, and
     * on a Collection screen showing six of them that actually adds up.
     */
    suspend fun thumbnail(asset: ArtAsset, targetWidthPx: Int): ImageBitmap {
        require(targetWidthPx > 0) { "Target width must be positive, got $targetWidthPx" }
        val key = "${asset.id}@$targetWidthPx"
        thumbnails.get(key)?.let { return it }

        val sampleSize = sampleSizeFor(asset.size.width, targetWidthPx)
        val decoded = decode(asset.thumbnailPath, sampleSize)
        thumbnails.put(key, decoded)
        return decoded
    }

    /**
     * Releases the resident artwork, whoever it belongs to. For memory
     * pressure: `onTrimMemory` and [releaseAll].
     *
     * Thumbnails survive: they are small, and they are exactly what the user
     * sees first when they come back.
     */
    fun releaseFullArtwork() {
        residentId = null
        residentArt = null
    }

    /**
     * Releases the resident artwork only if it is still [assetId]'s. For a
     * screen that is going away.
     *
     * Keyed, because screens are cleared *after* the next one has loaded: a
     * map leaving for a sibling map would otherwise throw away the sibling's
     * freshly decoded artwork. And skipped outright while a decode holds the
     * lock -- that decode is about to replace the resident image anyway, and
     * if it is decoding [assetId] again then somebody still wants it.
     */
    fun releaseFullArtwork(assetId: String) {
        if (!fullArtLock.tryLock()) return
        try {
            if (residentId == assetId) releaseFullArtwork()
        } finally {
            fullArtLock.unlock()
        }
    }

    /** Hard reset for serious memory pressure. */
    fun releaseAll() {
        releaseFullArtwork()
        thumbnails.evictAll()
    }

    /** Resident bytes, for logging and the M4 memory gate. */
    fun residentBytes(): Int = (residentArt?.estimatedBytes() ?: 0) + thumbnails.size()

    private suspend fun decode(path: String, sampleSize: Int): ImageBitmap = withContext(io) {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = sampleSize
            // Assets carry no density, so density scaling would be a guess that
            // silently resizes the image out from under the tile geometry.
            inScaled = false
        }
        val bitmap = assets.open(path).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: error("Could not decode artwork asset '$path'")
        bitmap.asImageBitmap()
    }

    private companion object {
        /** Enough for the collection cards on screen at once at typical phone sizes. */
        const val DEFAULT_THUMBNAIL_BUDGET_BYTES = 4 * 1024 * 1024

        /**
         * Largest power-of-two downsample that still covers the target width.
         * BitmapFactory rounds non-powers down to one anyway, so we may as well
         * be explicit about it.
         */
        fun sampleSizeFor(sourceWidth: Int, targetWidth: Int): Int {
            var sample = 1
            while (sourceWidth / (sample * 2) >= targetWidth) sample *= 2
            return sample
        }

        fun ImageBitmap.estimatedBytes(): Int = width * height * 4
    }
}
