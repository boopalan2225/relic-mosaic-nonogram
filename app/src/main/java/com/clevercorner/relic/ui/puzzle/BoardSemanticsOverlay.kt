package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.PuzzleSession

/**
 * An invisible, focusable node per cell, laid over the Canvas board.
 *
 * A Canvas is a single opaque node to a screen reader: without this, the
 * entire puzzle is one unlabelled rectangle. Section 7 asks for screen-reader
 * cell and clue labels, and the only way to give a drawn board real
 * accessibility is to put a semantics tree on top of it.
 *
 * Each node carries its coordinates, its row and column clues, and its
 * current mark, so a player can explore the grid by touch and hear "row 3,
 * column 5, row clue 4 2, column clue 1 1, empty". Activating a node paints
 * it, which also gives switch-access and keyboard users a way to play.
 *
 * The overlay is positioned from the very same [BoardLayout] the Canvas draws
 * from, so the two cannot drift apart.
 */
@Composable
fun BoardSemanticsOverlay(
    session: PuzzleSession,
    layout: BoardLayout,
    onCellActivated: (CellCoord) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoardSemanticsLayout(session.size, layout, modifier) { cell ->
        CellSemanticsNode(session, cell, onCellActivated)
    }
}

/**
 * One semantics node per cell, placed from [layout]. The geometry half of
 * [BoardSemanticsOverlay], shared with boards that describe and act on
 * their cells differently (the Daily Dig's sketch, seals and explicit
 * Fill / Cross / Clear actions).
 */
@Composable
internal fun BoardSemanticsLayout(
    size: Int,
    layout: BoardLayout,
    modifier: Modifier = Modifier,
    node: @Composable (CellCoord) -> Unit,
) {
    val cellPx = layout.cellSize.toInt().coerceAtLeast(1)

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            for (y in 0 until size) {
                for (x in 0 until size) {
                    node(CellCoord(x, y))
                }
            }
        },
    ) { measurables, constraints ->
        val cellConstraints = Constraints.fixed(cellPx, cellPx)
        val placeables = measurables.map { it.measure(cellConstraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                val x = index % size
                val y = index / size
                placeable.place(
                    x = (layout.boardRect.left + x * layout.cellSize).toInt(),
                    y = (layout.boardRect.top + y * layout.cellSize).toInt(),
                )
            }
        }
    }
}

@Composable
private fun CellSemanticsNode(
    session: PuzzleSession,
    cell: CellCoord,
    onCellActivated: (CellCoord) -> Unit,
) {
    val label = stringResource(
        R.string.cd_cell,
        cell.y + 1,
        cell.x + 1,
        session.clues.rows[cell.y].spoken(),
        session.clues.columns[cell.x].spoken(),
    )
    val state = stringResource(
        when (session.marks[cell]) {
            CellMark.FILLED -> R.string.cd_cell_filled
            CellMark.CROSSED -> R.string.cd_cell_crossed
            CellMark.UNKNOWN -> R.string.cd_cell_unknown
        }
    )

    Box(
        Modifier.semantics {
            contentDescription = label
            stateDescription = state
            role = Role.Switch
            onClick { onCellActivated(cell); true }
        }
    )
}

/** Clue runs as something a screen reader can read aloud. */
internal fun LineClue.spoken(): String = if (isEmpty) "0" else runs.joinToString(" ")
