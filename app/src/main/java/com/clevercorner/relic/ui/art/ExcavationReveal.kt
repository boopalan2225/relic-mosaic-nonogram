package com.clevercorner.relic.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.hypot

/**
 * How an artwork looks while it is still being dug up.
 *
 * A museum does not hand over the painting the moment the crate arrives. The
 * more of an expedition is restored, the more of its artwork comes out of the
 * dark, three layers deep:
 *
 * 1. **Dust.** The colour is washed out ([excavationFilter]) and a dusty haze
 *    sits over it. Both clear together.
 * 2. **Torchlight.** The artwork lies in darkness; a pool of lamplight, small
 *    at first, widens until it spills past every edge.
 * 3. **Linen.** The find is bound in strips of linen, one set criss-crossing
 *    the other. Each sixth of progress unwinds one strip: it slides off along
 *    its own length, tilting, and fades. The last strip frees the painting.
 *
 * Everything hangs off a single number, `progress`, 0 (buried) to 1
 * (revealed). That is deliberate: the Museum draws it as a fixed state, and the
 * "expedition complete" screen simply animates the same number from 0 to 1 to
 * get the whole unwrapping, with no second code path to keep in step.
 *
 * At 1 every function here does nothing at all, so a finished artwork is drawn
 * exactly as it was before this file existed.
 *
 * Plain canvas drawing only -- no `RenderEffect`, so it behaves the same on
 * API 26 as on API 35 (the blur the locked cards use is a no-op below 31).
 */

/**
 * The colour filter for the dust: washed out at 0, true colour at 1.
 * Null when there is nothing to wash, so a finished artwork stays on the
 * fast path.
 */
fun excavationFilter(progress: Float): ColorFilter? {
    if (progress >= 1f) return null
    val saturation = lerp(DustSaturation, 1f, progress.coerceIn(0f, 1f))
    return ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
}

/**
 * Draws the haze, the darkness and the linen over an artwork whose bounds are
 * [bounds].
 *
 * @param lamp the torch's brightness, 1 steady down to 0 at the dimmest of a
 *   flicker. See `rememberTorchFlicker`.
 */
fun DrawScope.drawExcavation(bounds: Rect, progress: Float, lamp: Float) {
    val dug = progress.coerceIn(0f, 1f)
    if (dug >= 1f) return
    val buried = 1f - dug

    drawRect(DustHaze.copy(alpha = DustHazeAlpha * buried), bounds.topLeft, bounds.size)
    drawTorchlight(bounds, dug, buried, lamp)
    drawLinen(bounds, dug)
}

/**
 * The dark, with a pool of light cut out of it.
 *
 * The edge of the darkness fades with progress as well as the pool widening,
 * so the last stretch is the shadows lifting rather than the light still
 * reaching for the corners.
 */
private fun DrawScope.drawTorchlight(bounds: Rect, dug: Float, buried: Float, lamp: Float) {
    val reach = lerp(TorchReachMin, TorchReachMax, dug) * (1f - TorchFlicker * (1f - lamp))
    val radius = maxOf(bounds.width, bounds.height) * reach
    val dark = TorchDark.copy(alpha = TorchDarkAlpha * buried)
    drawRect(
        brush = Brush.radialGradient(
            // Transparent *of the same colour*, so the fade does not pass
            // through a muddy grey on the way to the dark.
            0f to dark.copy(alpha = 0f),
            TorchCore to dark.copy(alpha = 0f),
            1f to dark,
            center = bounds.center,
            radius = radius,
        ),
        topLeft = bounds.topLeft,
        size = bounds.size,
    )
}

/** Every strip still on the find, drawn first-to-go on top. */
private fun DrawScope.drawLinen(bounds: Rect, dug: Float) {
    val released = dug * StripCount
    clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) {
        for (strip in StripCount - 1 downTo 0) {
            val gone = (released - strip).coerceIn(0f, 1f)
            if (gone < 1f) drawStrip(bounds, strip, gone)
        }
    }
}

