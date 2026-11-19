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
 * The chrome worth decoding before anybody asks for it.
 *
 * Every entry is a full-bleed WebP of a megabyte or more once unpacked, and
 * every one of them is on a path the player takes within seconds of launch.
 * The small glyphs are deliberately absent -- `laurel_sprig_*` and the
 * shortcut icons are a few KB each and decode faster than the branch that
 * would skip them.
 *
 * Both themes are listed. The pair is ~11 MB decoded, which sounds like a
 * lot until you notice the alternative is decoding 5.4 MB *on the main
 * thread, mid-transition* the first time somebody flips the theme switch.
 */
object ChromeAssets {
    val PREWARM = intArrayOf(
        R.drawable.header_home_light,
        R.drawable.header_home_dark,
        R.drawable.header_expedition_light,
        R.drawable.header_expedition_dark,
        R.drawable.map_frame,
        R.drawable.map_tile_locked,
        R.drawable.map_badge_check,
        R.drawable.map_chest,
        R.drawable.map_connector,
        R.drawable.puzzle_board_frame_light,
        R.drawable.puzzle_board_frame_dark,
        R.drawable.puzzle_footer_light,
        R.drawable.puzzle_footer_dark,
        R.drawable.pathway_light,
        R.drawable.pathway_dark,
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
