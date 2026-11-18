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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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

/**
 * Clue gutters, measured **in cells**, so the numbers scale with the board
 * and stay legible instead of shrinking into the margin on small screens.
 *
 * Pulled out of [layoutBoard] because the panel that frames the board has
 * to reserve exactly the same space -- see [boardAspectRatio]. Two copies
 * of these constants is two chances for the frame to stop fitting what it
 * frames.
 */
private fun rowGutterCells(maxRowClues: Int): Float =
    (maxRowClues.coerceAtLeast(1) * 0.62f) + 0.55f

private fun columnGutterCells(maxColumnClues: Int): Float =
    (maxColumnClues.coerceAtLeast(1) * 0.78f) + 0.45f

/**
 * Where the plaque's parchment actually is, as fractions of the whole
 * image.
 *
 * The background art is not a rectangle of paper -- it is a gold frame with
 * a flower finial standing proud of its top edge, a peeled corner at the
 * upper left and a ruled flourish along the bottom. The board and its clue
 * numbers have to live inside the *parchment*, not inside the bitmap.
 *
 * These four numbers were **measured off the asset, not eyeballed**: build
 * a mask of "pixels that are not saturated gold", then take the largest
 * all-true axis-aligned rectangle in it. Three different saturation
 * thresholds agreed to within half a percent, which is the only reason to
 * trust them. Re-derive the same way if the art is ever replaced -- a
 * guessed inset is how the grid ended up sitting on the gold the first
 * time.
 *
 * They live next to the gutter functions deliberately: [layoutBoard] and
 * [boardAspectRatio] both have to agree about them, and a frame that
 * disagrees with the thing it frames is the whole class of bug this
 * arrangement exists to prevent.
 */
private const val FrameInsetLeft = 0.100f
private const val FrameInsetRight = 0.100f
private const val FrameInsetTop = 0.175f
private const val FrameInsetBottom = 0.115f

private const val FrameInnerWidth = 1f - FrameInsetLeft - FrameInsetRight
private const val FrameInnerHeight = 1f - FrameInsetTop - FrameInsetBottom

/**
 * Width-to-height of the board, its gutters *and* the plaque around them,
 * for callers that want to give it exactly the room it needs and not a
 * pixel more.
 *
 * A square board is not a square problem: five columns of row clues on a
 * puzzle with one row of column clues is a distinctly wide rectangle. The
 * frame then adds its own margin on each side, which is why the gutter
 * total is divided back up by the parchment's share of the image.
 */
fun boardAspectRatio(boardSize: Int, maxRowClues: Int, maxColumnClues: Int): Float =
    ((boardSize + rowGutterCells(maxRowClues)) / FrameInnerWidth) /
        ((boardSize + columnGutterCells(maxColumnClues)) / FrameInnerHeight)

fun layoutBoard(
    available: Size,
    boardSize: Int,
    maxRowClues: Int,
    maxColumnClues: Int,
): BoardLayout {
    val rowGutterCells = rowGutterCells(maxRowClues)
    val columnGutterCells = columnGutterCells(maxColumnClues)

    // Everything below measures against the parchment, not the canvas: the
    // frame's margin is spoken for before a single cell is sized.
    val usableWidth = available.width * FrameInnerWidth
    val usableHeight = available.height * FrameInnerHeight

    val cellSize = minOf(
        usableWidth / (boardSize + rowGutterCells),
        usableHeight / (boardSize + columnGutterCells),
    )

    val rowGutter = rowGutterCells * cellSize
    val columnGutter = columnGutterCells * cellSize
    val side = cellSize * boardSize

    // Centre the whole assembly, gutters included, within the parchment.
    val left = available.width * FrameInsetLeft +
        rowGutter + (usableWidth - (side + rowGutter)) / 2f
    val top = available.height * FrameInsetTop +
        columnGutter + (usableHeight - (side + columnGutter)) / 2f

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
    boardBackground: ImageBitmap,
    artPlacement: ArtPlacement,
    layout: BoardLayout,
    palette: BoardPalette,
    isComplete: Boolean,
    solidFill: Boolean = false,
    hintCells: List<CellCoord> = emptyList(),
    focus: CellCoord? = null,
) {
    drawBoardBackground(boardBackground)
    drawSheet(layout, palette)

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
        drawCellCovers(session, grid, plot, artPlacement, layout, palette, solidFill)
    }

    drawBoardGrid(layout, palette)
    drawHintHighlight(hintCells, layout, palette)
    drawFocusRing(focus, layout, palette)
}

/**
 * The cream sheet the puzzle is drawn on.
 *
 * Laid before the artwork so the sheet's rounded corners stay cream where
 * the square grid does not reach, and after the clue panels so it hides
 * the edge they are tucked behind.
 */
private fun DrawScope.drawSheet(layout: BoardLayout, palette: BoardPalette) {
    drawRoundRect(
        color = palette.cell,
        topLeft = layout.boardRect.topLeft,
        size = layout.boardRect.size,
        cornerRadius = CornerRadius(layout.cellSize * SheetCorner),
    )
}

private const val SheetCorner = 0.22f