/**
 * One strip of linen.
 *
 * Even strips lean one way and odd strips the other, which is what makes it
 * look wound rather than striped. Each strip's resting angle is nudged by a
 * fixed amount ([StripJitterDegrees]) so no two run quite parallel, and the
 * nudge is a table rather than random so a card never shimmies between
 * recompositions.
 *
 * [gone] is how far it has unwound, 0 to 1: it slides along its own length,
 * tilts as it goes, and fades.
 */
private fun DrawScope.drawStrip(bounds: Rect, index: Int, gone: Float) {
    val groups = StripCount / 2
    val diagonal = hypot(bounds.width, bounds.height)
    val slot = diagonal * StripSpread / groups
    val width = slot * StripFill
    val length = diagonal * StripOverrun
    val side = if (index % 2 == 0) 1f else -1f
    val across = ((index / 2 + 0.5f) / groups - 0.5f) * diagonal * StripSpread

    val centre = bounds.center
    val left = centre.x - length / 2f
    val top = centre.y + across - width / 2f
    val alpha = 1f - gone * gone
    val weave = LinenThread.copy(alpha = ThreadAlpha * alpha)
    val hairline = 1.dp.toPx()

    withTransform({
        rotate(-side * StripAngleDegrees + StripJitterDegrees[index] + side * gone * UnwindTiltDegrees, centre)
        translate(left = side * gone * length * UnwindTravel)
    }) {
        drawRect(
            color = Color.Black.copy(alpha = StripShadowAlpha * alpha),
            topLeft = Offset(left, top + width * StripShadowDrop),
            size = Size(length, width),
        )
        drawRect(
            brush = Brush.verticalGradient(
                0f to LinenLight,
                0.5f to LinenMid,
                1f to LinenShade,
                startY = top,
                endY = top + width,
            ),
            topLeft = Offset(left, top),
            size = Size(length, width),
            alpha = alpha,
        )
        // The weave, hinted: a few fine threads along the length.
        for (thread in 1..ThreadCount) {
            val y = top + width * thread / (ThreadCount + 1)
            drawLine(weave, Offset(left, y), Offset(left + length, y), strokeWidth = hairline)
        }
    }
}

/** How many strips bind a find. Each one unwinds in its own sixth of the progress. */
const val StripCount = 6

/** Colour left in a fully buried artwork. Not zero: a hint of the painting is the lure. */
private const val DustSaturation = 0.15f

private val DustHaze = Color(0xFFC9B48A)
private const val DustHazeAlpha = 0.28f

private val TorchDark = Color(0xFF140E08)
private const val TorchDarkAlpha = 0.82f

/** Reach of the lamplight, in artwork-widths: a candle's circle, to past every corner. */
private const val TorchReachMin = 0.45f
private const val TorchReachMax = 1.7f

/** Share of the reach that is full light before the dark begins to fall. */
private const val TorchCore = 0.35f

/** How much of its reach the lamp gives up at the dimmest point of a flicker. */
private const val TorchFlicker = 0.05f

/** How far the strips fan out across the artwork's diagonal. Under 1 leaves the corners to chance. */
private const val StripSpread = 0.95f

/**
 * Share of its slot a strip fills. Two crossing sets leave `(1 - fill)^2` of
 * the artwork uncovered, in diamonds -- at 0.62 about a seventh, which is the
 * dark, dusty hint of the painting that makes someone want to keep digging.
 * Near 1 the bundle is sealed and the dust and torchlight cannot be seen at
 * all until the first strips are gone.
 */
private const val StripFill = 0.62f

/** Strips run past the artwork at both ends so the cut edge is never in view. */
private const val StripOverrun = 1.2f

private const val StripAngleDegrees = 30f
private val StripJitterDegrees = floatArrayOf(0f, 3f, -2f, 4f, -3f, 2f)

/** Unwinding: how far along its own length a strip travels, and how far it tilts doing so. */
private const val UnwindTravel = 0.9f
private const val UnwindTiltDegrees = 14f

private val LinenLight = Color(0xFFE6D8B5)
private val LinenMid = Color(0xFFD2BE92)
private val LinenShade = Color(0xFFB59F72)
private val LinenThread = Color(0xFF8A7650)
private const val ThreadAlpha = 0.35f
private const val ThreadCount = 5

private const val StripShadowAlpha = 0.2f
private const val StripShadowDrop = 0.06f
