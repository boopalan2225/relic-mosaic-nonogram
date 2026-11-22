package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Icons the Settings redesign needed that [Glyphs] didn't already have.
 *
 * A separate file rather than growing `Glyphs.kt` past its own soft size
 * ceiling: every icon here exists for exactly one screen, where
 * `Glyphs.kt`'s set is shared everywhere. Same two-layer pattern as that
 * file -- a parameterised `DrawScope.draw*Glyph` plus a `Canvas` wrapper --
 * reused rather than reinvented.
 *
 * Per the Settings UI spec: "no new raster images," one consistent stroke
 * weight, 20-24dp targets. Every glyph below is hand-drawn vector shapes,
 * not an icon-library dependency, for the same reason `Glyphs.kt` already
 * gives: the set is small enough that drawing it costs less than the
 * dependency would.
 */

private val ICON_SIZE = 18.dp

fun DrawScope.drawSunGlyph(center: Offset, radius: Float, color: Color) {
    drawCircle(color, radius * 0.42f, center)
    val innerR = radius * 0.62f
    val outerR = radius * 0.95f
    val stroke = radius * 0.16f
    for (i in 0 until 8) {
        val angle = Math.toRadians((i * 45).toDouble())
        val dx = cos(angle).toFloat()
        val dy = sin(angle).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x + dx * innerR, center.y + dy * innerR),
            end = Offset(center.x + dx * outerR, center.y + dy * outerR),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

fun DrawScope.drawMoonGlyph(center: Offset, radius: Float, color: Color) {
    val r = radius * 0.72f
    val outer = Path().apply {
        addOval(Rect(center.x - r, center.y - r, center.x + r, center.y + r))
    }
    val bite = Path().apply {
        val biteCx = center.x + radius * 0.5f
        val biteCy = center.y - radius * 0.18f
        addOval(Rect(biteCx - r, biteCy - r, biteCx + r, biteCy + r))
    }
    val crescent = Path().apply { op(outer, bite, PathOperation.Difference) }
    drawPath(crescent, color)
}

/** "Auto" -- a half-outlined, half-filled circle. The universal system-theme glyph. */
fun DrawScope.drawSystemThemeGlyph(center: Offset, radius: Float, color: Color) {
    val r = radius * 0.72f
    val stroke = radius * 0.16f
    drawCircle(color = color, radius = r, center = center, style = Stroke(width = stroke))
    drawArc(
        color = color,
        startAngle = -90f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2, r * 2),
    )
}

/** Two overlapping rounded squares: the "solid-fill mode" concept from the spec's icon table. */
fun DrawScope.drawOverlapSquaresGlyph(center: Offset, radius: Float, color: Color) {
    val side = radius * 1.05f
    val corner = CornerRadius(radius * 0.2f)
    val shift = radius * 0.3f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - side / 2 - shift * 0.4f, center.y - side / 2 - shift * 0.4f),
        size = Size(side, side),
        cornerRadius = corner,
        style = Stroke(width = radius * 0.16f),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - side / 2 + shift * 0.4f, center.y - side / 2 + shift * 0.4f),
        size = Size(side, side),
        cornerRadius = corner,
    )
}

fun DrawScope.drawSpeakerGlyph(center: Offset, radius: Float, color: Color) {
    val left = center.x - radius * 0.7f
    val bodyRight = center.x - radius * 0.05f
    val tipX = center.x + radius * 0.2f
    val halfBody = radius * 0.28f
    val halfTip = radius * 0.72f
    drawPath(
        path = Path().apply {
            moveTo(left, center.y - halfBody)
            lineTo(bodyRight, center.y - halfBody)
            lineTo(tipX, center.y - halfTip)
            lineTo(tipX, center.y + halfTip)
            lineTo(bodyRight, center.y + halfBody)
            lineTo(left, center.y + halfBody)
            close()
        },
        color = color,
    )
    val waveBox = radius * 0.95f
    drawArc(
        color = color,
        startAngle = -35f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(tipX - waveBox * 0.15f, center.y - waveBox / 2),
        size = Size(waveBox, waveBox),
        style = Stroke(width = radius * 0.14f, cap = StrokeCap.Round),
    )
}

