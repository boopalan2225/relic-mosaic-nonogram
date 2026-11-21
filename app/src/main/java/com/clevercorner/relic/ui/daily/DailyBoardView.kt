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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.CorruptionStyle
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.daily.isAccusable
import com.clevercorner.relic.domain.daily.pencilLines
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
    val foundStyle = clueStyle.copy(color = colors.gold, fontWeight = FontWeight.Bold)
    // Gold and softly blurred: "this ink is in doubt". Used for a Twin Ink marker and a smudged clue alike.
    val doubtStyle = clueStyle.copy(
        color = colors.gold,
        fontStyle = FontStyle.Italic,
        shadow = Shadow(color = colors.gold.copy(alpha = 0.7f), blurRadius = 7f),
    )
    val sealStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    // The Twin Ink marker is one glyph standing in for two readings, so it is drawn large enough to find.
    val twinMarkerStyle = doubtStyle.copy(fontSize = 20.sp, fontStyle = FontStyle.Normal, fontWeight = FontWeight.Bold)
    val restored = reveal > 0f

    // Lost and mirrored lines show a placeholder, and the gutter is sized from
    // what is *shown* (the false and the true clue both, so its width can
    // never hint at which line is corrupted).
    val hiddenClue = if (challenge.kind == ChallengeKind.MIRROR_RELIC) MirroredClue else MissingClue
    val rowTexts = session.clueTexts(LineOrientation.ROW, restored, hiddenClue)
    val columnTexts = session.clueTexts(LineOrientation.COLUMN, restored, hiddenClue)
    val gutters = remember(challenge.id, clueStyle) {
        measureClueGutters(
            rowTexts = challenge.gutterTexts(LineOrientation.ROW, hiddenClue),
            columnTexts = challenge.gutterTexts(LineOrientation.COLUMN, hiddenClue),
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
                        onTap = { point ->
                            val layout = layoutFor()
                            // A cell marks; a clue (Corrupted Tablet only) asks to flag it.
                            layout.cellAt(point)?.let(viewModel::tap) ?: layout.clueLineAt(point)?.let(viewModel::requestFlag)
                        },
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
                    val doubtful = session.pencilLines
                    // One rule for both axes: missing, found, in doubt, spent, or plain.
                    val styleOf = { line: LineRef, satisfied: Boolean ->
                        when {
                            !challenge.isClueVisible(line.orientation, line.index) && !restored -> missingStyle
                            session.flaggedLine == line -> foundStyle
                            line in doubtful -> if (challenge.twinReadings != null) twinMarkerStyle else doubtStyle
                            satisfied -> clueDoneStyle
                            else -> clueStyle
                        }
                    }
                    drawClueTexts(
                        layout = layout,
                        measurer = measurer,
                        rowTexts = rowTexts,
                        columnTexts = columnTexts,
                        rowStyle = { y -> styleOf(LineRef(LineOrientation.ROW, y), y in satisfiedRows) },
                        columnStyle = { x -> styleOf(LineRef(LineOrientation.COLUMN, x), x in satisfiedColumns) },
                    )
                    if (challenge.corruptionStyle == CorruptionStyle.GRAND_TOTAL) {
                        drawGrandSeal(layout, measurer, challenge.answerTotal, colors.gold, sealStyle)
                    }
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

private fun LineOrientation.text(clue: LineClue): String = when (this) {
    LineOrientation.ROW -> clue.asRowText()
    LineOrientation.COLUMN -> clue.asColumnText()
}

/**
 * Each line's clue as the gutter shows it right now: the player's printed
 * clue, a placeholder, a Twin Ink marker (the two readings live in the
 * objective line and the picker, not squeezed into one gutter slot), or
 * (finished) the truth.
 */
private fun DailySession.clueTexts(orientation: LineOrientation, restored: Boolean, hidden: String): List<String> =
    (0 until size).map { index ->
        when {
            restored -> orientation.text(challenge.clueFor(orientation, index, corrected = true))
            challenge.twinReadings != null && LineRef(orientation, index) in pencilLines -> TwinClue
            challenge.isClueVisible(orientation, index) -> orientation.text(clueAt(orientation, index))
            else -> hidden
        }
    }

/** Every text a line's gutter slot might ever hold, so sizing it reveals nothing. */
private fun DailyChallenge.gutterTexts(orientation: LineOrientation, hidden: String): List<String> =
    (0 until size).flatMap { index ->
        if (isClueVisible(orientation, index)) {
            listOf(false, true).map { corrected -> orientation.text(clueFor(orientation, index, corrected)) }
        } else {
            listOf(hidden)
        }
    }

/** Which line's clue a touch landed on: left of the board is a row clue, above it a column clue. */
private fun BoardLayout.clueLineAt(point: Offset): LineRef? {
    val withinRows = point.y >= boardRect.top && point.y < boardRect.bottom
    val withinColumns = point.x >= boardRect.left && point.x < boardRect.right
    return when {
        point.x < boardRect.left && withinRows ->
            LineRef(LineOrientation.ROW, ((point.y - boardRect.top) / cellSize).toInt().coerceIn(0, boardSize - 1))
        point.y < boardRect.top && withinColumns ->
            LineRef(LineOrientation.COLUMN, ((point.x - boardRect.left) / cellSize).toInt().coerceIn(0, boardSize - 1))
        else -> null
    }
}

/**
 * One cell for a screen reader. Selecting it only focuses; marking happens
 * through named actions, so exploring the board by touch never paints it
 * (section 19).
 */
@Composable
private fun DailyCellNode(session: DailySession, cell: CellCoord, viewModel: DailyDigViewModel) {
    val challenge = session.challenge
    val missing = stringResource(
        if (challenge.kind == ChallengeKind.MIRROR_RELIC) R.string.daily_clue_mirrored else R.string.daily_clue_missing,
    )
    val label = stringResource(
        R.string.cd_cell,
        cell.y + 1,
        cell.x + 1,
        if (challenge.isClueVisible(LineOrientation.ROW, cell.y)) session.spokenClue(LineOrientation.ROW, cell.y) else missing,
        if (challenge.isClueVisible(LineOrientation.COLUMN, cell.x)) session.spokenClue(LineOrientation.COLUMN, cell.x) else missing,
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
    val flagRow = stringResource(R.string.daily_action_flag_row, cell.y + 1)
    val flagColumn = stringResource(R.string.daily_action_flag_column, cell.x + 1)
    val rowLine = LineRef(LineOrientation.ROW, cell.y)
    val columnLine = LineRef(LineOrientation.COLUMN, cell.x)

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
                ) + listOfNotNull(
                    flagRow.takeIf { session.isAccusable(rowLine) }?.let { name ->
                        CustomAccessibilityAction(name) { viewModel.requestFlag(rowLine); true }
                    },
                    flagColumn.takeIf { session.isAccusable(columnLine) }?.let { name ->
                        CustomAccessibilityAction(name) { viewModel.requestFlag(columnLine); true }
                    },
                )
            }
        }
    )
}

/** A clue as a screen reader should hear it: a Twin Ink line names both readings, never one as fact. */
@Composable
private fun DailySession.spokenClue(orientation: LineOrientation, index: Int): String {
    val readings = challenge.twinReadings
    if (readings != null && LineRef(orientation, index) in pencilLines) {
        return stringResource(R.string.daily_clue_twin_spoken, readings[0].spoken(), readings[1].spoken())
    }
    return clueAt(orientation, index).spoken()
}
