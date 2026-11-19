package com.clevercorner.relic.ui.map

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.theme.RelicColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The marks a plot can wear on this board: the lamp over the open one, and
 * the seal (and the thread between seals) on a finished one. The stone tile on
 * a locked plot is just [drawBitmap]. The ground they sit on is `groutColor`;
 * the picture they sit over is the artwork.
 */

/**
 * The one open dig: a window onto the mosaic under the lamp.
 *
 * Three jobs, in drawing order:
 *
 * 1. **The halo** finds this plot across a board of near-identical tiles.
 *    Three concentric strokes with falling alpha rather than a blur --
 *    Compose has no cheap blur on a `Canvas`, and three strokes at quadratic
 *    falloff is indistinguishable from one at this radius.
 * 2. **The peek** shows the plot's own piece of the mosaic, dimmed. It is the
 *    promise of the screen made visible: *this* is what you are about to
 *    uncover. Only the open plot gets one, so it is a reward for being next
 *    and not a preview of the whole picture.
 * 3. **The frame** survives when the halo is lost against bright artwork.
 *
 * **Two golds, deliberately.** The frame is `gold`, a dark bronze in light and
 * a bright leaf in dark, so it always has an edge against pale stone. The
 * lamplight is `goldSoft`, the *same bright value in both themes*, so it
 * always has an edge against dark earth.
 *
 * [started] adds a single pip marking saved work -- the only difference a
 * part-finished puzzle is allowed to make; the patch stays buried until the
 * puzzle is actually solved.
 *
 * Drawn in its own pass, after every tile: tiles are painted row by row over
 * an opaque grout, so a halo drawn during that pass is painted over by
 * whichever neighbours come later.
 */
internal fun DrawScope.drawOpenDig(
    block: Rect,
    metrics: TileMetrics,
    colors: RelicColors,
    lampPhase: Float,
    started: Boolean,
    artwork: ImageBitmap?,
    placement: ArtPlacement,
) {
    val corner = CornerRadius(metrics.corner)
    val lamp = OpenDigHaloAlpha * (1f - LampSwing + LampSwing * lampPhase)
    for (step in HaloSteps downTo 1) {
        val spread = metrics.ring * step * HaloSpread
        val halo = block.inflate(spread)
        drawRoundRect(
            color = colors.goldSoft.copy(alpha = lamp / (step * step)),
            topLeft = halo.topLeft,
            size = halo.size,
            cornerRadius = CornerRadius(corner.x + spread),
            style = Stroke(metrics.ring * 2f),
        )
    }

    clipPath(Path().apply { addRoundRect(RoundRect(block, corner)) }) {
        if (artwork != null) {
            drawArtwork(artwork, placement)
            drawRect(Color.Black.copy(alpha = PeekDim), block.topLeft, block.size)
        }
        drawRect(colors.goldSoft.copy(alpha = OpenDigWashAlpha), block.topLeft, block.size)
    }

    // A frame set *onto* the plot rather than a stroke around it. Hugging the
    // outline put it hard against the grout, so the lit plot lost its own
    // edge. Pulled inboard by half its width it reads as the marker it is:
    // this one is open, and here is where to press.
    val rim = metrics.ring * OpenDigRimScale
    val frame = block.deflate(rim / 2f)
    val frameCorner = CornerRadius((corner.x - rim / 2f).coerceAtLeast(0f))
    drawRoundRect(
        color = colors.gold,
        topLeft = frame.topLeft,
        size = frame.size,
        cornerRadius = frameCorner,
        style = Stroke(rim),
    )
    // The one lit edge inside the frame: the difference between a drawn
    // rectangle and a piece of metal.
    val inner = frame.deflate(rim * 0.8f)
    drawRoundRect(
        color = colors.goldSoft.copy(alpha = OpenDigSheenAlpha),
        topLeft = inner.topLeft,
        size = inner.size,
        cornerRadius = CornerRadius((frameCorner.x - rim * 0.8f).coerceAtLeast(0f)),
        style = Stroke(metrics.hairline),
    )

    if (started) drawCircle(colors.gold, metrics.pip, block.center)
}

