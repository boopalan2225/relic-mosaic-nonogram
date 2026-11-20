package com.clevercorner.relic.ui.puzzle

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.rememberAmbientPulse
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlin.math.roundToInt

/**
 * Progress, as one gold track with a sparkle riding its leading edge.
 *
 * This replaced a course of individually-laid mosaic tesserae -- a nice
 * idea, but busier than a strip of header chrome should be: separate beds,
 * quarter posts, a partial tile at the front. A single continuous fill
 * reads in the half-second a player actually spends looking at it; the
 * twinkle is the one flourish kept from the old design, because a bare
 * capsule said nothing about this being a dig for buried gold.
 */
@Composable
fun ProgressSparkleBar(
    progress: Float,
    found: Int,
    target: Int,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val fraction = progress.coerceIn(0f, 1f)
    // Animated: a fill that jumps from one cell to the next should read as
    // the track *advancing*, not as a different bar appearing.
    //
    // Both of these stay wrapped. They are consumed only by `drawTrack`
    // inside the `Canvas` lambda below, so unwrapping them here would turn
    // a never-ending sparkle into a never-ending recomposition of this row.
    val shown = animateFloatAsState(targetValue = fraction, label = "puzzleProgress")
    val description = stringResource(R.string.puzzle_progress, (fraction * 100).roundToInt())

    // The thumb's highlight twinkles in bursts, through the shared helper:
    // it is decoration, so it honours "remove animations" (WCAG 2.2 SC
    // 2.2.2), and a player thinking over the board is the screen's normal
    // state -- it must not keep the GPU rendering full frames meanwhile.
    val shimmer = rememberAmbientPulse(
        periodMillis = SparklePeriodMs,
        label = "sparkle",
        from = SparkleDim,
        to = 1f,
        burstCycles = SparkleBurstCycles,
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(
            Modifier
                .weight(1f)
                .height(ThumbSize)
                .semantics { contentDescription = description },
        ) {
            drawTrack(shown.value, shimmer.value, colors)
        }

        Text(
            text = stringResource(R.string.puzzle_tiles, found, target),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.heroOnSurfaceMuted,
            maxLines = 1,
        )
    }
}

/** The track and its fill. Split out because a `Canvas` lambda is not a composable scope. */
private fun DrawScope.drawTrack(fraction: Float, shimmer: Float, colors: RelicColors) {
    // The canvas is as tall as the thumb; the track is a slim channel
    // running through the middle of it. Giving the thumb its own room is
    // what lets it stand proud of the track instead of being a slightly
    // brighter patch of it.
    val trackHeight = size.height * TrackShare
    val trackTop = (size.height - trackHeight) / 2f
    val corner = CornerRadius(trackHeight / 2f)
    val inset = size.height / 2f

    // The empty channel, sunk into the plaque the same way the lamps and
    // the toolbar's chrome read as recessed rather than floating.
    drawRoundRect(
        color = colors.heroOnSurfaceMuted.copy(alpha = ChannelAlpha),
        topLeft = Offset(0f, trackTop),
        size = Size(size.width, trackHeight),
        cornerRadius = corner,
    )

    if (fraction > 0f) {
        clipRect(right = size.width * fraction) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(colors.goldSoft, colors.gold)),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = corner,
            )
        }
    }

    drawThumb(
        // Clamped so the thumb never pokes past either end of the track --
        // at zero it sits on the start post, which also gives an untouched
        // plot something to show besides an empty channel.
        center = Offset((size.width * fraction).coerceIn(inset, size.width - inset), size.height / 2f),
        radius = size.height / 2f,
        colors = colors,
        shimmer = shimmer,
    )
}

/**
 * The leading edge: a single gold tessera, set on edge.
 *
 * This was a four-point twinkle in `goldSoft` drawn straight onto the
 * gold fill -- pale gold on gold, at the one point of the bar the eye is
 * meant to find. It was invisible against the fill it rode on and nearly
 * invisible against the parchment ahead of it.
 *
 * A tessera instead, because that is what this bar is counting: a
 * diamond of the plaque's own gold, ringed in the deep frame colour so it
 * holds an edge against gold behind it *and* parchment in front of it,
 * with a cream chip at its heart. [shimmer] is kept, but moved onto the
 * chip -- the tile is a solid object and should not breathe; the light
 * coming off it should.
 */
private fun DrawScope.drawThumb(center: Offset, radius: Float, colors: RelicColors, shimmer: Float) {
    rotate(degrees = 45f, pivot = center) {
        val side = radius * 1.44f
        val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
        val tile = Size(side, side)
        val corner = CornerRadius(side * 0.18f)

        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(colors.heroFrameHighlight, colors.gold),
                startY = topLeft.y,
                endY = topLeft.y + side,
            ),
            topLeft = topLeft,
            size = tile,
            cornerRadius = corner,
        )
        drawRoundRect(
            color = colors.heroFrameDeep,
            topLeft = topLeft,
            size = tile,
            cornerRadius = corner,
            style = Stroke(width = radius * 0.16f),
        )
    }

    drawCircle(
        color = colors.heroSurfaceHighlight.copy(alpha = shimmer),
        radius = radius * 0.26f,
        center = center,
    )
}

/** The thumb's diameter, and so the canvas's height. */
private val ThumbSize = 18.dp

/** How much of that height the channel itself takes. Slim: a status line, not a tile course. */
private const val TrackShare = 0.45f
private const val ChannelAlpha = 0.22f

private const val SparklePeriodMs = 850

/** The highlight's resting alpha, and the dim end of each twinkle. */
private const val SparkleDim = 0.6f

/** Twinkles per ambient beat. */
private const val SparkleBurstCycles = 2