/** A phone outline with a motion tick on each side: the "vibrating device" concept. */
fun DrawScope.drawHapticGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.16f
    val phoneW = radius * 0.62f
    val phoneH = radius * 1.3f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - phoneW / 2, center.y - phoneH / 2),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(radius * 0.22f),
        style = Stroke(width = stroke),
    )
    val tickHalf = radius * 0.3f
    val xOffset = phoneW / 2 + radius * 0.24f
    drawLine(color, Offset(center.x - xOffset, center.y - tickHalf), Offset(center.x - xOffset, center.y + tickHalf), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x + xOffset, center.y - tickHalf), Offset(center.x + xOffset, center.y + tickHalf), stroke, cap = StrokeCap.Round)
}

/** A bell: the reminders concept. */
fun DrawScope.drawBellGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.16f
    val body = Path().apply {
        moveTo(center.x - radius * 0.75f, center.y + radius * 0.4f)
        lineTo(center.x - radius * 0.5f, center.y + radius * 0.2f)
        lineTo(center.x - radius * 0.5f, center.y - radius * 0.2f)
        arcTo(
            rect = Rect(center.x - radius * 0.5f, center.y - radius * 0.7f, center.x + radius * 0.5f, center.y + radius * 0.3f),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false,
        )
        lineTo(center.x + radius * 0.5f, center.y + radius * 0.2f)
        lineTo(center.x + radius * 0.75f, center.y + radius * 0.4f)
        close()
    }
    drawPath(body, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    drawCircle(color, radius * 0.16f, Offset(center.x, center.y + radius * 0.7f))
}

fun DrawScope.drawStarGlyph(center: Offset, radius: Float, color: Color) {
    val outerR = radius * 0.95f
    val innerR = radius * 0.4f
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = Math.toRadians((i * 36 - 90).toDouble())
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

/** "</>" -- the Developer Tools concept from the spec's icon table. */
fun DrawScope.drawCodeGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.16f
    val vSpread = radius * 0.5f
    drawLine(color, Offset(center.x - radius * 0.15f, center.y - vSpread), Offset(center.x - radius * 0.75f, center.y), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x - radius * 0.75f, center.y), Offset(center.x - radius * 0.15f, center.y + vSpread), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x + radius * 0.15f, center.y - vSpread), Offset(center.x + radius * 0.75f, center.y), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x + radius * 0.75f, center.y), Offset(center.x + radius * 0.15f, center.y + vSpread), stroke, cap = StrokeCap.Round)
    drawLine(
        color,
        Offset(center.x + radius * 0.08f, center.y - vSpread * 1.15f),
        Offset(center.x - radius * 0.08f, center.y + vSpread * 1.15f),
        stroke * 0.8f,
        cap = StrokeCap.Round,
    )
}

/** A banner frame with two text lines: the "ad banner" concept for the Ads toggle. */
fun DrawScope.drawAdGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.16f
    val w = radius * 1.7f
    val h = radius * 1.1f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - w / 2, center.y - h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(radius * 0.22f),
        style = Stroke(width = stroke),
    )
    val lineY1 = center.y - h * 0.14f
    val lineY2 = center.y + h * 0.2f
    drawLine(color, Offset(center.x - w * 0.28f, lineY1), Offset(center.x + w * 0.1f, lineY1), stroke * 0.8f, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x - w * 0.28f, lineY2), Offset(center.x + w * 0.32f, lineY2), stroke * 0.8f, cap = StrokeCap.Round)
}

@Composable
fun SunGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawSunGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun MoonGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawMoonGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun SystemThemeGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawSystemThemeGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun OverlapSquaresGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawOverlapSquaresGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun SpeakerGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawSpeakerGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun HapticGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawHapticGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun BellGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawBellGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun StarGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawStarGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun CodeGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCodeGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun AdGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawAdGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}
