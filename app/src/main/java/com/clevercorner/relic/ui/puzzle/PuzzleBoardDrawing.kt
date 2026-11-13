package com.clevercorner.relic.ui.puzzle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.cellUv
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.PuzzleSession
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.theme.RelicColors

/**
 * Geometry of the board and its clue gutters.
 *
 * Sized from the actual clue counts rather than a fixed guess: a puzzle whose
 * longest row clue is one number should not reserve space for five.
 */
data class BoardLayout(
    val boardRect: Rect,
    val cellSize: Float,
    val rowGutter: Float,
    val columnGutter: Float,
    val boardSize: Int,
) {
    fun cellRect(cell: CellCoord): Rect = Rect(
        offset = Offset(
            x = boardRect.left + cell.x * cellSize,
            y = boardRect.top + cell.y * cellSize,
        ),
        size = Size(cellSize, cellSize),
    )

    /** Which cell a touch landed on, or `null` if it missed the board. */
    fun cellAt(point: Offset): CellCoord? {
        if (!boardRect.contains(point)) return null
        val x = ((point.x - boardRect.left) / cellSize).toInt()
        val y = ((point.y - boardRect.top) / cellSize).toInt()
        if (x !in 0 until boardSize || y !in 0 until boardSize) return null
        return CellCoord(x, y)
    }
}

fun layoutBoard(
    available: Size,
    boardSize: Int,
    maxRowClues: Int,
    maxColumnClues: Int,
): BoardLayout {
    // Clue gutters are measured in cells, so numbers scale with the board and
    // stay legible instead of shrinking into the margin on small screens.
    val rowGutterCells = (maxRowClues.coerceAtLeast(1) * 0.62f) + 0.3f
    val columnGutterCells = (maxColumnClues.coerceAtLeast(1) * 0.78f) + 0.2f

    val cellSize = minOf(
        available.width / (boardSize + rowGutterCells),
        available.height / (boardSize + columnGutterCells),
    )

    val rowGutter = rowGutterCells * cellSize
    val columnGutter = columnGutterCells * cellSize
    val side = cellSize * boardSize

    // Centre the whole assembly, gutters included.
    val left = rowGutter + (available.width - (side + rowGutter)) / 2f
    val top = columnGutter + (available.height - (side + columnGutter)) / 2f

    return BoardLayout(
        boardRect = Rect(Offset(left, top), Size(side, side)),
        cellSize = cellSize,
        rowGutter = rowGutter,
        columnGutter = columnGutter,
        boardSize = boardSize,
    )
}

/**
 * Draws the board.
 *
 * Same strategy as the map, deliberately: **the artwork is drawn once and
 * covered**, rather than per-cell crops stitched together. The board is simply
 * a different [ArtPlacement] onto the same continuous image — one where a
 * single plot's patch fills the screen. That is what makes a restored patch
 * rejoin its neighbours on the map with nothing to reconcile.
 */
fun DrawScope.drawPuzzleBoard(
    session: PuzzleSession,
    grid: MapGrid,
    plot: PlotCoord,
    artwork: ImageBitmap?,
    artPlacement: ArtPlacement,
    layout: BoardLayout,
    colors: RelicColors,
    isComplete: Boolean,
) {
    if (artwork != null) {
        clipRect(
            left = layout.boardRect.left,
            top = layout.boardRect.top,
            right = layout.boardRect.right,
            bottom = layout.boardRect.bottom,
        ) {
            drawArtwork(artwork, artPlacement)
        }
    }

    if (!isComplete) {
        drawCellCovers(session, grid, plot, artPlacement, layout, colors)
    }

    drawBoardGrid(layout, colors)
}

/**
 * Covers every cell that has not earned its picture yet.
 *
 * Cell rectangles come from [ArtPlacement.uvToRect] over
 * [com.clevercorner.relic.domain.art.cellUv], so a cover sits exactly on the
 * image window it hides. Covers overlap by half a pixel, because adjacent
 * float rectangles that merely touch can leave a hairline of artwork showing
 * after rasterisation.
 *
 * Once the puzzle is solved this is skipped entirely: section 5 is firm that a
 * finished patch is uncovered in full, crosses and blanks included. No holes
 * in the artwork.
 */
