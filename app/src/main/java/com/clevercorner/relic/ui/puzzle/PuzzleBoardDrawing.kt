package com.clevercorner.relic.ui.puzzle

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
    /** The radius of the board's outer corners, scaled with the cells so it looks the same at any size. */
    val cornerRadius: Float get() = cellSize * BoardCorner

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
 * How much room the clue numbers actually need, in pixels.
 *
 * **Measured, not estimated.** The gutters used to be reserved in *cells*
 * -- 0.62 of a cell per row number, 0.78 per column number -- which is
 * the wrong unit entirely: the clue style is a fixed sp size and does not
 * scale with the board, so a formula in cells is a guess that has to be
 * generous enough never to clip. It was, by roughly double. The player
 * paid for that guess twice: once in cell size, and once in a board that
 * sat jammed against the right-hand frame with a hand's width of empty
 * parchment on the left, because the gutter was reserving space the
 * numbers never used.
 *
 * Measuring costs one pass over 2N short strings, cached by the
 * [TextMeasurer], at the one moment the puzzle is loaded.
 */
data class ClueGutters(val rowWidth: Float, val columnHeight: Float)

fun measureClueGutters(
    session: PuzzleSession,
    measurer: TextMeasurer,
    style: TextStyle,
): ClueGutters = measureClueGutters(
    rowTexts = session.clues.rows.map { it.asRowText() },
    columnTexts = session.clues.columns.map { it.asColumnText() },
    measurer = measurer,
    style = style,
)

/**
 * The same measurement over already-formatted clue text, for boards whose
 * gutters show something other than the full clues -- a Lost Records slot
 * has to reserve the room its *placeholder* needs, never the room its
 * hidden runs would have needed, or the gutter would leak the answer.
 */
fun measureClueGutters(
    rowTexts: List<String>,
    columnTexts: List<String>,
    measurer: TextMeasurer,
    style: TextStyle,
): ClueGutters = ClueGutters(
    rowWidth = rowTexts.maxOf { measurer.measure(it, style).size.width }.toFloat(),
    columnHeight = columnTexts.maxOf { measurer.measure(it, style).size.height }.toFloat(),
)

/**
 * The gap between a clue and the board edge, in cells. Shared with
 * [drawClues], which must leave exactly the gap the layout reserved.
 */
const val CluePadCells = 0.2f

/**
 * Where the plaque's field actually is, as fractions of the whole image.
 *
 * The background art is not a rectangle of paper -- it is a gold frame with
 * a flower finial standing proud of its top edge, a peeled corner at the
 * upper left and a ruled flourish along the bottom. The board and its clue
 * numbers have to live inside the *field*, not inside the bitmap.
 *
 * These four numbers were **measured off the assets, not eyeballed**: mask
 * the pixels that are saturated gold, then find the flat field inside
 * them. There are two masters now, parchment and teal, and both were
 * measured -- they are cropped to one shared canvas so that they agree,
 * and the values below clear the wider of the two. `tools/frame-inset.py`
 * is the measurement; re-run it if either master is replaced. A guessed
 * inset is how the grid ended up sitting on the gold the first time.
 *
 * They are **tight on purpose**. Generous insets here are not a safety
 * margin, they are cells the player does not get: every percent of field
 * given back to the frame shrinks the grid inside it. The masters were
 * also cropped to their own alpha bounds for the same reason -- they used
 * to carry about 7% of fully transparent pixels around the outside, which
 * the layout dutifully reserved space for and the player saw as nothing
 * at all.
 *
 * They live next to the gutter functions deliberately: [layoutBoard] and
 * [boardAspectRatio] both have to agree about them, and a frame that
 * disagrees with the thing it frames is the whole class of bug this
 * arrangement exists to prevent.
 */
// Measured with tools/frame-inset.py: the flat field starts at 0.027/0.031
// (parchment, left/right) and 0.023 (teal). 0.038 leaves the board's heavy
// outer rule 0.7% (about 2.5dp at 360dp) clear of the nearest gold on the
// tighter side -- it was 0.045, which gave away ~1.5% of the width per side
// as empty margin. Going tighter than this puts the rule against the gold's
// shadow. Left and right are one value because the board is centred in the
// field; split them and it drifts off-centre in its own frame.
private const val FrameInsetLeft = 0.038f
private const val FrameInsetRight = 0.038f
private const val FrameInsetTop = 0.150f
// Deeper than the measurement alone asks for. The flat field ends at 0.051
// on the parchment master and 0.073 on the teal one, but the teal master
// also carries a ruled flourish *inside* its field along the bottom edge --
// so a value that merely clears the gold still parks the grid's last row on
// the rule. This clears the rule too.
private const val FrameInsetBottom = 0.105f

