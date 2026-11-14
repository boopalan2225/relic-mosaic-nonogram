package com.clevercorner.relic.ui.puzzle

import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.unit.toSize
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.cellUv
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.PuzzleSession
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.common.CrossWeightNormal
import com.clevercorner.relic.ui.common.CrossWeightStrong
import com.clevercorner.relic.ui.common.drawCrossGlyph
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
    solidFill: Boolean = false,
    hintCells: List<CellCoord> = emptyList(),
    focus: CellCoord? = null,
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
        drawCellCovers(session, grid, plot, artPlacement, layout, colors, solidFill)
        // Above the covers so it tints them, below the grid so the rules
        // stay crisp through it.
        drawCrosshair(focus, layout, colors)
    }

    drawBoardGrid(layout, colors)
    drawBoardFrame(layout, colors)
    drawHintHighlight(hintCells, layout, colors)
    if (!isComplete) drawFocusRing(focus, layout, colors)
}

/**
 * Tints the row and column of the cell under the finger.
 *
 * This is the one piece of the board design that is not decoration: a
 * nonogram is read by sighting along a line, and on a 15x15 grid the eye
 * loses the row between the clue and the cell it is checking. The wash is
 * what makes "which row am I on" answerable without counting.
 */
private fun DrawScope.drawCrosshair(
    focus: CellCoord?,
    layout: BoardLayout,
    colors: RelicColors,
) {
    if (focus == null) return
    val rect = layout.boardRect

    drawRect(
        color = colors.crosshair,
        topLeft = Offset(rect.left, rect.top + focus.y * layout.cellSize),
        size = Size(rect.width, layout.cellSize),
    )
    drawRect(
        color = colors.crosshair,
        topLeft = Offset(rect.left + focus.x * layout.cellSize, rect.top),
        size = Size(layout.cellSize, rect.height),
    )
}

/** The gold cursor on the cell itself. Outline, so it never hides a mark. */
private fun DrawScope.drawFocusRing(
    focus: CellCoord?,
    layout: BoardLayout,
    colors: RelicColors,
) {
    if (focus == null) return
    val stroke = layout.cellSize * 0.1f
    val rect = layout.cellRect(focus).deflate(stroke / 2f)
    drawRoundRect(
        color = colors.gold,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(layout.cellSize * 0.18f),
        style = Stroke(width = stroke),
    )
}

/** One warm rule around the whole grid, as the design frames it. */
private fun DrawScope.drawBoardFrame(layout: BoardLayout, colors: RelicColors) {
    val stroke = layout.cellSize * 0.07f
    drawRoundRect(
        color = colors.boardFrame,
        topLeft = layout.boardRect.topLeft,
        size = layout.boardRect.size,
        cornerRadius = CornerRadius(layout.cellSize * 0.22f),
        style = Stroke(width = stroke),
    )
}

/**
 * Rings the cells the current hint is talking about.
 *
 * Drawn above the grid so it is never half-hidden by a major rule line, and
 * as an outline rather than a fill so it cannot be mistaken for a mark the
 * player made.
 */
private fun DrawScope.drawHintHighlight(
    cells: List<CellCoord>,
    layout: BoardLayout,
    colors: RelicColors,
) {
    if (cells.isEmpty()) return
    val stroke = layout.cellSize * 0.12f
    for (cell in cells) {
        val rect = layout.cellRect(cell).deflate(stroke / 2f)
        drawRect(
            color = colors.gold,
            topLeft = rect.topLeft,
            size = rect.size,
            style = Stroke(width = stroke),
        )
    }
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
    solidFill: Boolean,
) {
    val bleed = 0.5f

    for (y in 0 until session.size) {
        for (x in 0 until session.size) {
            val cell = CellCoord(x, y)
            val rect = placement
                .uvToRect(grid.cellUv(plot, cell, session.size))
                .inflate(bleed)

            if (session.isRevealed(cell)) {
                // Solid-fill mode (§7): some players find the image windows
                // interfere with reading the grid, so the reward is withheld
                // until completion and a flat colour stands in meanwhile.
                if (solidFill) drawRect(colors.cellFilledSolid, rect.topLeft, rect.size)
                continue
            }

            when {
                // A wrong fill shows as a mistake and reveals nothing. The
                // picture must never be usable to shortcut the logic.
                session.isMistake(cell) -> {
                    drawRect(colors.cellMistake, rect.topLeft, rect.size)
                    drawCellCross(layout.cellRect(cell), colors.cellUnknown, CrossWeightStrong)
                }

                session.marks[cell] == CellMark.CROSSED -> {
                    drawRect(colors.cellUnknown, rect.topLeft, rect.size)
                    drawCellCross(layout.cellRect(cell), colors.cellCrossed, CrossWeightNormal)
                }

                else -> drawRect(colors.cellUnknown, rect.topLeft, rect.size)
            }
        }
    }
}

