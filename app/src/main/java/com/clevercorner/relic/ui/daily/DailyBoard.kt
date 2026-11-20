package com.clevercorner.relic.ui.daily

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.PuzzleSession
import com.clevercorner.relic.ui.common.CrossWeightNormal
import com.clevercorner.relic.ui.puzzle.BoardLayout
import com.clevercorner.relic.ui.puzzle.BoardPalette
import com.clevercorner.relic.ui.puzzle.drawBlunderFlash
import com.clevercorner.relic.ui.puzzle.drawBoardBackground
import com.clevercorner.relic.ui.puzzle.drawBoardBorder
import com.clevercorner.relic.ui.puzzle.drawBoardGrid
import com.clevercorner.relic.ui.puzzle.drawCellCross
import com.clevercorner.relic.ui.puzzle.drawFocusRing
import com.clevercorner.relic.ui.puzzle.drawHintHighlight
import com.clevercorner.relic.ui.puzzle.drawSheet

/**
 * The Daily Dig board.
 *
 * ### Why this is not `drawPuzzleBoard`
 *
 * On an expedition, a correct fill *uncovers a window onto the artwork* --
 * the board is a lid over a painting, and `drawPuzzleBoard` spends most of
 * its length on `ArtPlacement`, UV rectangles and cell covers to make that
 * illusion seamless.
 *
 * Here there is no painting underneath. The filled cells **are** the
 * artifact: ink on paper, the outline of an object recorded in a field
 * notebook. Nothing to uncover, nothing to align, no artwork to load. Asking
 * one function to do both would mean a nullable artwork, a nullable grid, a
 * nullable plot and a branch down the middle of its hottest loop.
 *
 * Everything the two boards genuinely share -- the sheet, the grid, the
 * border, the focus ring, the hint rings, the blunder flash, the cross
 * glyph -- is imported from that file rather than copied. What is left here
 * is only the part that is actually different.
 */
fun DrawScope.drawDailyBoard(
    session: PuzzleSession,
    boardBackground: ImageBitmap,
    layout: BoardLayout,
    palette: BoardPalette,
    focusedCell: CellCoord?,
    hintCells: List<CellCoord>,
    blunderCells: Set<CellCoord>,
    blunderFade: Float,
    /**
     * How solid the silhouette is, `0f..1f`.
     *
     * Below 1f the ink keeps its cell gaps and the grid shows through; at
     * 1f the cells have merged into one continuous shape. This is the
     * `RESOLVE` beat of the reveal, and it is a parameter rather than a
     * separate draw call so the board never has to swap renderers
     * mid-animation.
     */
    merge: Float = 0f,
) {
    drawBoardBackground(boardBackground)

    val clip = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                rect = layout.boardRect,
                cornerRadius = CornerRadius(layout.cornerRadius),
            )
        )
    }

    clipPath(clip) {
        drawSheet(layout, palette)
        drawSilhouette(session, layout, palette, merge)
        // Grid and crosses fade out together as the ink merges: they are
        // the apparatus of solving, and the reveal is the moment the
        // apparatus stops mattering.
        if (merge < 1f) {
            drawCrosses(session, layout, palette, alpha = 1f - merge)
            drawBoardGrid(layout, palette)
        }
        drawBlunderFlash(session, blunderCells, blunderFade, layout, palette)
    }

    if (merge < 1f) {
        drawBoardBorder(layout, palette)
        drawHintHighlight(hintCells, layout, palette)
        drawFocusRing(focusedCell, layout, palette)
    }
}

/**
 * The artifact itself: every correctly filled cell, in ink.
 *
 * Only cells the answer agrees with are drawn. That is not leniency, it is
 * a consequence of how the board already behaves -- a wrong fill is
 * corrected to a cross the moment the stroke commits
 * ([PuzzleSession.withMistakesCorrected]), so by the time anything is drawn
 * a filled mark and a correct filled mark are the same set. Testing for it
 * anyway keeps this honest if that ever changes.
 *
 * [merge] closes the gaps between neighbours. At 0f each cell is inset and
 * rounded, so the board reads as a grid being filled in; at 1f the insets
 * are gone and adjacent cells share edges, so it reads as one object. The
 * overlap at full merge is deliberate: adjacent float rectangles that
 * merely touch leave hairlines, which would crack the silhouette along
 * every cell boundary at exactly the moment it should look solid.
 */
private fun DrawScope.drawSilhouette(
    session: PuzzleSession,
    layout: BoardLayout,
    palette: BoardPalette,
    merge: Float,
) {
    val inset = layout.cellSize * CellInset * (1f - merge)
    val bleed = layout.cellSize * CellBleed * merge
    val radius = layout.cellSize * CellCorner * (1f - merge)

    for (y in 0 until session.size) {
        for (x in 0 until session.size) {
            if (session.marks[x, y] != CellMark.FILLED) continue
            if (!session.solution.isFilled(x, y)) continue

            val rect = layout.cellRect(CellCoord(x, y))
            val drawn = Rect(
                left = rect.left + inset - bleed,
                top = rect.top + inset - bleed,
                right = rect.right - inset + bleed,
                bottom = rect.bottom - inset + bleed,
            )
            drawRoundRect(
                color = palette.solidFill,
                topLeft = drawn.topLeft,
                size = drawn.size,
                cornerRadius = CornerRadius(radius),
            )
        }
    }
}

/** The player's own "nothing here" marks. Annotation, never part of the find. */
private fun DrawScope.drawCrosses(
    session: PuzzleSession,
    layout: BoardLayout,
    palette: BoardPalette,
    alpha: Float,
) {
    if (alpha <= 0f) return
    val color: Color = palette.cross.copy(alpha = palette.cross.alpha * alpha)
    for (y in 0 until session.size) {
        for (x in 0 until session.size) {
            if (session.marks[x, y] != CellMark.CROSSED) continue
            drawCellCross(layout.cellRect(CellCoord(x, y)), color, CrossWeightNormal)
        }
    }
}

/** How far each inked cell sits inside its own square while solving. */
private const val CellInset = 0.06f

/** How far neighbours overlap once merged, to kill seam hairlines. */
private const val CellBleed = 0.02f

/** Corner rounding of an inked cell while solving, in cells. */
private const val CellCorner = 0.16f
