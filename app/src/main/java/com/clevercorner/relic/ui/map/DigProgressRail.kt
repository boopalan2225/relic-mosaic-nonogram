package com.clevercorner.relic.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.rememberChromeImage
import com.clevercorner.relic.ui.common.ProgressTrack
import com.clevercorner.relic.ui.common.heroFrameGradient
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlin.math.roundToInt

/**
 * How far out of the ground this dig is, and what finishing it pays.
 *
 * ### Why there is a bar here again
 *
 * There used to be one, it was deleted, and the reason it was deleted still
 * stands: *"the map itself is already the most honest progress bar in the
 * app -- the picture is the fraction"*, so a labelled bar restating it was
 * the same sentence told twice.
 *
 * What brings it back is the thing on the right. A bar next to a chest is
 * not a restatement of the picture, it is the distance to a **reward the
 * picture does not mention** -- [CoinEconomy.ExpeditionBonus], paid once, on
 * the plot that finishes the expedition. The fraction was always visible;
 * what it was *for* never was. The bar is the ruler between the two, which
 * is a job neither the picture nor the chest can do alone.
 *
 * Laid out as one rail rather than three widgets for the usual reason: the
 * label, the count and the bar are one sentence read left to right and then
 * down, and the chest is its full stop.
 */
@Composable
fun DigProgressRail(
    restored: Int,
    total: Int,
    bonus: Int,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val complete = total > 0 && restored >= total
    val fraction = if (total > 0) restored.toFloat() / total else 0f
    val announcement = stringResource(R.string.cd_progress, restored, total)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            // One announcement for the label, the count and the bar
            // together: they are three renderings of a single fact, and a
            // screen reader should hear it once.
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = announcement },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = stringResource(R.string.map_plots_cleared),
                    style = RelicTheme.type.progressLabel,
                    color = colors.heroOnSurfaceMuted,
                )
                Text(
                    text = stringResource(R.string.map_count, restored, total),
                    style = RelicTheme.type.progressLabel,
                    fontWeight = FontWeight.Bold,
                    // The count is the load-bearing fact on this rail, so
                    // it takes the full-strength ink while its own caption
                    // stays muted. Greying both would make the rail a
                    // footnote to a picture that is already finished.
                    color = colors.heroOnSurface,
                )
            }
            // This rail sits on ParchmentSheet's heroSurfaceGradient, the
            // same dark-teal card material ProgressTrack's own kdoc warns
            // about: the default teal fill measures under 1.3:1 against it
            // in dark mode and all but vanishes. Gold is the fill that
            // still shows up there -- same fix CurrentExpeditionCard uses.
            ProgressTrack(fraction, fillBrush = heroFrameGradient())
        }

        RewardChest(complete = complete, bonus = bonus)
    }
}

/**
 * The expedition bonus, as the box it comes in.
 *
 * The painted chest, plus the one thing a painting cannot do for itself: stay
 * quiet until it is earned. It sits plain while the dig is unfinished and is
 * lit from within once it is -- a chest that glows before it has been earned
 * is the interface telling a small lie, and this one has a hundred coins
 * riding on it.
 */
@Composable
private fun RewardChest(complete: Boolean, bonus: Int) {
    val colors = RelicTheme.colors
    val chest = rememberChromeImage(R.drawable.map_chest)
    val announcement = stringResource(
        if (complete) R.string.cd_dig_bonus_earned else R.string.cd_dig_bonus,
        bonus,
    )

    Canvas(
        modifier = Modifier
            .size(ChestSize)
            .clearAndSetSemantics { contentDescription = announcement },
    ) {
        if (complete) drawChestGlow(colors)
        drawChest(chest)
    }
}

/** Lamplight out of a chest that has been opened. Earned, so it is loud. */
private fun DrawScope.drawChestGlow(colors: RelicColors) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(colors.goldSoft.copy(alpha = GlowAlpha), Color.Transparent),
            center = center,
            radius = size.minDimension * GlowRadius,
        ),
        radius = size.minDimension * GlowRadius,
        center = center,
    )
}

/**
 * The chest, fitted to the canvas's width and centred, keeping its own
 * proportions -- the painting is not square and must not be made to be.
 */
private fun DrawScope.drawChest(chest: ImageBitmap) {
    val width = size.width.roundToInt()
    val height = (width * chest.height.toFloat() / chest.width).roundToInt()
    drawImage(
        image = chest,
        dstOffset = IntOffset(0, ((size.height - height) / 2f).roundToInt()),
        dstSize = IntSize(width, height),
        filterQuality = FilterQuality.High,
    )
}

private val ChestSize = 46.dp

private const val GlowAlpha = 0.55f
private const val GlowRadius = 0.62f
