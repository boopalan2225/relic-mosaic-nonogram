package com.clevercorner.relic.ui.daily

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.ChallengeRules
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.daily.Release
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.ui.art.cropArtwork
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.common.CrossWeightNormal
import com.clevercorner.relic.ui.puzzle.BoardLayout
import com.clevercorner.relic.ui.puzzle.BoardPalette
import com.clevercorner.relic.ui.puzzle.drawBoardBackground
import com.clevercorner.relic.ui.puzzle.drawBoardBorder
import com.clevercorner.relic.ui.puzzle.drawBoardGrid
import com.clevercorner.relic.ui.puzzle.drawCellCross
import com.clevercorner.relic.ui.puzzle.drawFocusRing
import com.clevercorner.relic.ui.puzzle.drawHintHighlight
import com.clevercorner.relic.ui.puzzle.drawSheet

/** The two excavation materials a Daily Dig board adds to [BoardPalette]. */
data class DailyMaterials(val sediment: Color, val sedimentGrain: Color, val pencil: Color)

/**
 * Draws a Daily Dig board.
 *
 * ### The painting is underneath, continuously
 *
 * One composition crop is drawn **once** under the whole grid through
 * [cropArtwork] (section 20), then covered cell by cell. A filled cell is
 * simply a hole in the cover, so neighbouring fills show neighbouring
 * picture and adjacent cells join into real pieces of the painting -- never
 * a flat colour per cell, never a per-cell crop to round.
 *
 * ### Nothing here knows the answer
 *
 * Every FILLED mark opens its window, right or wrong; there is no
 * correctness-coded colour, pulse or flash. Only [reveal] -- driven by a
 * durable completion -- uncovers cells that were never filled.
 *
 * Draw order: plaque, sheet, art, covers, crosses, sketch hatching,
 * sediment, grid, release marker, hint and focus, border.
 */
internal fun DrawScope.drawDailyBoard(
    session: DailySession,
    artwork: ImageBitmap?,
    plaque: ImageBitmap,
    layout: BoardLayout,
    palette: BoardPalette,
    materials: DailyMaterials,
    solidFill: Boolean,
    focus: CellCoord?,
    hintCells: List<CellCoord>,
    /** Squares the last action got wrong: tinted for a moment, already corrected underneath. */
    blunders: Set<CellCoord>,
    blunderColor: Color,
    release: Release?,
    /** `0f` while solving, `1f` once the full composition stands uncovered. */
    reveal: Float,
) {
    drawBoardBackground(plaque)
    val board = layout.boardRect
    val cover = 1f - reveal

    clipPath(Path().apply { addRoundRect(RoundRect(board, CornerRadius(layout.cornerRadius))) }) {
        drawSheet(layout, palette)
        if (artwork != null) {
            clipRect(board.left, board.top, board.right, board.bottom) {
                drawArtwork(artwork, cropArtwork(session.challenge.composition.art.size, session.challenge.composition.crop, board))
            }
        }
        if (cover > 0f) {
            for (y in 0 until session.size) {
                for (x in 0 until session.size) {
                    drawCellCover(session, CellCoord(x, y), artwork, layout, palette, materials, solidFill, cover)
                }
            }
            drawBoardGrid(
                layout,
                palette.copy(
                    gridLine = palette.gridLine.copy(alpha = palette.gridLine.alpha * cover),
                    rule = palette.rule.copy(alpha = palette.rule.alpha * cover),
                ),
            )
            for (cell in blunders) {
                val rect = layout.cellRect(cell)
                drawRect(blunderColor.copy(alpha = BlunderAlpha * cover), rect.topLeft, rect.size)
            }
        }
        if (reveal == 0f) {
            if (session.challenge.rules is ChallengeRules.Mirror) drawMirrorFold(session.size, layout, palette)
            release?.let { drawReleaseMarker(it, session.size, layout, palette) }
            drawHintHighlight(hintCells, layout, palette)
            drawFocusRing(focus, layout, palette)
        }
    }
    if (cover > 0f) drawBoardBorder(layout, palette)
}

/** The red wash on a wrong square: strong enough to see, light enough to read the cross under it. */
private const val BlunderAlpha = 0.55f