private const val FrameInnerWidth = 1f - FrameInsetLeft - FrameInsetRight
private const val FrameInnerHeight = 1f - FrameInsetTop - FrameInsetBottom

/**
 * The largest cell that fits a board, its clue gutters **and** the plaque
 * around them into [available].
 *
 * One function, two callers, and that is the point: the slot that sizes
 * the plaque and the layout that places the grid inside it have to agree
 * to the pixel, or the grid drifts off-centre in its own frame. Solving
 * for the cell is straightforward once the gutters are in pixels --
 *
 *     cell * boardSize + clueText + CluePadCells * cell = usable
 *
 * -- which rearranges to the expression below.
 */
private fun cellSizeFor(available: Size, boardSize: Int, gutters: ClueGutters): Float {
    val fromWidth = (available.width * FrameInnerWidth - gutters.rowWidth) / (boardSize + CluePadCells)
    val fromHeight = (available.height * FrameInnerHeight - gutters.columnHeight) / (boardSize + CluePadCells)
    return minOf(fromWidth, fromHeight).coerceAtLeast(1f)
}

/**
 * The plaque's ideal size within the space on offer: as large as the
 * space allows, shaped so the board and its gutters fill the field
 * exactly.
 *
 * This replaced a `boardAspectRatio` returning a single ratio. A ratio
 * cannot express this any more: the gutters are now an absolute number of
 * pixels rather than a multiple of the cell, so the shape of the whole
 * assembly depends on how big it ends up being.
 */
fun plaqueSizeFor(available: Size, boardSize: Int, gutters: ClueGutters): Size {
    val cell = cellSizeFor(available, boardSize, gutters)
    val side = cell * boardSize
    return Size(
        width = (side + gutters.rowWidth + CluePadCells * cell) / FrameInnerWidth,
        height = (side + gutters.columnHeight + CluePadCells * cell) / FrameInnerHeight,
    )
}

fun layoutBoard(
    available: Size,
    boardSize: Int,
    gutters: ClueGutters,
): BoardLayout {
    // Everything below measures against the field, not the canvas: the
    // frame's margin is spoken for before a single cell is sized.
    val usableWidth = available.width * FrameInnerWidth
    val usableHeight = available.height * FrameInnerHeight

    val cellSize = cellSizeFor(available, boardSize, gutters)
    val rowGutter = gutters.rowWidth + CluePadCells * cellSize
    val columnGutter = gutters.columnHeight + CluePadCells * cellSize
    val side = cellSize * boardSize

    // Centre the whole assembly, gutters included, within the field.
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
    blunderCells: Set<CellCoord> = emptySet(),
    blunderFade: Float = 0f,
    focus: CellCoord? = null,
) {
    drawBoardBackground(boardBackground)

    // Everything that lives on the grid is clipped to one rounded shape, so
    // the board has a single silhouette. Rounding only the sheet (as this
    // once did) is invisible: the artwork, the cell covers and the grid
    // lines are all square and are drawn over it, so the corners looked
    // square anyway.
    val boardShape = Path().apply {
        addRoundRect(RoundRect(layout.boardRect, CornerRadius(layout.cornerRadius)))
    }
    clipPath(boardShape) {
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
        drawBlunderFlash(session, blunderCells, blunderFade, layout, palette)
        drawHintHighlight(hintCells, layout, palette)
        drawFocusRing(focus, layout, palette)
    }

    // Over the clip edge, not inside it: a stroke inside the clip would lose
    // its outer half and be thinner on the outside than the grid rules are.
    drawBoardBorder(layout, palette)
}