/**
 * The player's "known empty" mark, centred in a cell.
 *
 * Thin wrapper over the shared [drawCrossGlyph] -- the board speaks in cell
 * rectangles, the glyph speaks in centre-and-radius, and this is the one
 * place that translation happens.
 */
private fun DrawScope.drawCellCross(rect: Rect, color: Color, weight: Float) {
    drawCrossGlyph(rect.center, rect.width / 2f, color, weight)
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
 *
 * The clues for [focus]'s row and column get a chip behind them, finishing
 * the crosshair the board draws across the cells. Without it the wash stops
 * at the board edge and the player still has to count to find which number
 * they are working against -- which is the whole problem the crosshair
 * exists to solve.
 */
fun DrawScope.drawClues(
    session: PuzzleSession,
    layout: BoardLayout,
    measurer: TextMeasurer,
    style: TextStyle,
    colors: RelicColors,
    focus: CellCoord? = null,
) {
    val cluePad = layout.cellSize * 0.22f

    session.clues.rows.forEachIndexed { y, clue ->
        val measured = measurer.measure(text = clue.asRowText(), style = style)
        val top = layout.boardRect.top + y * layout.cellSize +
            (layout.cellSize - measured.size.height) / 2f
        val left = layout.boardRect.left - cluePad - measured.size.width

        if (focus?.y == y) {
            drawClueChip(
                Rect(Offset(left, top), measured.size.toSize()),
                layout,
                colors,
            )
        }
        // Positioned from the board edge back, not from the gutter edge
        // forward. TextAlign.End would align within the measured box, which
        // shrinks to fit the text, so short clues would drift away from the
        // board and stop reading as belonging to their row.
        drawText(textLayoutResult = measured, topLeft = Offset(left, top))
    }

    session.clues.columns.forEachIndexed { x, clue ->
        val measured = measurer.measure(
            text = clue.asColumnText(),
            style = style.copy(textAlign = TextAlign.Center),
            constraints = Constraints(maxWidth = layout.cellSize.toInt().coerceAtLeast(1)),
        )
        val left = layout.boardRect.left + x * layout.cellSize +
            (layout.cellSize - measured.size.width) / 2f
        val top = layout.boardRect.top - cluePad - measured.size.height

        if (focus?.x == x) {
            drawClueChip(
                Rect(Offset(left, top), measured.size.toSize()),
                layout,
                colors,
            )
        }
        drawText(textLayoutResult = measured, topLeft = Offset(left, top))
    }
}

/** Rounded chip behind an active clue, padded off the text's tight box. */
private fun DrawScope.drawClueChip(
    textRect: Rect,
    layout: BoardLayout,
    colors: RelicColors,
) {
    val padX = layout.cellSize * 0.18f
    val padY = layout.cellSize * 0.08f
    val chip = Rect(
        left = textRect.left - padX,
        top = textRect.top - padY,
        right = textRect.right + padX,
        bottom = textRect.bottom + padY,
    )
    drawRoundRect(
        color = colors.crosshairClue,
        topLeft = chip.topLeft,
        size = chip.size,
        cornerRadius = CornerRadius(chip.height / 2f),
    )
}

private fun LineClue.asRowText(): String =
    if (isEmpty) "0" else runs.joinToString(" ")

private fun LineClue.asColumnText(): String =
    if (isEmpty) "0" else runs.joinToString("\n")