/**
 * The plaque the whole assembly sits on: frame, parchment and all.
 *
 * Drawn to the full canvas rather than to the board, because [layoutBoard]
 * has already set the board and its clue gutters inside this image's
 * parchment area. That is the entire contract between the two: the layout
 * keeps off the gold, so the background can simply fill the space it was
 * given and nothing has to be clipped or re-centred here.
 *
 * It is stretched, not fitted. The art is portrait and a board with its
 * gutters is nearer square, so fitting it would letterbox the plaque and
 * cost the board real size on a phone screen -- a frame is the one kind of
 * art that survives being stretched, and keeping the cells big matters
 * more than the finial's exact proportions.
 */
private fun DrawScope.drawBoardBackground(background: ImageBitmap) {
    drawImage(
        image = background,
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
    )
}

/**
 * The gold cursor on the cell last touched. Outline, so it never hides a mark.
 *
 * This is the *whole* of the "you are here" cue now. The row-and-column wash
 * that used to accompany it is gone: it repainted a fifth of the board on
 * every finger movement, fought the artwork it was tinting, and pulled the
 * eye away from the only thing that actually needed pointing at.
 */
private fun DrawScope.drawFocusRing(
    focus: CellCoord?,
    layout: BoardLayout,
    palette: BoardPalette,
) {
    if (focus == null) return
    val stroke = layout.cellSize * 0.1f
    val rect = layout.cellRect(focus).deflate(stroke / 2f)
    drawRoundRect(
        color = palette.frame,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(layout.cellSize * 0.18f),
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
    palette: BoardPalette,
) {
    if (cells.isEmpty()) return
    val stroke = layout.cellSize * 0.12f
    for (cell in cells) {
        val rect = layout.cellRect(cell).deflate(stroke / 2f)
        drawRect(
            color = palette.frame,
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
    palette: BoardPalette,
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
                if (solidFill) drawRect(palette.solidFill, rect.topLeft, rect.size)
                continue
            }

            when {
                // A wrong fill shows as a mistake and reveals nothing. The
                // picture must never be usable to shortcut the logic.
                session.isMistake(cell) -> {
                    drawRect(palette.mistake, rect.topLeft, rect.size)
                    drawCellCross(layout.cellRect(cell), palette.cell, CrossWeightStrong)
                }

                session.marks[cell] == CellMark.CROSSED -> {
                    drawRect(palette.cell, rect.topLeft, rect.size)
                    drawCellCross(layout.cellRect(cell), palette.cross, CrossWeightNormal)
                }

                else -> drawRect(palette.cell, rect.topLeft, rect.size)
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
private fun DrawScope.drawBoardGrid(layout: BoardLayout, palette: BoardPalette) {
    val rect = layout.boardRect
    val thin = layout.cellSize * 0.035f
    val thick = layout.cellSize * 0.075f

    for (i in 0..layout.boardSize) {
        val major = i % 5 == 0
        val width = if (major) thick else thin
        val color = if (major) palette.rule else palette.gridLine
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
 * A line whose filled marks already satisfy its clue is drawn in [doneStyle]
 * instead -- the small, constant reward of a nonogram, and the thing that
 * stops the player re-counting a row they finished ten moves ago. The
 * satisfied sets are recomputed here rather than threaded through the call:
 * it is two scans of a hundred cells, and a cached copy is one more thing
 * that can disagree with the board it is describing.
 *
 * Nothing here reacts to the focused cell. Highlighting "the clue you are
 * working against" sounds helpful and in practice flickered a chip on and
 * off under the player's own hand while they were trying to read numbers.
 */
fun DrawScope.drawClues(
    session: PuzzleSession,
    layout: BoardLayout,
    measurer: TextMeasurer,
    style: TextStyle,
    doneStyle: TextStyle,
) {
    val cluePad = layout.cellSize * 0.3f
    val satisfiedRows = session.satisfiedRows
    val satisfiedColumns = session.satisfiedColumns

    session.clues.rows.forEachIndexed { y, clue ->
        val measured = measurer.measure(
            text = clue.asRowText(),
            style = if (y in satisfiedRows) doneStyle else style,
        )
        val top = layout.boardRect.top + y * layout.cellSize +
            (layout.cellSize - measured.size.height) / 2f
        val left = layout.boardRect.left - cluePad - measured.size.width

        // Positioned from the board edge back, not from the gutter edge
        // forward. TextAlign.End would align within the measured box, which
        // shrinks to fit the text, so short clues would drift away from the
        // board and stop reading as belonging to their row.
        drawText(textLayoutResult = measured, topLeft = Offset(left, top))
    }

    session.clues.columns.forEachIndexed { x, clue ->
        val lineStyle = if (x in satisfiedColumns) doneStyle else style
        val measured = measurer.measure(
            text = clue.asColumnText(),
            style = lineStyle.copy(textAlign = TextAlign.Center),
            constraints = Constraints(maxWidth = layout.cellSize.toInt().coerceAtLeast(1)),
        )
        val left = layout.boardRect.left + x * layout.cellSize +
            (layout.cellSize - measured.size.width) / 2f
        val top = layout.boardRect.top - cluePad - measured.size.height

        drawText(textLayoutResult = measured, topLeft = Offset(left, top))
    }
}

private fun LineClue.asRowText(): String =
    if (isEmpty) "0" else runs.joinToString(" ")

private fun LineClue.asColumnText(): String =
    if (isEmpty) "0" else runs.joinToString("\n")
