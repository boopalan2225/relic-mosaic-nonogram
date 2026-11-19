package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Every small icon Relic draws, in one place.
 *
 * Two layers per glyph, deliberately:
 *
 * 1. A `DrawScope.draw*Glyph(center, radius, color)` function. This is the
 *    real drawing code, parameterised so it works at a fixed 16dp inside a
 *    button or at a variable radius inside the map's plot nodes.
 * 2. A tiny `@Composable` wrapper around a `Canvas` for use as ordinary icon
 *    content (inside [CircleIconButton], a `Row`, etc).
 *
 * The map's node overlay calls layer 1 directly from its own `DrawScope`,
 * because a `Canvas` cannot host a child `Canvas`. Every button icon goes
 * through layer 2. Same pixels either way — there is exactly one
 * implementation of "what a checkmark looks like".
 *
 * No Material icon library dependency. Relic's icon set is small enough that
 * hand-drawn glyphs cost less than the dependency would.
 */

fun DrawScope.drawCheckGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.32f
    val p1 = Offset(center.x - radius * 0.5f, center.y + radius * 0.05f)
    val p2 = Offset(center.x - radius * 0.08f, center.y + radius * 0.45f)
    val p3 = Offset(center.x + radius * 0.55f, center.y - radius * 0.4f)
    drawLine(color, p1, p2, stroke, cap = StrokeCap.Round)
    drawLine(color, p2, p3, stroke, cap = StrokeCap.Round)
}

fun DrawScope.drawLockGlyph(center: Offset, radius: Float, color: Color) {
    // An ironbound clasp rather than a flat padlock blob: the shackle and
    // the body are both outlines -- the same "hollow metal" trick
    // [drawGearGlyph] uses -- so the glyph reads as forged hardware sitting
    // *on* whatever it is drawn over (a card, a medallion, parchment)
    // rather than a solid icon stamped flat on top of it.
    val stroke = radius * 0.22f
    val shackleRadius = radius * 0.46f
    val shackleCenter = Offset(center.x, center.y - radius * 0.22f)
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(shackleCenter.x - shackleRadius, shackleCenter.y - shackleRadius),
        size = Size(shackleRadius * 2, shackleRadius * 2),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )

    val bodySize = Size(radius * 1.5f, radius * 1.05f)
    val bodyTopLeft = Offset(center.x - bodySize.width / 2f, center.y - radius * 0.06f)
    drawRoundRect(
        color = color,
        topLeft = bodyTopLeft,
        size = bodySize,
        cornerRadius = CornerRadius(radius * 0.22f),
        style = Stroke(width = stroke * 0.85f),
    )

    // The keyhole: the one filled mark on the glyph, sitting in the body's
    // hollow centre where it reads clearly against whatever sits behind.
    drawCircle(
        color = color,
        radius = radius * 0.13f,
        center = Offset(bodyTopLeft.x + bodySize.width / 2f, bodyTopLeft.y + bodySize.height * 0.55f),
    )
}

