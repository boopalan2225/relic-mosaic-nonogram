package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The two icons the dialogs needed that Glyphs.kt did not have.
 *
 * Same two-layer shape as every other glyph: a `DrawScope` function that
 * owns the pixels and a thin `Canvas` composable around it.
 */

/** A circular arrow: "start again". Open at the top, head leading into the gap. */
fun DrawScope.drawRestartGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.24f
    val arcRadius = radius * 0.66f
    val startAngle = -60f
    val sweep = 290f
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = Size(arcRadius * 2, arcRadius * 2),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )

    // The head sits where the sweep ends and points the way it was travelling.
    val end = Math.toRadians((startAngle + sweep).toDouble())
    val rim = Offset(center.x + arcRadius * cos(end).toFloat(), center.y + arcRadius * sin(end).toFloat())
    val outward = Offset(cos(end).toFloat(), sin(end).toFloat())
    val forward = Offset(-sin(end).toFloat(), cos(end).toFloat())
    val head = radius * 0.46f
    val arrow = Path().apply {
        moveTo(rim.x + forward.x * head, rim.y + forward.y * head)
        lineTo(rim.x + outward.x * head * 0.85f, rim.y + outward.y * head * 0.85f)
        lineTo(rim.x - outward.x * head * 0.85f, rim.y - outward.y * head * 0.85f)
        close()
    }
    drawPath(arrow, color)
}

/** A rounded triangle with an exclamation mark: "this cannot be undone". */
fun DrawScope.drawWarningGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.2f
    val triangle = Path().apply {
        moveTo(center.x, center.y - radius * 0.85f)
        lineTo(center.x + radius * 0.95f, center.y + radius * 0.7f)
        lineTo(center.x - radius * 0.95f, center.y + radius * 0.7f)
        close()
    }
    drawPath(triangle, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    drawLine(
        color = color,
        start = Offset(center.x, center.y - radius * 0.25f),
        end = Offset(center.x, center.y + radius * 0.15f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawCircle(color, radius = stroke * 0.6f, center = Offset(center.x, center.y + radius * 0.42f))
}

private val DialogGlyphSize = 28.dp

@Composable
fun RestartGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = DialogGlyphSize) {
    Canvas(modifier.size(size)) {
        drawRestartGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun WarningGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = DialogGlyphSize) {
    Canvas(modifier.size(size)) {
        drawWarningGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}
