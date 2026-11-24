package com.clevercorner.relic.data.art

import android.content.res.AssetManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * One decoder for every picture in the app, so the decoding decision lives
 * in one place rather than in each cache.
 *
 * ## Why this is plain `BitmapFactory`, and not hardware bitmaps
 *
 * Hardware bitmaps (`ImageDecoder.ALLOCATOR_HARDWARE`) were tried here, and
 * they are the textbook memory optimisation: one copy in graphics memory
 * instead of a heap copy *plus* a GPU texture. On paper it halves the cost
 * of the app's biggest allocations.
 *
 * Measured on a Galaxy M31s (Exynos 9611, Mali-G72, API 31), it did the
 * opposite of what it promised: cold start went from roughly 600-750 ms to
 * 1200-1400 ms. The splash is held until Home's artwork is decoded, and a
 * hardware allocation on that driver is a slow synchronous round-trip to
 * the GPU for every one of the dozens of frames and headers decoded at
 * startup. The memory it saves is real but irrelevant to a player; the
 * second it costs is not.
 *
 * So this stays on the path that was already fast. If memory ever becomes
 * the actual problem -- an out-of-memory crash in Crashlytics, not a
 * theory -- the right lever is a smaller decode (downsampling the chrome)
 * or fewer resident frames, and the thing to do first is measure it on the
 * slowest phone in the hands of a real player, not on an emulator.
 */
internal object BitmapDecoding {

    /**
     * Decodes an asset, downsampled by [sampleSize].
     *
     * [sampleSize] is a power of two, as `BitmapFactory` has always wanted.
     */
    fun decodeAsset(assets: AssetManager, path: String, sampleSize: Int): ImageBitmap {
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
        return bitmap.asImageBitmap()
    }

    /** Decodes a drawable resource. Chrome: frames, headers, plaques, pathways. */
    fun decodeResource(resources: Resources, @DrawableRes id: Int): ImageBitmap {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeResource(resources, id, options)
            ?: error("Could not decode drawable resource $id")
        return bitmap.asImageBitmap()
    }
}
