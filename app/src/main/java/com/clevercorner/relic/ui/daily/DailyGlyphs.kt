package com.clevercorner.relic.ui.daily

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
