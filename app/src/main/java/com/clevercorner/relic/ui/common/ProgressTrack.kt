package com.clevercorner.relic.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The app's progress bar: a gold-rimmed track with a teal fill.
 *
 * Drawn by hand rather than with `LinearProgressIndicator`, which spent
 * three overrides being argued out of its own opinions (a stop indicator, a
 * gap that reads as a crack on an 11dp pill, its own rounding) before it
 * drew what the concept shows. Two boxes and an outline is less code than
 * the configuration was.
 *
 * The outline is the point of it: an unfilled track with no border
 * disappears into a parchment card, and the bar then has no visible extent
 * to be a fraction *of*.
 *
 * Lifted out of Home's expedition card when the map grew a progress rail of
 * its own. Two hand-built bars is how one of them ends up 2dp taller with a
 * different rim and a screen reader announcement the other one suppresses.
 *
 * Always silent to accessibility services. Every caller states the same
 * fact in words immediately above it, and a screen reader does not need
 * "progress bar, thirty-one percent" straight after "11 of 36 plots".
 * A bar that is the *only* statement of its own progress should not use
 * this; it should say so out loud.
 *
 * @param fillBrush the filled portion's paint. Defaults to
 *   [heroAccentGradient] (the CTA teal), which is the right call on
 *   parchment or any other flat page background. A caller drawing this
 *   directly on top of [heroSurfaceGradient] -- the hero card itself --
 *   should pass [heroFrameGradient] instead: the CTA teal and the hero
 *   card's own dark-teal fill sit too close in luminance in dark mode
 *   (measuring under 1.3:1), so the "filled" half of the bar all but
 *   vanishes into the card behind it. See [CurrentExpeditionCard] for the
 *   one caller that needs this.
 */
@Composable
fun ProgressTrack(fraction: Float, modifier: Modifier = Modifier, fillBrush: Brush = heroAccentGradient()) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(50)

    Box(
        modifier
            .fillMaxWidth()
            .height(ProgressHeight)
            .clip(shape)
            .background(colors.heroFrame.copy(alpha = TrackFillAlpha))
            .border(1.dp, colors.heroFrame, shape)
            .clearAndSetSemantics { },
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(ProgressHeight)
                .clip(shape)
                .background(fillBrush),
        )
    }
}

private const val TrackFillAlpha = 0.22f
private val ProgressHeight = 11.dp