/**
 * The mark that just cost a heart, going out like an ember.
 *
 * ### Why this is a flash and not a state
 *
 * A wrong fill used to be a permanent object on the board: a blood-red
 * tile with a white X cut out of it, which stayed there until the player
 * undid it. Three problems, in rising order of seriousness. It was the
 * loudest thing on a screen whose whole pitch is calm. It had no
 * relationship to the hearts, so a board could carry twenty red scars
 * with all three lamps still lit -- the punishment and the record of it
 * were two unrelated systems. And it was *useless information held in the
 * most expensive way*: once you know a cell is wrong, the cell is empty,
 * and "empty" is what a cross means.
 *
 * So the mark is corrected the instant the stroke lands (see
 * [com.clevercorner.relic.domain.puzzle.PuzzleSession.withMistakesCorrected])
 * and this draws over the top of it while the memory is warm: a wash of
 * the mistake colour that fades out, leaving whatever the correction put
 * there. One heart, one flash, no scar.
 *
 * The cross on the wash is drawn only where the board actually ends up
 * holding one -- a wrong *cross* is cleared rather than corrected, and
 * stamping the glyph anyway would flash the player the very mark that was
 * just taken away.
 *
 * Drawn *above* the grid so the fading wash does not take the rules with
 * it, and below the hint ring and cursor, which are live chrome.
 */
internal fun DrawScope.drawBlunderFlash(
    session: PuzzleSession,
    cells: Set<CellCoord>,
    fade: Float,
    layout: BoardLayout,
    palette: BoardPalette,
) {
    if (cells.isEmpty() || fade <= 0f) return
    for (cell in cells) {
        val rect = layout.cellRect(cell)
        drawRect(
            color = palette.mistake.copy(alpha = palette.mistake.alpha * fade),
            topLeft = rect.topLeft,
            size = rect.size,
        )
        if (session.marks[cell] == CellMark.CROSSED) {
            drawCellCross(rect, palette.onMistake.copy(alpha = fade), CrossWeightStrong)
        }
    }
}

/**
 * The cream sheet the puzzle is drawn on.
 *
 * Laid before the artwork so there is paper under every cell, and over the
 * plaque so the grid keeps a clean silhouette whichever master is behind
 * it. Paper in both themes -- see [BoardPalette]. A plain rectangle: the
 * rounded corners come from the clip in [drawPuzzleBoard], which has to
 * round the artwork and the cells as well, not just this.
 */
internal fun DrawScope.drawSheet(layout: BoardLayout, palette: BoardPalette) {
    drawRect(
        color = palette.cell,
        topLeft = layout.boardRect.topLeft,
        size = layout.boardRect.size,
    )
}

/**
 * The board's outer rule, with the same rounded corners the clip gives it.
 *
 * Replaces the first and last of the grid's straight rules: those run to
 * the square corners, so they would poke out past the curve. Same weight
 * and colour as them, so the edge reads as the grid's own.
 */
internal fun DrawScope.drawBoardBorder(layout: BoardLayout, palette: BoardPalette) {
    drawRoundRect(
        color = palette.rule,
        topLeft = layout.boardRect.topLeft,
        size = layout.boardRect.size,
        cornerRadius = CornerRadius(layout.cornerRadius),
        style = Stroke(width = layout.cellSize * MajorRuleWeight),
    )
}

/**
 * How round the board's corners are, in cells.
 *
 * "A bit": about 8dp on a phone. Enough to read as a soft, crafted object
 * rather than a spreadsheet, not so much that the corner cells lose their
 * own corners and a fill there looks bitten.
 */
private const val BoardCorner = 0.30f

/** The heavy rule's width in cells -- shared by the five-cell rules and the border. */
private const val MajorRuleWeight = 0.075f

/**
 * The plaque the whole assembly sits on: frame, field and all.
 *
 * Drawn to the full canvas rather than to the board, because [layoutBoard]
 * has already set the board and its clue gutters inside this image's flat
 * field. That is the entire contract between the two: the layout keeps off
 * the gold, so the background can simply fill the space it was given and
 * nothing has to be clipped or re-centred here.
 *
 * It is stretched, not fitted. The art is portrait and a board with its
 * gutters is nearer square, so fitting it would letterbox the plaque and
 * cost the board real size on a phone screen -- a frame is the one kind of
 * art that survives being stretched, and keeping the cells big matters
 * more than the finial's exact proportions.
 *
 * Which master arrives here is [puzzleBoardPlaque]'s business, not this
 * function's. It draws whatever bitmap it is handed.
 */
