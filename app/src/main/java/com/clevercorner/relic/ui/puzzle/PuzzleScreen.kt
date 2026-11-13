package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.ui.art.plotArtwork
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Puzzle screen: clues, board, and the few controls a calm puzzle needs.
 *
 * No timer, no lives, no fail state. Section 1, and it is load-bearing for the
 * whole product rather than a nicety.
 */
@Composable
fun PuzzleScreen(
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when (state.phase) {
            PuzzlePhase.LOADING -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            PuzzlePhase.FAILED_TO_LOAD -> Text(
                text = state.error ?: "Could not load this puzzle",
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
            )

            else -> PuzzleContent(state, viewModel, onBackToMap)
        }
    }
}

@Composable
private fun PuzzleContent(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val session = state.session ?: return
    val colors = RelicTheme.colors

    // 20 distinct clue strings per puzzle, so the cache never thrashes.
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val clueStyle = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary)

    val maxRowClues = remember(session.puzzleId) {
        session.clues.rows.maxOf { it.runs.size.coerceAtLeast(1) }
    }
    val maxColumnClues = remember(session.puzzleId) {
        session.clues.columns.maxOf { it.runs.size.coerceAtLeast(1) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                text = expedition.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = "Plot ${plot.column + 1}, ${plot.row + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(session.puzzleId, state.phase, state.paintMode) {
                        if (state.phase != PuzzlePhase.SOLVING) return@pointerInput
                        detectTapGestures { point ->
                            val layout = layoutBoard(
                                size.toSize(), session.size, maxRowClues, maxColumnClues
                            )
                            layout.cellAt(point)?.let { cell ->
                                viewModel.startStroke(cell)
                                viewModel.endStroke()
                            }
                        }
                    }
                    .pointerInput(session.puzzleId, state.phase, state.paintMode) {
                        if (state.phase != PuzzlePhase.SOLVING) return@pointerInput
                        val layout = {
                            layoutBoard(size.toSize(), session.size, maxRowClues, maxColumnClues)
                        }
                        detectDragGestures(
                            onDragStart = { point ->
                                layout().cellAt(point)?.let(viewModel::startStroke)
                            },
                            onDrag = { change, _ ->
                                layout().cellAt(change.position)?.let(viewModel::extendStroke)
                            },
                            onDragEnd = { viewModel.endStroke() },
                            onDragCancel = { viewModel.endStroke() },
                        )
                    }
            ) {
                val layout = layoutBoard(size, session.size, maxRowClues, maxColumnClues)
                val placement = plotArtwork(
                    source = expedition.art.size,
                    grid = expedition.grid,
                    plot = plot,
                    boardRect = layout.boardRect,
                )

                drawPuzzleBoard(
                    session = session,
                    grid = expedition.grid,
                    plot = plot,
                    artwork = state.artwork,
                    artPlacement = placement,
                    layout = layout,
                    colors = colors,
                    isComplete = state.isComplete,
                )
                drawClues(session, layout, measurer, clueStyle)
            }
        }

        if (state.isComplete) {
            RestoredActions(onBackToMap)
        } else {
            SolvingControls(state, viewModel)
        }
    }
}

@Composable
private fun SolvingControls(state: PuzzleUiState, viewModel: PuzzleViewModel) {
    val colors = RelicTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaintMode.entries.forEach { mode ->
            FilterChip(
                selected = state.paintMode == mode,
                onClick = { viewModel.setPaintMode(mode) },
                label = { Text(if (mode == PaintMode.FILL) "Fill" else "Cross") },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.action,
                    selectedLabelColor = Color.White,
                ),
            )
        }

        OutlinedButton(
            onClick = viewModel::undo,
            enabled = state.canUndo,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Undo")
        }
    }
}

@Composable
private fun RestoredActions(onBackToMap: () -> Unit) {
    val colors = RelicTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Patch restored",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Button(
            onClick = onBackToMap,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.action),
        ) {
            Text("Back to Map")
        }
    }
}