fun DrawScope.drawInfoGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.28f
    drawCircle(color, radius = stroke * 0.65f, center = Offset(center.x, center.y - radius * 0.45f))
    drawLine(
        color = color,
        start = Offset(center.x, center.y - radius * 0.05f),
        end = Offset(center.x, center.y + radius * 0.55f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

/**
 * Six fat teeth and one heavy collar.
 *
 * Was eight slim teeth, a thin collar and a faint engraved inner ring. At
 * 18dp that is three concentric greys inside a circle: it rendered as a
 * record, not a gear. Fewer teeth means each one is wide enough to survive
 * antialiasing, and dropping the inner ring leaves the centre genuinely
 * empty -- which is both what reads as *hollow metal* and what stops the
 * glyph turning to mush at small sizes.
 */
fun DrawScope.drawGearGlyph(center: Offset, radius: Float, color: Color) {
    val bodyRadius = radius * 0.52f
    val toothLength = radius * 0.58f
    val toothWidth = radius * 0.30f
    val teeth = 6
    repeat(teeth) { i ->
        rotate(degrees = 360f / teeth * i, pivot = center) {
            drawRoundRect(
                color = color,
                topLeft = Offset(center.x - toothWidth / 2f, center.y - bodyRadius - toothLength * 0.64f),
                size = Size(toothWidth, toothLength),
                cornerRadius = CornerRadius(toothWidth * 0.3f),
            )
        }
    }
    // Thin enough that the teeth read as teeth. A heavy collar swallows
    // them and the whole glyph collapses into an octagon with a hole.
    drawCircle(color = color, radius = bodyRadius, center = center, style = Stroke(width = bodyRadius * 0.44f))
}

/**
 * A genie lamp: the hint.
 *
 * Replaces a plain oil lamp, and went through a teapot on the way here:
 * a round belly, a collar and flat lid, and a stubby spout is a teapot at
 * any size. What makes a *genie's* lamp read at toolbar size is
 * proportion, and each part is its own shape so none is lost to
 * antialiasing:
 *
 * - a **low, wide belly** on a short flared foot -- a boat, not a pot;
 * - a **long S-curved spout** swinging up and away to the left;
 * - a **flame** on the spout's tip, the one mark that says "magic" and the
 *   part that survives being shrunk;
 * - a **tall handle loop** rising above the belly on the right;
 * - a **pointed onion dome** straight on the belly, with a round finial.
 *
 * Together that is the outline everyone already carries in their head for
 * "rub it and a wish comes out" -- which is exactly the promise a hint
 * button is making.
 *
 * Drawn inside `0.92 * radius` and nudged to sit optically centred, so the
 * flame and the handle -- the parts that reach furthest -- stay inside
 * the canvas instead of being clipped flat by its bounds.
 */
fun DrawScope.drawLampGlyph(center: Offset, radius: Float, color: Color) {
    val u = radius * 0.92f
    // The glyph's vertical extent is about -0.78..0.64, so its midpoint
    // sits 0.07 above the origin; push it down onto the canvas centre.
    val origin = Offset(center.x, center.y + u * 0.07f)
    fun p(x: Float, y: Float) = Offset(origin.x + x * u, origin.y + y * u)

    // The belly: low and wide -- a boat, not a pot. Height against width
    // is the whole difference between a lamp and a teapot.
    drawPath(
        path = Path().apply {
            moveTo(p(-0.34f, -0.02f))
            cubicTo(p(-0.70f, 0.00f), p(-0.66f, 0.50f), p(-0.24f, 0.52f))
            lineTo(p(0.24f, 0.52f))
            cubicTo(p(0.66f, 0.50f), p(0.70f, 0.00f), p(0.34f, -0.02f))
            close()
        },
        color = color,
    )

    // The foot: short and flared. Any taller and it is a pedestal, and
    // the lamp becomes a trophy.
    drawPath(
        path = Path().apply {
            moveTo(p(-0.16f, 0.48f))
            lineTo(p(-0.30f, 0.64f))
            lineTo(p(0.30f, 0.64f))
            lineTo(p(0.16f, 0.48f))
            close()
        },
        color = color,
    )

    // The spout: a long S, leaving the belly low, running flat for a beat
    // and then swinging up and away. The length is the point -- a short
    // spout pours tea. Its base sits inside the belly so the two fuse.
    drawPath(
        path = Path().apply {
            moveTo(p(-0.52f, 0.30f))
            cubicTo(p(-0.80f, 0.30f), p(-0.70f, -0.05f), p(-0.96f, -0.28f))
            lineTo(p(-0.84f, -0.34f))
            cubicTo(p(-0.60f, -0.10f), p(-0.66f, 0.02f), p(-0.48f, 0.04f))
            close()
        },
        color = color,
    )

    // The flame, standing on the wick at the spout's tip: the one mark that
    // says "magic lamp" rather than "pretty vessel", and the part that
    // survives being shrunk to a toolbar.
    drawPath(
        path = Path().apply {
            moveTo(p(-0.90f, -0.78f))
            cubicTo(p(-0.80f, -0.62f), p(-0.78f, -0.30f), p(-0.90f, -0.30f))
            cubicTo(p(-1.02f, -0.30f), p(-1.00f, -0.62f), p(-0.90f, -0.78f))
            close()
        },
        color = color,
    )

    // The handle: a tall stroked loop off the right shoulder, rising above
    // the belly. Hung far enough out that its hole stays open -- pulled in
    // tight it fills solid and reads as a lump.
    drawPath(
        path = Path().apply {
            moveTo(p(0.50f, -0.02f))
            cubicTo(p(1.00f, -0.34f), p(1.04f, 0.40f), p(0.56f, 0.38f))
        },
        color = color,
        style = Stroke(width = u * 0.13f, cap = StrokeCap.Round),
    )

    // The lid: a pointed onion dome sitting straight on the belly, no collar
    // -- a collar and a flat lid are what a teapot has.
    drawPath(
        path = Path().apply {
            moveTo(p(-0.26f, -0.02f))
            cubicTo(p(-0.30f, -0.30f), p(-0.08f, -0.34f), p(0f, -0.60f))
            cubicTo(p(0.08f, -0.34f), p(0.30f, -0.30f), p(0.26f, -0.02f))
            close()
        },
        color = color,
    )

    // The finial: one round knob on the dome's tip.
    drawCircle(color = color, radius = u * 0.07f, center = p(0f, -0.64f))
}

/** [Path] builders that take an [Offset], so a glyph's points are written once, not as x/y pairs. */
private fun Path.moveTo(to: Offset) = moveTo(to.x, to.y)

private fun Path.lineTo(to: Offset) = lineTo(to.x, to.y)

private fun Path.quadraticTo(control: Offset, to: Offset) =
    quadraticTo(control.x, control.y, to.x, to.y)

private fun Path.cubicTo(first: Offset, second: Offset, to: Offset) =
    cubicTo(first.x, first.y, second.x, second.y, to.x, to.y)

fun DrawScope.drawChevronRightGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.28f
    drawLine(
        color = color,
        start = Offset(center.x - radius * 0.3f, center.y - radius * 0.6f),
        end = Offset(center.x + radius * 0.3f, center.y),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x + radius * 0.3f, center.y),
        end = Offset(center.x - radius * 0.3f, center.y + radius * 0.6f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

/**
 * The same chevron, pointing the other way.
 *
 * A mirror of [drawChevronRightGlyph] rather than a second set of
 * coordinates: "back" and "forward" are one arrowhead seen from two sides,
 * and two hand-written copies are two chances for the stroke weight or the
 * tip angle to drift apart.
 */
fun DrawScope.drawChevronLeftGlyph(center: Offset, radius: Float, color: Color) {
    scale(scaleX = -1f, scaleY = 1f, pivot = center) {
        drawChevronRightGlyph(center, radius, color)
    }
}

/** A classical pediment on columns. Doubles as the Museum tab's icon. */
fun DrawScope.drawTempleGlyph(center: Offset, radius: Float, color: Color) {
    val width = radius * 1.7f
    val height = radius * 1.5f
    val left = center.x - width / 2f
    val top = center.y - height / 2f

    drawPath(
        path = Path().apply {
            moveTo(left, top + height * 0.34f)
            lineTo(center.x, top)
            lineTo(left + width, top + height * 0.34f)
            close()
        },
        color = color,
    )

    val columns = 4
    val columnWidth = width * 0.1f
    val gap = (width - columns * columnWidth) / (columns + 1)
    repeat(columns) { i ->
        drawRect(
            color = color,
            topLeft = Offset(left + gap * (i + 1) + columnWidth * i, top + height * 0.44f),
            size = Size(columnWidth, height * 0.4f),
        )
    }

    drawRect(
        color = color,
        topLeft = Offset(left, top + height * 0.86f),
        size = Size(width, height * 0.14f),
    )
}

/** A sprig of laurel. [mirrored] flips it for the other side of the wordmark. */
fun DrawScope.drawLaurelGlyph(
    center: Offset,
    radius: Float,
    color: Color,
    mirrored: Boolean = false,
) {
    val leaves = 5
    repeat(leaves) { i ->
        val t = i / (leaves - 1f)
        val degrees = 150f + 100f * t
        val placed = if (mirrored) 180f - degrees else degrees
        val radians = Math.toRadians(placed.toDouble())
        val x = center.x + radius * 0.85f * kotlin.math.cos(radians).toFloat()
        val y = center.y + radius * 0.85f * kotlin.math.sin(radians).toFloat()
        val length = radius * (0.5f - 0.14f * t)
        val width = length * 0.46f
        rotate(degrees = placed + 90f, pivot = Offset(x, y)) {
            drawOval(
                color = color,
                topLeft = Offset(x - width / 2f, y - length / 2f),
                size = Size(width, length),
            )
        }
    }
}

/** Compass rose for the Expeditions tab. */
fun DrawScope.drawCompassGlyph(center: Offset, radius: Float, color: Color) {
    drawCircle(color, radius * 0.92f, center, style = Stroke(width = radius * 0.16f))
    drawPath(
        path = Path().apply {
            moveTo(center.x + radius * 0.44f, center.y - radius * 0.44f)
            lineTo(center.x + radius * 0.13f, center.y + radius * 0.13f)
            lineTo(center.x - radius * 0.44f, center.y + radius * 0.44f)
            lineTo(center.x - radius * 0.13f, center.y - radius * 0.13f)
            close()
        },
        color = color,
    )
}

/** Wall calendar for the Daily Dig tab. */
fun DrawScope.drawCalendarGlyph(center: Offset, radius: Float, color: Color) {
    val width = radius * 1.6f
    val height = radius * 1.5f
    val left = center.x - width / 2f
    val top = center.y - height / 2f + radius * 0.12f
    val stroke = radius * 0.15f

    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(width, height * 0.88f),
        cornerRadius = CornerRadius(radius * 0.2f),
        style = Stroke(width = stroke),
    )
    drawLine(
        color = color,
        start = Offset(left, top + height * 0.3f),
        end = Offset(left + width, top + height * 0.3f),
        strokeWidth = stroke,
    )
    listOf(0.28f, 0.72f).forEach { fraction ->
        drawLine(
            color = color,
            start = Offset(left + width * fraction, top - radius * 0.22f),
            end = Offset(left + width * fraction, top + radius * 0.1f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
    listOf(0.34f, 0.66f).forEach { fraction ->
        drawCircle(color, radius * 0.1f, Offset(left + width * fraction, top + height * 0.58f))
    }
}

/** Open book for the Archive tab. */
fun DrawScope.drawBookGlyph(center: Offset, radius: Float, color: Color) {
    val width = radius * 1.8f
    val height = radius * 1.35f
    val left = center.x - width / 2f
    val top = center.y - height / 2f
    val stroke = radius * 0.15f

    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(width * 0.45f, height),
        cornerRadius = CornerRadius(radius * 0.12f),
        style = Stroke(width = stroke),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(left + width * 0.55f, top),
        size = Size(width * 0.45f, height),
        cornerRadius = CornerRadius(radius * 0.12f),
        style = Stroke(width = stroke),
    )
    drawLine(
        color = color,
        start = Offset(center.x, top + height * 0.04f),
        end = Offset(center.x, top + height * 0.96f),
        strokeWidth = stroke * 0.8f,
    )
}

/**
 * The X that marks a cell as known-empty.
 *
 * There used to be two of these -- one drawn into the board's cells, one for
 * the paint-mode button -- with different insets, different stroke weights
 * and different line caps. They were the same symbol meaning the same thing
 * and they did not match. This is now the only one.
 *
 * Rounded caps and a generous stroke, per the board design: at one tenth of
 * a cell the old butt-capped hairline read as a scratch rather than a mark.
 *
 * @param weight stroke width as a fraction of [radius]. The default suits a
 *   mark the player made; [CrossWeightStrong] is for a cross drawn *over* a
 *   mistake fill, where it has to carry against a saturated red.
 */
fun DrawScope.drawCrossGlyph(
    center: Offset,
    radius: Float,
    color: Color,
    weight: Float = CrossWeightNormal,
) {
    val arm = radius * 0.62f
    val stroke = radius * weight
    drawLine(
        color = color,
        start = Offset(center.x - arm, center.y - arm),
        end = Offset(center.x + arm, center.y + arm),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x + arm, center.y - arm),
        end = Offset(center.x - arm, center.y + arm),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

const val CrossWeightNormal = 0.26f
const val CrossWeightStrong = 0.34f

/**
 * A solid right-pointing triangle: play / proceed.
 *
 * Distinct from [drawChevronRightGlyph] on purpose. The chevron is a passive
 * "there is more this way" affordance on list rows; this is the filled
 * arrowhead a primary call-to-action wears.
 */
fun DrawScope.drawPlayGlyph(center: Offset, radius: Float, color: Color) {
    val w = radius * 0.78f
    val h = radius * 0.92f
    drawPath(
        path = Path().apply {
            moveTo(center.x - w * 0.5f, center.y - h)
            lineTo(center.x + w, center.y)
            lineTo(center.x - w * 0.5f, center.y + h)
            close()
        },
        color = color,
    )
}

/**
 * A struck coin: a milled rim, an inner ring, and a stamp in the middle.
 *
 * Outlined rather than a filled disc, because this is drawn in gold on a
 * gold-framed chip as often as not, and a solid blob at 16dp reads as a
 * full stop. The rings also keep it legible beside a numeral at body size,
 * which is where it spends almost all of its life.
 */
fun DrawScope.drawCoinGlyph(center: Offset, radius: Float, color: Color) {
    val rim = radius * 0.2f
    drawCircle(color, radius - rim / 2f, center, style = Stroke(rim))
    drawCircle(color, radius * 0.52f, center, style = Stroke(rim * 0.7f))
    drawCircle(color, radius * 0.16f, center)
}

/**
 * A heart: the puzzle screen's unit of patience.
 *
 * This replaced a lamp-flame teardrop, which tested as too abstract to
 * read at a glance -- a heart is the one glyph that needs no caption to
 * say "this is a life", because every player has seen it mean exactly
 * that in a dozen other games before they ever opened this one. [lit]
 * draws it solid; a spent life is the same outline with nothing in it,
 * which reads at a glance in a way that a dimmed fill does not.
 */
fun DrawScope.drawHeartGlyph(center: Offset, radius: Float, color: Color, lit: Boolean = true) {
    val heart = Path().apply {
        moveTo(center.x, center.y + radius * 0.82f)
        cubicTo(
            center.x - radius * 1.05f, center.y - radius * 0.05f,
            center.x - radius * 0.65f, center.y - radius * 0.95f,
            center.x, center.y - radius * 0.38f,
        )
        cubicTo(
            center.x + radius * 0.65f, center.y - radius * 0.95f,
            center.x + radius * 1.05f, center.y - radius * 0.05f,
            center.x, center.y + radius * 0.82f,
        )
        close()
    }
    if (lit) drawPath(heart, color)
    else drawPath(heart, color, style = Stroke(radius * 0.22f, join = StrokeJoin.Round))
}

private val ICON_SIZE = 18.dp

@Composable
fun CheckGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCheckGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun LockGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawLockGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun CrossGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCrossGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun HeartGlyph(tint: Color, lit: Boolean, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawHeartGlyph(
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            radius = this.size.minDimension / 2f,
            color = tint,
            lit = lit,
        )
    }
}

@Composable
fun PlayGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawPlayGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun InfoGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawInfoGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun GearGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawGearGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun LampGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawLampGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun ChevronRightGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawChevronRightGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun ChevronLeftGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawChevronLeftGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun CompassGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCompassGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun TempleGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawTempleGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun CalendarGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCalendarGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun BookGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawBookGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun CoinGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCoinGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

/** A single laurel sprig, for flanking a short line of text decoratively. */
@Composable
fun LaurelSprigGlyph(tint: Color, mirrored: Boolean = false, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawLaurelGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint, mirrored)
    }
}