internal fun DrawScope.drawBoardBackground(background: ImageBitmap) {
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
internal fun DrawScope.drawFocusRing(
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
internal fun DrawScope.drawHintHighlight(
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

            when (session.marks[cell]) {
                // A correct fill was revealed above, so a fill still here
                // is one the answer disagrees with, mid-stroke -- the only
                // time one can exist, since committing the stroke corrects
                // it. Shown as a plain fill rather than as the artwork
                // underneath: the picture must never be usable to shortcut
                // the logic, and a cell that silently stayed blank under
                // the finger would read as a dropped touch.
                CellMark.FILLED -> drawRect(palette.solidFill, rect.topLeft, rect.size)

                // Including a cross the answer disagrees with. It draws as
                // an ordinary cross for the length of the stroke and is
                // cleared when the stroke lands: a cross that looked wrong
                // while the finger was still down would give the answer
                // away for free.
                CellMark.CROSSED -> {
                    drawRect(palette.cell, rect.topLeft, rect.size)
                    drawCellCross(layout.cellRect(cell), palette.cross, CrossWeightNormal)
                }

                CellMark.UNKNOWN -> drawRect(palette.cell, rect.topLeft, rect.size)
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
internal fun DrawScope.drawCellCross(rect: Rect, color: Color, weight: Float) {
    drawCrossGlyph(rect.center, rect.width / 2f, color, weight)
}

/**
 * Cell hairlines, with a heavier rule every five.
 *
 * The five-cell rule is not decoration. Counting a run of seven against an
 * unbroken 10-cell grid is genuinely hard, and the guide lines are how players
 * check a count without recounting from the edge each time.
 */
internal fun DrawScope.drawBoardGrid(layout: BoardLayout, palette: BoardPalette) {
    val rect = layout.boardRect
    val thin = layout.cellSize * 0.035f
    val thick = layout.cellSize * MajorRuleWeight

    // Interior rules only: the outer edge is [drawBoardBorder]'s, because a
    // straight rule would run out to the square corner the board no longer has.
    for (i in 1 until layout.boardSize) {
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
    val satisfiedRows = session.satisfiedRows
    val satisfiedColumns = session.satisfiedColumns
    drawClueTexts(
        layout = layout,
        measurer = measurer,
        rowTexts = session.clues.rows.map { it.asRowText() },
        columnTexts = session.clues.columns.map { it.asColumnText() },
        rowStyle = { y -> if (y in satisfiedRows) doneStyle else style },
        columnStyle = { x -> if (x in satisfiedColumns) doneStyle else style },
    )
}

/**
 * Positions already-formatted clue text in the gutters, one style per line.
 *
 * The layout half of [drawClues], shared so a board with its own idea of
 * what each gutter says (the Daily Dig's missing inscriptions) still lines
 * its numbers up with exactly the same arithmetic.
 */
fun DrawScope.drawClueTexts(
    layout: BoardLayout,
    measurer: TextMeasurer,
    rowTexts: List<String>,
    columnTexts: List<String>,
    rowStyle: (Int) -> TextStyle,
    columnStyle: (Int) -> TextStyle,
) {
    val cluePad = layout.cellSize * CluePadCells

    rowTexts.forEachIndexed { y, text ->
        val measured = measurer.measure(text = text, style = rowStyle(y))
        val top = layout.boardRect.top + y * layout.cellSize +
            (layout.cellSize - measured.size.height) / 2f
        val left = layout.boardRect.left - cluePad - measured.size.width

        // Positioned from the board edge back, not from the gutter edge
        // forward. TextAlign.End would align within the measured box, which
        // shrinks to fit the text, so short clues would drift away from the
        // board and stop reading as belonging to their row.
        drawText(textLayoutResult = measured, topLeft = Offset(left, top))
    }

    columnTexts.forEachIndexed { x, text ->
        val measured = measurer.measure(
            text = text,
            style = columnStyle(x).copy(textAlign = TextAlign.Center),
            constraints = Constraints(maxWidth = layout.cellSize.toInt().coerceAtLeast(1)),
        )
        val left = layout.boardRect.left + x * layout.cellSize +
            (layout.cellSize - measured.size.width) / 2f
        val top = layout.boardRect.top - cluePad - measured.size.height

        drawText(textLayoutResult = measured, topLeft = Offset(left, top))
    }
}

internal fun LineClue.asRowText(): String =
    if (isEmpty) "0" else runs.joinToString(" ")

internal fun LineClue.asColumnText(): String =
    if (isEmpty) "0" else runs.joinToString("\n")