package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.toSize
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.ui.puzzle.BoardLayout
import com.clevercorner.relic.ui.puzzle.BoardSemanticsLayout
import com.clevercorner.relic.ui.puzzle.BoardSlot
import com.clevercorner.relic.ui.puzzle.asColumnText
import com.clevercorner.relic.ui.puzzle.asRowText
import com.clevercorner.relic.ui.puzzle.detectBoardGestures
import com.clevercorner.relic.ui.puzzle.drawClueTexts
import com.clevercorner.relic.ui.puzzle.layoutBoard
import com.clevercorner.relic.ui.puzzle.measureClueGutters
import com.clevercorner.relic.ui.puzzle.puzzleBoardPlaque
import com.clevercorner.relic.ui.puzzle.rememberBoardPalette
import com.clevercorner.relic.ui.puzzle.spoken
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The Daily Dig board: drawing, clues, gestures and screen-reader tree.
 *
 * Interactive only while [interactive]; the completion reveal reuses the very
 * same geometry, so the artwork uncovers in place rather than jumping to a
 * different frame.
 */
@Composable
internal fun DailyBoard(
    state: DailyDigUiState,
    session: DailySession,
    artwork: ImageBitmap?,
    reveal: Float,
    viewModel: DailyDigViewModel,
    onArtBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val challenge = session.challenge
    val palette = rememberBoardPalette()
    val colors = RelicTheme.colors
    val materials = DailyMaterials(sediment = colors.digSoil, sedimentGrain = colors.digStone, pencil = palette.cross)
    val plaque = puzzleBoardPlaque()
    val measurer = rememberTextMeasurer()
    val clueStyle = MaterialTheme.typography.labelMedium.copy(color = palette.clueInk)
    val clueDoneStyle = clueStyle.copy(color = palette.clueSpent)
    val missingStyle = clueStyle.copy(color = palette.frame, fontStyle = FontStyle.Italic)
    val restored = reveal > 0f

    // Lost lines show a placeholder, and the gutter is sized from what is
    // *shown*, so its width can never hint at how long a lost clue was.
    val rowTexts = (0 until session.size).map { y ->
        clueText(challenge.isClueVisible(LineOrientation.ROW, y) || restored, challenge.clues.rows[y]) { it.asRowText() }
    }
    val columnTexts = (0 until session.size).map { x ->
        clueText(challenge.isClueVisible(LineOrientation.COLUMN, x) || restored, challenge.clues.columns[x]) { it.asColumnText() }
    }
    val gutters = remember(challenge.id, clueStyle) {
        measureClueGutters(
            rowTexts = (0 until session.size).map { clueText(challenge.isClueVisible(LineOrientation.ROW, it), challenge.clues.rows[it]) { c -> c.asRowText() } },
            columnTexts = (0 until session.size).map { clueText(challenge.isClueVisible(LineOrientation.COLUMN, it), challenge.clues.columns[it]) { c -> c.asColumnText() } },
            measurer = measurer,
            style = clueStyle,
        )
    }
    var boardLayout by remember(challenge.id) { mutableStateOf<BoardLayout?>(null) }

    BoardSlot(boardSize = session.size, gutters = gutters, modifier = modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { boardLayout = layoutBoard(it.toSize(), session.size, gutters) }
                .onGloballyPositioned { coordinates ->
                    val board = layoutBoard(coordinates.size.toSize(), session.size, gutters).boardRect
                    onArtBounds(Rect(coordinates.localToRoot(board.topLeft), coordinates.localToRoot(board.bottomRight)))
                }
                .pointerInput(challenge.id, state.canPlay, state.paintMode) {
                    if (!state.canPlay) return@pointerInput
                    val layoutFor = { layoutBoard(size.toSize(), session.size, gutters) }
                    detectBoardGestures(
                        onPaintStart = { point -> layoutFor().cellAt(point)?.let(viewModel::startStroke) },
                        onPaintContinue = { point -> layoutFor().cellAt(point)?.let(viewModel::extendStroke) },
                        onPaintFinish = viewModel::endStroke,
                        onTap = { point -> layoutFor().cellAt(point)?.let(viewModel::tap) },
                        onTransform = { _, _ -> },
                        onPaintCancel = viewModel::cancelStroke,
                    )
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val layout = layoutBoard(size, session.size, gutters)
                drawDailyBoard(
                    session = session,
                    artwork = artwork,
                    plaque = plaque,
                    layout = layout,
                    palette = palette,
                    materials = materials,
                    solidFill = state.solidFillMode,
                    focus = state.focusedCell.takeIf { state.canPlay },
                    hintCells = state.hintCells,
                    blunders = state.blunderCells,
                    blunderColor = colors.mistake,
                    release = session.nextRelease,
                    reveal = reveal,
                )
                if (reveal < 1f) {
                    val satisfiedRows = session.satisfiedRows
                    val satisfiedColumns = session.satisfiedColumns
                    drawClueTexts(
                        layout = layout,
                        measurer = measurer,
                        rowTexts = rowTexts,
                        columnTexts = columnTexts,
                        rowStyle = { y ->
                            when {
                                !challenge.isClueVisible(LineOrientation.ROW, y) && !restored -> missingStyle
                                y in satisfiedRows -> clueDoneStyle
                                else -> clueStyle
                            }
                        },
                        columnStyle = { x ->
                            when {
                                !challenge.isClueVisible(LineOrientation.COLUMN, x) && !restored -> missingStyle
                                x in satisfiedColumns -> clueDoneStyle
                                else -> clueStyle
                            }
                        },
                    )
                }
            }

            val layout = boardLayout
            if (layout != null && state.canPlay) {
                BoardSemanticsLayout(session.size, layout) { cell ->
                    DailyCellNode(session, cell, viewModel)
                }
            }
        }
    }
}