private fun DrawScope.drawCellCovers(
    session: PuzzleSession,
    grid: MapGrid,
    plot: PlotCoord,
    placement: ArtPlacement,
    layout: BoardLayout,
    colors: RelicColors,
) {
    val bleed = 0.5f

    for (y in 0 until session.size) {
        for (x in 0 until session.size) {
            val cell = CellCoord(x, y)
            if (session.isRevealed(cell)) continue

            val rect = placement
                .uvToRect(grid.cellUv(plot, cell, session.size))
                .inflate(bleed)

            when {
                // A wrong fill shows as a mistake and reveals nothing. The
                // picture must never be usable to shortcut the logic.
                session.isMistake(cell) -> {
                    drawRect(colors.cellMistake, rect.topLeft, rect.size)
                    drawCross(layout.cellRect(cell), colors.cellUnknown, strong = true)
                }

                session.marks[cell] == CellMark.CROSSED -> {
                    drawRect(colors.cellUnknown, rect.topLeft, rect.size)
                    drawCross(layout.cellRect(cell), colors.cellCrossed, strong = false)
                }

                else -> drawRect(colors.cellUnknown, rect.topLeft, rect.size)
            }
        }
    }
}

/** The X a player uses to mark a cell as known-empty. */
private fun DrawScope.drawCross(rect: Rect, color: Color, strong: Boolean) {
    val inset = rect.width * 0.28f
    val stroke = rect.width * (if (strong) 0.14f else 0.09f)
    drawLine(
        color = color,
        start = Offset(rect.left + inset, rect.top + inset),
        end = Offset(rect.right - inset, rect.bottom - inset),
        strokeWidth = stroke,
    )
    drawLine(
        color = color,
        start = Offset(rect.right - inset, rect.top + inset),
        end = Offset(rect.left + inset, rect.bottom - inset),
        strokeWidth = stroke,
    )
}

/**
 * Cell hairlines, with a heavier rule every five.
 *
 * The five-cell rule is not decoration. Counting a run of seven against an
 * unbroken 10-cell grid is genuinely hard, and the guide lines are how players
 * check a count without recounting from the edge each time.
 */
private fun DrawScope.drawBoardGrid(layout: BoardLayout, colors: RelicColors) {
    val rect = layout.boardRect
    val thin = layout.cellSize * 0.035f
    val thick = layout.cellSize * 0.075f

    for (i in 0..layout.boardSize) {
        val major = i % 5 == 0
        val width = if (major) thick else thin
        val color = if (major) colors.gridLineMajor else colors.gridLine
        val offset = i * layout.cellSize

        drawLine(
            color = color,
            start = Offset(rect.left + offset, rect.top),
            end = Offset(rect.left + offset, rect.bottom),
            strokeWidth = width,
        )
        drawLine(
            color = color,
            start = Offset(rect.left, rect.top + offset),
            end = Offset(rect.right, rect.top + offset),
            strokeWidth = width,
        )
    }
}

/**
 * Clue numbers in the gutters.
 *
 * Rows read left of the board, columns above it. An empty clue is shown as
 * "0": the model keeps "no runs" as an empty list, but a blank gutter looks
 * like missing information rather than useful information.
 */
fun DrawScope.drawClues(
    session: PuzzleSession,
    layout: BoardLayout,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val cluePad = layout.cellSize * 0.22f

    session.clues.rows.forEachIndexed { y, clue ->
        val measured = measurer.measure(text = clue.asRowText(), style = style)
        // Positioned from the board edge back, not from the gutter edge
        // forward. TextAlign.End would align within the measured box, which
        // shrinks to fit the text, so short clues would drift away from the
        // board and stop reading as belonging to their row.
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                x = layout.boardRect.left - cluePad - measured.size.width,
                y = layout.boardRect.top + y * layout.cellSize +
                    (layout.cellSize - measured.size.height) / 2f,
            ),
        )
    }

    session.clues.columns.forEachIndexed { x, clue ->
        val measured = measurer.measure(
            text = clue.asColumnText(),
            style = style.copy(textAlign = TextAlign.Center),
            constraints = Constraints(maxWidth = layout.cellSize.toInt().coerceAtLeast(1)),
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                x = layout.boardRect.left + x * layout.cellSize +
                    (layout.cellSize - measured.size.width) / 2f,
                y = layout.boardRect.top - cluePad - measured.size.height,
            ),
        )
    }
}

private fun LineClue.asRowText(): String =
    if (isEmpty) "0" else runs.joinToString(" ")

private fun LineClue.asColumnText(): String =
    if (isEmpty) "0" else runs.joinToString("\n")
