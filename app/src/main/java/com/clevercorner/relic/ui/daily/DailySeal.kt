package com.clevercorner.relic.ui.daily

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.clevercorner.relic.ui.puzzle.BoardLayout
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The scalloped studs round the rim of the seal. */
private const val Studs = 14

/**
 * A Grand Total Seal: a wax-seal medallion in the empty corner where the row
 * and column clues meet, stamped with the true number of filled squares.
 *
 * It is the one honest number on the tablet. Add up the rows, add up the
 * columns: the side that disagrees with the seal holds the false clue.
 * Skipped silently when the corner is too small to read, rather than drawing
 * a smudge; the same number is always in the objective line as well.
 */
internal fun DrawScope.drawGrandSeal(
    layout: BoardLayout,
    measurer: TextMeasurer,
    total: Int,
    gold: Color,
    numberStyle: TextStyle,
) {
    val corner = Rect(
        left = layout.boardRect.left - layout.rowGutter,
        top = layout.boardRect.top - layout.columnGutter,
        right = layout.boardRect.left,
        bottom = layout.boardRect.top,
    )
    val diameter = min(corner.width, corner.height) * 0.84f
    if (diameter < layout.cellSize * 0.9f) return

    val center = corner.center
    val radius = diameter / 2f
    drawCircle(color = gold.copy(alpha = 0.20f), radius = radius, center = center)
    drawCircle(color = gold, radius = radius, center = center, style = Stroke(width = radius * 0.10f))
    drawCircle(color = gold.copy(alpha = 0.7f), radius = radius * 0.74f, center = center, style = Stroke(width = radius * 0.04f))
    repeat(Studs) { stud ->
        val angle = 2.0 * PI * stud / Studs
        drawCircle(
            color = gold,
            radius = radius * 0.07f,
            center = center + Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat()),
        )
    }

    val label = measurer.measure(text = total.toString(), style = numberStyle.copy(color = gold))
    drawText(label, topLeft = Offset(center.x - label.size.width / 2f, center.y - label.size.height / 2f))
}