private inline fun clueText(visible: Boolean, clue: LineClue, format: (LineClue) -> String): String =
    if (visible) format(clue) else MissingClue

/** A worn inscription: unmistakably not a `0`, and not a count of anything. */
private const val MissingClue = "?"

/**
 * One cell for a screen reader. Selecting it only focuses; marking happens
 * through named actions, so exploring the board by touch never paints it
 * (section 19).
 */
@Composable
private fun DailyCellNode(session: DailySession, cell: CellCoord, viewModel: DailyDigViewModel) {
    val challenge = session.challenge
    val missing = stringResource(R.string.daily_clue_missing)
    val label = stringResource(
        R.string.cd_cell,
        cell.y + 1,
        cell.x + 1,
        if (challenge.isClueVisible(LineOrientation.ROW, cell.y)) challenge.clues.rows[cell.y].spoken() else missing,
        if (challenge.isClueVisible(LineOrientation.COLUMN, cell.x)) challenge.clues.columns[cell.x].spoken() else missing,
    )
    val mark = stringResource(
        when (session.marks[cell]) {
            CellMark.FILLED -> R.string.cd_cell_filled
            CellMark.CROSSED -> R.string.cd_cell_crossed
            CellMark.UNKNOWN -> R.string.cd_cell_unknown
        }
    )
    val state = when {
        !session.isAccessible(cell) -> stringResource(R.string.daily_cell_covered)
        session.isSketch(cell) -> stringResource(R.string.daily_cell_pencilled, mark)
        else -> mark
    }
    val fill = stringResource(R.string.daily_action_fill)
    val cross = stringResource(R.string.daily_action_cross)
    val clear = stringResource(R.string.daily_action_clear)

    Box(
        Modifier.semantics {
            contentDescription = label
            stateDescription = state
            onClick { viewModel.focus(cell); true }
            if (session.isAccessible(cell)) {
                customActions = listOf(
                    CustomAccessibilityAction(fill) { viewModel.setMark(cell, CellMark.FILLED); true },
                    CustomAccessibilityAction(cross) { viewModel.setMark(cell, CellMark.CROSSED); true },
                    CustomAccessibilityAction(clear) { viewModel.setMark(cell, CellMark.UNKNOWN); true },
                )
            }
        }
    )
}
