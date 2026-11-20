package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.data.art.rememberChromePainter
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The Relic wordmark: the painted logo asset, light or dark to match the
 * resolved theme.
 *
 * This used to be a vector stand-in -- serif text with a drawn temple and
 * laurel glyphs -- because the painted artwork did not exist. It does now, so
 * the stand-in is gone rather than kept around as a fallback nobody would
 * ever see. (The temple and laurel *glyphs* survive on their own merits: the
 * Museum tab icon and the map's CTA flourishes still draw them.)
 *
 * The asset carries its own "PUZZLE EXPEDITIONS" ribbon, which is why Home no
 * longer prints a tagline underneath it.
 *
 * ### Sized by width, not height
 *
 * It was pinned to a fixed `104.dp` height, on the reasoning that the light
 * and dark masters differ in aspect ratio by about two percent and a fixed
 * height keeps the header's vertical rhythm identical across themes.
 *
 * True, and beside the point: the concept sizes the logo *against the screen*
 * -- it occupies a little over half the width on every device -- and a fixed
 * height cannot express that. At 104dp the mark spans about 55% of a 412dp
 * phone and about 63% of a 360dp one, which is the wrong direction entirely:
 * the narrower the screen, the more of it the logo eats.
 *
 * So width leads, bounded at both ends, and the two-percent ratio difference
 * now lands on the height instead. That is a ~2dp disagreement between
 * themes in a band of about 300dp, which nobody will ever see, and it buys a
 * mark that holds its proportion of the screen on every device.
 */
@Composable
fun RelicWordmark(
    modifier: Modifier = Modifier,
    widthFraction: Float = WordmarkWidthFraction,
    widthFloor: Dp = WordmarkMinWidth,
    widthCeiling: Dp = WordmarkMaxWidth,
) {
    // The arithmetic is done here rather than expressed as a modifier
    // chain, because the obvious chain is a trap in both directions:
    // `fillMaxWidth(f).widthIn(...)` lets the exact width from the first
    // modifier swallow the bounds in the second, and `widthIn(...)
    // .fillMaxWidth(f)` makes the ceiling shrink the mark on a wide screen
    // by capping the width the fraction is taken *of*. One `coerceIn` says
    // the intended thing once.
    BoxWithConstraints(modifier) {
        val available = this@BoxWithConstraints.maxWidth
        val width = (available * widthFraction)
            .coerceIn(widthFloor, widthCeiling)
            .coerceAtMost(available)

        Image(
            painter = rememberChromePainter(
                if (RelicTheme.isDark) R.drawable.relic_logo_dark else R.drawable.relic_logo_light
            ),
            // It is an image *of text*, so it gets that text as its
            // alternative rather than being hidden from screen readers.
            contentDescription = stringResource(R.string.app_name),
            // Fit, not FillWidth: the width is already decided, and the
            // asset's own ratio is left to settle the height.
            contentScale = ContentScale.Fit,
            modifier = Modifier.width(width),
        )
    }
}

/**
 * Share of the available width the wordmark occupies.
 *
 * Measured off the concept, where the mark spans 52-56% of the panel.
 */
const val WordmarkWidthFraction = 0.54f

/**
 * Floor and ceiling on that fraction.
 *
 * The floor keeps the mark legible on a small or split-screen window; the
 * ceiling stops a tablet from rendering a 400dp logo, where the band would
 * become a billboard and the rest of Home an afterthought.
 */
val WordmarkMinWidth = 120.dp
val WordmarkMaxWidth = 190.dp
