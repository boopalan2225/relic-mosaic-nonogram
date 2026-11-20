package com.clevercorner.relic.data.art

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.clevercorner.relic.R

/**
 * The chrome worth decoding before anybody asks for it, in the order it is
 * needed, for **one theme at a time**.
 *
 * ### Tiers
 *
 * | Tier | Decoded | Contents |
 * | --- | --- | --- |
 * | [home] | before the splash leaves | everything Home paints -- ~10-11 MiB |
 * | [beyondHome] | right after, in the background | headers, map and puzzle frames -- ~13 MiB |
 *
 * The app's startup holds the splash until [home] is decoded, so Home's
 * first visible frame is complete: no late pathway, no logo popping in.
 * [beyondHome] then has the seconds the player spends reading Home to land
 * before the Map or a puzzle asks for it.
 *
 * ### Why only the current theme
 *
 * Both themes together are 34 MiB of ARGB_8888, and half of that is a theme
 * the player is not looking at. The other theme's set is decoded when the
 * theme actually changes (see `RelicNavHost`). That costs one short decode
 * on a deliberate tap in Settings, in exchange for ~14 MiB that would
 * otherwise sit resident for nothing.
 *
 * Every entry is a bitmap that used to be decoded on the main thread, in
 * composition, on the first frame of a screen transition. The logo,
 * shortcut art and laurels went through plain `painterResource`, which
 * caches nothing -- they were re-decoded every time Home was composed.
 */
object ChromeAssets {

    /** Everything Home draws. The splash waits for this tier. */
    fun home(dark: Boolean): IntArray = intArrayOf(
        if (dark) R.drawable.header_home_dark else R.drawable.header_home_light,
        if (dark) R.drawable.pathway_dark else R.drawable.pathway_light,
        if (dark) R.drawable.relic_logo_dark else R.drawable.relic_logo_light,
        R.drawable.shortcut_daily_dig,
        R.drawable.shortcut_museum,
        R.drawable.laurel_sprig_left,
        R.drawable.laurel_sprig_right,
    )

    /** The painted headers, the map and the puzzle board. Decoded right after [home]. */
    fun beyondHome(dark: Boolean): IntArray = intArrayOf(
        if (dark) R.drawable.header_expedition_dark else R.drawable.header_expedition_light,
        R.drawable.map_frame,
        R.drawable.map_tile_locked,
        R.drawable.map_badge_check,
        R.drawable.map_chest,
        R.drawable.map_connector,
        if (dark) R.drawable.puzzle_board_frame_dark else R.drawable.puzzle_board_frame_light,
        if (dark) R.drawable.puzzle_footer_dark else R.drawable.puzzle_footer_light,
    )
}

/**
 * The process-wide [ChromeImageCache].
 *
 * `compositionLocalOf` with a throwing default rather than
 * `staticCompositionLocalOf` with a null one: forgetting to provide it
 * should fail loudly at the first screen, not silently fall back to the
 * uncached path this whole class exists to avoid.
 */
val LocalChromeCache: ProvidableCompositionLocal<ChromeImageCache> = compositionLocalOf {
    error("No ChromeImageCache provided. Wrap the app in RelicTheme via RelicNavHost.")
}

/**
 * A chrome bitmap that survives leaving the screen.
 *
 * Drop-in for `ImageBitmap.imageResource(id)`, differing only in where the
 * bitmap is kept: the process, rather than this composition. See
 * [ChromeImageCache] for why that distinction was costing a 4-6 MB decode
 * on the main thread every time a screen was opened.
 */
@Composable
fun rememberChromeImage(@DrawableRes id: Int): ImageBitmap {
    val cache = LocalChromeCache.current
    val resources = LocalContext.current.resources
    return remember(cache, id) { cache.get(resources, id) }
}

/**
 * The same bitmap, wrapped for `Image`.
 *
 * Drop-in for `painterResource(id)` on a *bitmap* resource. Do not use it
 * for vectors: Compose already caches those properly in
 * `LocalImageVectorCache`, and routing one through here would rasterise it
 * at whatever size it first appeared at.
 */
@Composable
fun rememberChromePainter(@DrawableRes id: Int): Painter {
    val image = rememberChromeImage(id)
    return remember(image) { BitmapPainter(image) }
}
