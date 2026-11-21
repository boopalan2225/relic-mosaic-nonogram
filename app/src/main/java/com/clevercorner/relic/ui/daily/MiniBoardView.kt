package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.CrossWeightNormal
import com.clevercorner.relic.ui.puzzle.drawCellCross
import com.clevercorner.relic.ui.puzzle.rememberBoardPalette
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * A [MiniBoard], drawn.
 *
 * @param cellSize one square. Gutters and clue type scale with it, so the
 *   intro banner can show the same diagram smaller than the help dialog.
 * @param spotlight how strongly the *twist* is lit, 0..1, read at **draw
 *   time** (see `rememberAmbientPulse`): the dashed frame, the fold, the
 *   pencil, the worn clues and the sediment. A steady 1 is the static help
 *   diagram; a pulse is the banner's animation. The plain squares and clues
 *   never move, so the eye lands on the one thing that is different today.
 * @param modifier the default fills the width, centring the board in a dialog;
 *   pass a plain [Modifier] to wrap the board's own size.
 */
@Composable
internal fun MiniBoardView(
    board: MiniBoard,
    cellSize: Dp = DefaultCellSize,
    spotlight: () -> Float = FullSpotlight,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val palette = rememberBoardPalette()
    val colors = RelicTheme.colors
    val measurer = rememberTextMeasurer()
    val compact = cellSize < CompactBelow
    val type = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
    val clue = type.copy(color = palette.clueInk, textAlign = TextAlign.Center)
    val missing = clue.copy(color = palette.frame, fontStyle = FontStyle.Italic)
    val materials = DailyMaterials(colors.digSoil, colors.digStone, palette.cross)
    val columns = board.rows.first().length
    val description = stringResource(board.description)
    val gutterLeft = cellSize * GutterLeftCells
    val gutterTop = cellSize * GutterTopCells

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .size(gutterLeft + cellSize * columns, gutterTop + cellSize * board.rows.size)
                .semantics { contentDescription = description },
        ) {
            val glow = spotlight()
            val cell = cellSize.toPx()
            val left = gutterLeft.toPx()
            val top = gutterTop.toPx()
            val pad = cell * 0.18f
            fun rect(x: Int, y: Int) = Rect(left + x * cell, top + y * cell, left + (x + 1) * cell, top + (y + 1) * cell)

            // A worn or implied clue is part of the twist, so it breathes; an honest one never does.
            fun isTwist(text: String) = text == MissingClue || text == MirroredClue
            fun clueAlpha(text: String) = if (isTwist(text)) glow else Float.NaN

            board.rowClues.forEachIndexed { y, text ->
                val m = measurer.measure(text, if (isTwist(text)) missing else clue)
                drawText(
                    m,
                    topLeft = Offset(left - pad - m.size.width, top + y * cell + (cell - m.size.height) / 2f),
                    alpha = clueAlpha(text),
                )
            }
            board.columnClues.forEachIndexed { x, text ->
                val m = measurer.measure(text, if (isTwist(text)) missing else clue)
                drawText(
                    m,
                    topLeft = Offset(left + x * cell + (cell - m.size.width) / 2f, top - pad - m.size.height),
                    alpha = clueAlpha(text),
                )
            }

            val pencil = palette.cross.copy(alpha = palette.cross.alpha * glow)
            board.rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, ch ->
                    val r = rect(x, y)
                    when (ch) {
                        '#', 'P' -> drawRect(palette.solidFill, r.topLeft, r.size)
                        else -> drawRect(palette.cell, r.topLeft, r.size)
                    }
                    // Over the plain cell, so a thinning covering shows earth that is about to open.
                    if (ch == 'S') drawSediment(r, materials, glow)
                    if (ch == 'x' || ch == 'X') drawCellCross(r, palette.cross, CrossWeightNormal)
                    if (ch == 'P' || ch == 'X') drawPencil(r, pencil)
                    if (ch != 'S') {
                        drawRect(palette.gridLine, r.topLeft, Size(r.width, r.height), style = Stroke(1.dp.toPx()))
                    }
                }
            }

            val frameColor = palette.frame.copy(alpha = palette.frame.alpha * glow)
            board.foldAfterColumn?.let { after ->
                val x = left + after * cell
                drawLine(
                    color = frameColor,
                    start = Offset(x, top - cell * 0.1f),
                    end = Offset(x, top + board.rows.size * cell + cell * 0.1f),
                    strokeWidth = cell * 0.08f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.2f, cell * 0.14f)),
                )
            }

            board.framedRow?.let { y ->
                val frame = Rect(left, top + y * cell, left + board.rows[y].length * cell, top + (y + 1) * cell)
                drawLineFrame(frame.deflate(cell * 0.06f), cell, frameColor)
            }
        }
    }
}

private val FullSpotlight: () -> Float = { 1f }

private val DefaultCellSize = 32.dp

/** Below this the clue type steps down a size, or two-line column clues crowd the grid. */
private val CompactBelow = 28.dp

// Gutters in cells: 36dp and 44dp at the default 32dp square.
private const val GutterLeftCells = 1.125f
private const val GutterTopCells = 1.375f