private fun DrawScope.drawCellCover(
    session: DailySession,
    cell: CellCoord,
    artwork: ImageBitmap?,
    layout: BoardLayout,
    palette: BoardPalette,
    materials: DailyMaterials,
    solidFill: Boolean,
    alpha: Float,
) {
    // Half a pixel of bleed: adjacent float rectangles that merely touch can
    // leave a hairline of painting showing after rasterisation.
    val rect = layout.cellRect(cell).inflate(0.5f)
    if (!session.isAccessible(cell)) {
        drawSediment(rect, materials, alpha)
        return
    }
    when (session.marks[cell]) {
        // The window is open. Solid-fill mode (or art not yet decoded) stands
        // a flat colour in its place until the reveal.
        CellMark.FILLED -> if (solidFill || artwork == null) drawRect(palette.solidFill, rect.topLeft, rect.size, alpha)
        CellMark.CROSSED -> {
            drawRect(palette.cell, rect.topLeft, rect.size, alpha)
            drawCellCross(layout.cellRect(cell), palette.cross.copy(alpha = palette.cross.alpha * alpha), CrossWeightNormal)
        }
        CellMark.UNKNOWN -> drawRect(palette.cell, rect.topLeft, rect.size, alpha)
    }
    if (session.isSketch(cell)) drawPencil(layout.cellRect(cell), materials.pencil.copy(alpha = alpha))
}

/**
 * A provisional survey mark: a dashed inset outline plus light hatching, so
 * a sketch claim reads as different from a player's mark by shape, not
 * colour alone (section 15).
 */
internal fun DrawScope.drawPencil(rect: Rect, color: Color) {
    val inset = rect.width * 0.14f
    val inner = rect.deflate(inset)
    val stroke = rect.width * 0.05f
    drawRect(
        color = color,
        topLeft = inner.topLeft,
        size = inner.size,
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2f, stroke * 1.5f))),
    )
    val step = inner.width / 3f
    for (i in 1..2) {
        drawLine(color.copy(alpha = color.alpha * 0.55f), Offset(inner.left + step * i, inner.bottom), Offset(inner.left, inner.bottom - step * i), stroke * 0.6f)
    }
}

/** Packed earth over a sealed region: opaque, grained, never a padlock. */
internal fun DrawScope.drawSediment(rect: Rect, materials: DailyMaterials, alpha: Float) {
    drawRect(materials.sediment, rect.topLeft, rect.size, alpha)
    val grain = materials.sedimentGrain.copy(alpha = materials.sedimentGrain.alpha * alpha * 0.35f)
    val step = rect.width / 3f
    for (i in 0..3) {
        drawLine(grain, Offset(rect.left + step * i, rect.top), Offset(rect.left, rect.top + step * i), rect.width * 0.04f)
    }
}

/** The fold of a Mirror Relic: a dashed gold line down the middle, where the board reflects onto itself. */
private fun DrawScope.drawMirrorFold(size: Int, layout: BoardLayout, palette: BoardPalette) {
    val x = layout.boardRect.left + layout.cellSize * size / 2f
    val width = layout.cellSize * 0.08f
    drawLine(
        color = palette.frame,
        start = Offset(x, layout.boardRect.top),
        end = Offset(x, layout.boardRect.bottom),
        strokeWidth = width,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(width * 3f, width * 2f)),
    )
}

/** A dashed gold frame round the line whose resolution lifts the next covering. */
private fun DrawScope.drawReleaseMarker(release: Release, size: Int, layout: BoardLayout, palette: BoardPalette) {
    val cells = release.line.cells(size)
    val first = layout.cellRect(cells.first())
    val last = layout.cellRect(cells.last())
    val frame = Rect(first.left, first.top, last.right, last.bottom).deflate(layout.cellSize * 0.06f)
    drawLineFrame(frame, layout.cellSize, palette.frame)
}

/** The dashed gold rounded frame, shared by the live board and the help diagrams. */
internal fun DrawScope.drawLineFrame(frame: Rect, cellSize: Float, color: Color) {
    val width = cellSize * 0.08f
    drawRoundRect(
        color = color,
        topLeft = frame.topLeft,
        size = frame.size,
        cornerRadius = CornerRadius(cellSize * 0.18f),
        style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(width * 3f, width * 2f))),
    )
}
