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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.ProgressTrack
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme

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
            ProgressTrack(fraction)
        }

        RewardChest(complete = complete, bonus = bonus)
    }
}

/**
 * The expedition bonus, as the box it comes in.
 *
 * Painted on a `Canvas` rather than added to `Glyphs.kt`, and the split is
 * the one that file already draws: a glyph is a 16dp line mark that takes a
 * single tint, and this is a small *object* with four materials and a light
 * source. The laurel sprigs on the CTA are the same call made the other way
 * -- when a thing needs highlights it stops being an icon.
 *
 * Shut until the dig is finished, then lit from within. A chest that looks
 * open before it has been earned is the interface telling a small lie, and
 * this one has a hundred coins riding on it.
 */
@Composable
private fun RewardChest(complete: Boolean, bonus: Int) {
    val colors = RelicTheme.colors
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
        drawChest(colors, complete)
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
 * The chest: a shadow, a barrelled lid, a body, two straps and a clasp.
 *
 * Every measurement is a fraction of the canvas, so the same drawing serves
 * a 46dp rail and whatever size a future reward screen wants, and nothing
 * here needs a density to reason about.
 */
private fun DrawScope.drawChest(colors: RelicColors, lit: Boolean) {
    val w = size.width
    val h = size.height
    val wood = colors.accent
    val woodLit = lerp(wood, Color.White, WoodCrownLift)
    val woodDeep = lerp(wood, Color.Black, WoodShade)
    val band = if (lit) lerp(colors.gold, Color.White, BandLitLift) else colors.gold

    // The ground it stands on. Without it the chest floats next to the bar
    // instead of sitting at the end of it.
    drawOval(
        color = Color.Black.copy(alpha = ChestShadowAlpha),
        topLeft = Offset(w * 0.12f, h * 0.84f),
        size = Size(w * 0.76f, h * 0.12f),
    )

    // A barrelled lid, drawn as two quadratics over a straight base. A
    // rounded rectangle was tried and reads as a loaf: the curve has to be
    // continuous across the top for the lid to look bent rather than
    // merely softened at the corners.
    val lid = Path().apply {
        moveTo(w * 0.07f, h * 0.47f)
        quadraticTo(w * 0.07f, h * 0.17f, w * 0.5f, h * 0.17f)
        quadraticTo(w * 0.93f, h * 0.17f, w * 0.93f, h * 0.47f)
        close()
    }
    drawPath(
        path = lid,
        brush = Brush.verticalGradient(
            colors = listOf(woodLit, wood),
            startY = h * 0.17f,
            endY = h * 0.47f,
        ),
    )

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(wood, woodDeep),
            startY = h * 0.5f,
            endY = h * 0.86f,
        ),
        topLeft = Offset(w * 0.07f, h * 0.5f),
        size = Size(w * 0.86f, h * 0.36f),
    )

    // Two iron straps over the whole chest, and the band that closes the
    // lid onto the body. Drawn after both so they read as metal laid over
    // timber rather than inlay flush with it.
    for (strapLeft in listOf(0.2f, 0.66f)) {
        drawRect(
            color = band,
            topLeft = Offset(w * strapLeft, h * 0.2f),
            size = Size(w * 0.14f, h * 0.66f),
        )
    }
    drawRect(
        color = band,
        topLeft = Offset(w * 0.07f, h * 0.44f),
        size = Size(w * 0.86f, h * 0.1f),
    )

    drawRect(
        color = band,
        topLeft = Offset(w * 0.42f, h * 0.42f),
        size = Size(w * 0.16f, h * 0.2f),
    )
    drawCircle(
        color = woodDeep,
        radius = w * 0.035f,
        center = Offset(w * 0.5f, h * 0.53f),
    )

    // One lit edge along the crown, which is the whole of what makes the
    // lid curve. The outline underneath keeps the chest off a parchment
    // sheet that is very nearly the colour of its own highlights.
    drawPath(
        path = lid,
        color = woodDeep.copy(alpha = ChestOutlineAlpha),
        style = Stroke(w * ChestOutlineRatio),
    )
    drawLine(
        color = lerp(woodLit, Color.White, CrownHighlightLift),
        start = Offset(w * 0.3f, h * 0.22f),
        end = Offset(w * 0.62f, h * 0.2f),
        strokeWidth = w * ChestOutlineRatio,
    )
}

private val ChestSize = 46.dp

private const val WoodCrownLift = 0.2f
private const val WoodShade = 0.4f
private const val BandLitLift = 0.25f
private const val CrownHighlightLift = 0.45f

private const val ChestShadowAlpha = 0.22f
private const val ChestOutlineAlpha = 0.55f
private const val ChestOutlineRatio = 0.045f

private const val GlowAlpha = 0.55f
private const val GlowRadius = 0.62f