/**
 * Where a finished plot's seal sits: its top-right corner.
 *
 * In the corner rather than the centre because the patch is the reward. A
 * centred seal at any legible size lands on whatever the artwork put in the
 * middle of that plot -- an eye, a hand -- and twelve of them turn the
 * uncovered picture into a checklist. Shared with [drawConnector], which
 * joins one seal's centre to the next.
 */
internal fun badgeCentre(patch: Rect, metrics: TileMetrics): Offset {
    val inset = metrics.badge * BadgeInsetScale
    return Offset(patch.right - inset, patch.top + inset)
}

/** The seal on a finished plot, with a soft shadow so it lifts off bright art. */
internal fun DrawScope.drawRestoredBadge(badge: ImageBitmap, centre: Offset, metrics: TileMetrics) {
    val size = metrics.badge * BadgeDiameterScale
    drawCircle(
        color = Color.Black.copy(alpha = SealShadowAlpha),
        radius = size / 2f,
        center = centre + Offset(0f, metrics.badge * SealDropScale),
    )
    drawBitmap(badge, Rect(centre - Offset(size / 2f, size / 2f), Size(size, size)))
}

/**
 * The gold bar between two neighbouring seals.
 *
 * Only ever drawn between plots that are both finished and share an edge, so
 * the line is always axis-aligned: a vertical one is the horizontal image
 * turned a quarter, about the middle of the span. Drawn before the seals, so
 * each seal sits on the end of its bars rather than the bars crossing it.
 */
internal fun DrawScope.drawConnector(bar: ImageBitmap, from: Offset, to: Offset, thickness: Float) {
    val vertical = abs(to.y - from.y) > abs(to.x - from.x)
    val length = if (vertical) abs(to.y - from.y) else abs(to.x - from.x)
    val middle = Offset((from.x + to.x) / 2f, (from.y + to.y) / 2f)
    withTransform({ if (vertical) rotate(QuarterTurn, middle) }) {
        drawImage(
            image = bar,
            dstOffset = IntOffset((middle.x - length / 2f).roundToInt(), (middle.y - thickness / 2f).roundToInt()),
            dstSize = IntSize(length.roundToInt(), thickness.roundToInt()),
            filterQuality = FilterQuality.High,
        )
    }
}

/** [image] stretched over [rect], on whole pixels, sampled smoothly. */
internal fun DrawScope.drawBitmap(image: ImageBitmap, rect: Rect) {
    drawImage(
        image = image,
        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        filterQuality = FilterQuality.High,
    )
}

/** How dark the peek is held, so the frame and halo stay the brightest thing on it. */
private const val PeekDim = 0.3f

private const val OpenDigWashAlpha = 0.18f
private const val OpenDigSheenAlpha = 0.75f
private const val OpenDigHaloAlpha = 0.85f

/** The open plot's frame, as a multiple of every other stroke on the slab. */
private const val OpenDigRimScale = 1.6f

/** Concentric strokes standing in for a blur. Alpha falls as `1 / step^2`. */
private const val HaloSteps = 3

/**
 * How far each halo step stands off the tile, in rings. Kept small: past
 * about one ring the lamp stops reading as light on one tile and starts
 * reading as a pale rectangle laid across its neighbours.
 */
private const val HaloSpread = 0.85f

/** How much of the halo's alpha the breath is allowed to take away. */
private const val LampSwing = 0.45f

/** How far the seal's centre sits in from the patch's corner, in badge radii. */
private const val BadgeInsetScale = 1.9f

/** The painted seal includes its cream ring, so it is a little wider than the radius it replaces. */
private const val BadgeDiameterScale = 3f
private const val SealShadowAlpha = 0.25f
private const val SealDropScale = 0.2f

private const val QuarterTurn = 90f
