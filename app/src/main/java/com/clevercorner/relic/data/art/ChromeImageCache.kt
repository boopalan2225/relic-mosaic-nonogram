package com.clevercorner.relic.data.art

import androidx.compose.runtime.Stable
import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Decoded chrome: the frames, headers, plaques and pathways in `res/`.
 *
 * ## Why this exists when Compose already has `painterResource`
 *
 * It does not cache. Verified against `androidx.compose.ui:ui-android`
 * sources -- vectors get a real cache (`LocalImageVectorCache`), bitmaps get
 * only a `remember`:
 *
 * ```kotlin
 * // ImageResources.android.kt
 * return remember(key) { imageResource(resources, id) }
 *
 * // PainterResources.android.kt
 * val imageBitmap = remember(path, id, context.theme) { loadImageBitmapResource(...) }
 * ```
 *
 * `remember` is scoped to the composition. **Leave the screen, lose the
 * bitmap.** It falls through to `Resources.getDrawable`, whose own cache
 * holds `WeakReference<ConstantState>` -- so a re-decode happens whenever
 * the GC has been through, which is to say unpredictably.
 *
 * That matters here more than it would in most apps, because this app's
 * chrome is enormous:
 *
 * | Asset | Pixels | ARGB_8888 |
 * | --- | --- | --- |
 * | `header_home_dark` | 1199x1312 | 6.3 MB |
 * | `puzzle_board_frame_*` | 1011x1346 | 5.4 MB each |
 * | `map_frame` | 1060x1085 | 4.6 MB |
 *
 * Those decodes were happening **synchronously, on the main thread, inside
 * composition** -- which is to say on the first frame of a screen
 * transition. That is the mechanism by which the outgoing screen appeared
 * to freeze mid-fade rather than animating cleanly.
 *
 * ## The policy
 *
 * The opposite of [ArtImageCache]'s, and deliberately so. Artwork is
 * per-expedition, megabytes each, and only one can be looked at -- so that
 * cache is built to *not keep* things. Chrome is a small fixed set shared
 * by every screen, so this one is built to **keep all of it**, and to have
 * decoded it before anybody asks.
 *
 * - [prewarm] decodes the whole set once at startup, on [Dispatchers.IO].
 * - [get] is then a hash lookup on the main thread, not a decode.
 * - [releaseAll] drops the lot on real memory pressure; the next [get]
 *   simply decodes again.
 *
 * Nothing is ever `recycle()`d, for the same reason [ArtImageCache] does
 * not: a recycled bitmap that Compose is still drawing crashes the process,
 * and the window for that is exactly a screen transition.
 */
/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class ChromeImageCache(
    private val resources: Resources,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    private val decoded = ConcurrentHashMap<Int, ImageBitmap>()

    /**
     * The decoded bitmap for [id], decoding it now if [prewarm] has not
     * already.
     *
     * `ConcurrentHashMap` rather than a lock: a duplicate decode on a cold
     * miss is wasteful but harmless, where blocking the main thread behind
     * another thread's 6 MB decode is the exact stall this class exists to
     * remove.
     */
    fun get(resources: Resources, @DrawableRes id: Int): ImageBitmap =
        decoded.getOrPut(id) { ImageBitmap.imageResource(resources, id) }

    /**
     * Decodes [ids] off the main thread.
     *
     * Called once from `RelicApplication`, so that by the time the player
     * has read the Home screen the Map's frame and the Puzzle's plaque are
     * already in memory and arriving there costs a blit rather than a
     * 4-6 MB libwebp decode.
     *
     * Failures are swallowed on purpose: a prewarm is an optimisation, and
     * a missing resource should surface at the call site that actually
     * needs it, not as a crash during startup.
     */
    suspend fun prewarm(ids: IntArray) = withContext(io) {
        for (id in ids) {
            if (decoded.containsKey(id)) continue
            runCatching { ImageBitmap.imageResource(resources, id) }
                .onSuccess { decoded[id] = it }
        }
    }

    /** Resident bytes, for the memory gate and for logging. */
    fun residentBytes(): Int = decoded.values.sumOf { it.width * it.height * 4 }

    /** Hard reset for serious memory pressure. The next [get] re-decodes. */
    fun releaseAll() = decoded.clear()
}
