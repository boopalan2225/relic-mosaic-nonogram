package com.clevercorner.relic.data.art

import androidx.compose.runtime.Stable
import android.content.res.Resources
import android.os.Process
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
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
 * | `header_home_dark` | 1199x1312 | 6.0 MiB |
 * | `puzzle_board_frame_*` | 1011x1346 | 5.2 MiB each |
 * | `map_frame` | 1060x1085 | 4.4 MiB |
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
 * - [prewarm] decodes a tier of [ChromeAssets] off the main thread.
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

    /** One monitor per resource id, so a decode of one asset never blocks another. */
    private val decodeLocks = ConcurrentHashMap<Int, Any>()

    /**
     * The decoded bitmap for [id], decoding it now if [prewarm] has not
     * already.
     *
     * A hit is a lock-free map read, which is the case the startup gate and
     * the tiered prewarm exist to guarantee. On a miss the caller decodes
     * under [id]'s monitor -- and if the prewarm is *already* decoding [id]
     * on IO, the caller waits for that decode instead of starting a second
     * one. Waiting for work already in flight is always shorter than doing
     * all of it again, and it stops two threads holding two copies of the
     * same 6 MiB bitmap.
     */
    fun get(resources: Resources, @DrawableRes id: Int): ImageBitmap =
        decoded[id] ?: decodeOnce(resources, id)

    /**
     * Decodes [ids] off the main thread, in order, skipping anything already
     * resident.
     *
     * Failures are swallowed on purpose: a prewarm is an optimisation, and
     * a missing resource should surface at the call site that actually
     * needs it, not as a crash during startup.
     *
     * @param background run at background thread priority. For work nobody is
     *   waiting on (the tier after Home), so it yields the CPU to the UI and
     *   render threads instead of competing with them. A trace on a Galaxy
     *   M31s showed two 80-90 ms decodes and the GC pass they provoked landing
     *   on top of the first screen transition, on a CPU with few fast cores.
     *   Leave it false for the tier the splash screen is waiting for.
     */
    suspend fun prewarm(ids: IntArray, background: Boolean = false) = withContext(io) {
        // The pool's threads are shared, so whatever priority is set here must be
        // put back, or every later job on this thread would inherit it.
        val original = Process.getThreadPriority(Process.myTid())
        if (background) Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        try {
            for (id in ids) {
                if (decoded.containsKey(id)) continue
                runCatching { decodeOnce(resources, id) }
                // A decode is the unit of work; between two of them, let anything
                // more urgent run. Free when nothing else is waiting.
                if (background) yield()
            }
        } finally {
            if (background) Process.setThreadPriority(original)
        }
    }

    private fun decodeOnce(resources: Resources, @DrawableRes id: Int): ImageBitmap =
        synchronized(decodeLocks.getOrPut(id) { Any() }) {
            decoded[id] ?: BitmapDecoding.decodeResource(resources, id).also { decoded[id] = it }
        }

    /** Resident bytes, for the memory gate and for logging. */
    fun residentBytes(): Int = decoded.values.sumOf { it.width * it.height * 4 }

    /** Hard reset for serious memory pressure. The next [get] re-decodes. */
    fun releaseAll() = decoded.clear()
}
