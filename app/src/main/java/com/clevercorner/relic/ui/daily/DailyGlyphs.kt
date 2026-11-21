package com.clevercorner.relic.ui.daily

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/** A drawn question mark, the emblem of a worn-away record. */
internal fun DrawScope.drawLostMark(rect: Rect, color: Color) {
    val w = rect.width
    val line = Stroke(width = w * 0.15f, cap = StrokeCap.Round)
    val hook = Path().apply {
        // Over the top and round to the stem, then down.
        arcTo(Rect(w * 0.2f, w * 0.04f, w * 0.8f, w * 0.58f), 180f, 270f, true)
        lineTo(w * 0.5f, w * 0.7f)
    }
    drawPath(hook, color, style = line)
    drawCircle(color, radius = w * 0.09f, center = Offset(w * 0.5f, w * 0.92f))
}

/** Two mirrored half-shapes either side of a dashed fold: the emblem of a Mirror Relic. */
internal fun DrawScope.drawMirrorMark(rect: Rect, color: Color) {
    val w = rect.width
    val left = Path().apply {
        moveTo(w * 0.08f, w * 0.14f)
        lineTo(w * 0.08f, w * 0.86f)
        lineTo(w * 0.42f, w * 0.86f)
        close()
    }
    val right = Path().apply {
        moveTo(w * 0.92f, w * 0.14f)
        lineTo(w * 0.92f, w * 0.86f)
        lineTo(w * 0.58f, w * 0.86f)
        close()
    }
    drawPath(left, color)
    drawPath(right, color)
    val dash = w * 0.07f
    drawLine(
        color = color,
        start = Offset(w * 0.5f, w * 0.04f),
        end = Offset(w * 0.5f, w * 0.96f),
        strokeWidth = w * 0.06f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.9f)),
    )
}

/** A tablet with a crack through it: the emblem of a Corrupted Tablet. */
internal fun DrawScope.drawCrackMark(rect: Rect, color: Color) {
    val w = rect.width
    val outline = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.14f, w * 0.06f),
        size = androidx.compose.ui.geometry.Size(w * 0.72f, w * 0.88f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f),
        style = outline,
    )
    val crack = Path().apply {
        moveTo(w * 0.58f, w * 0.06f)
        lineTo(w * 0.42f, w * 0.36f)
        lineTo(w * 0.62f, w * 0.52f)
        lineTo(w * 0.44f, w * 0.94f)
    }
    drawPath(crack, color, style = Stroke(width = w * 0.1f, cap = StrokeCap.Round))
}
