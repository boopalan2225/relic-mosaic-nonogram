package com.clevercorner.relic.ui.update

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The two marks the update banners wear: an arrow settling into a tray (a
 * crate arriving) and a circular arrow (start again, with the new version).
 *
 * Drawn here rather than borrowed: the app's glyph set has nothing that means
 * "download" or "restart", and a Material icon dropped into a screen of
 * hand-cut glyphs would be the one thing that did not belong. Same pattern as
 * the rest -- a plain `Canvas`, round caps, one tint.
 */
@Composable
internal fun DownloadGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = GlyphSize) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(w * StrokeShare, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // The arrow: a stem and a chevron.
        drawLine(tint, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.64f), stroke.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.29f, h * 0.45f)
            lineTo(w * 0.5f, h * 0.66f)
            lineTo(w * 0.71f, h * 0.45f)
        }
        drawPath(head, tint, style = stroke)

        // The tray it lands in.
        val tray = Path().apply {
            moveTo(w * 0.2f, h * 0.7f)
            lineTo(w * 0.2f, h * 0.86f)
            lineTo(w * 0.8f, h * 0.86f)
            lineTo(w * 0.8f, h * 0.7f)
        }
        drawPath(tray, tint, style = stroke)
    }
}

@Composable
internal fun RestartGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = GlyphSize) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val stroke = Stroke(w * StrokeShare, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val centre = Offset(w / 2f, w / 2f)
        val radius = w * 0.32f

        // Nearly a full turn, with a gap at the top where the arrow begins.
        drawArc(
            color = tint,
            startAngle = ArcStart,
            sweepAngle = ArcSweep,
            useCenter = false,
            topLeft = Offset(centre.x - radius, centre.y - radius),
            size = Size(radius * 2, radius * 2),
            style = stroke,
        )

        // The head sits where the arc ends, pointing the way it was travelling.
        val end = Math.toRadians((ArcStart + ArcSweep).toDouble())
        val tip = Offset(centre.x + radius * cos(end).toFloat(), centre.y + radius * sin(end).toFloat())
        val along = Offset(-sin(end).toFloat(), cos(end).toFloat())
        val across = Offset(cos(end).toFloat(), sin(end).toFloat())
        val reach = w * 0.2f
        val head = Path().apply {
            moveTo(tip.x + along.x * reach * 0.6f, tip.y + along.y * reach * 0.6f)
            lineTo(tip.x - across.x * reach, tip.y - across.y * reach)
            lineTo(tip.x + across.x * reach, tip.y + across.y * reach)
            close()
        }
        drawPath(head, tint)
    }
}

private val GlyphSize = 26.dp
private const val StrokeShare = 0.1f
private const val ArcStart = -50f
private const val ArcSweep = 280f
