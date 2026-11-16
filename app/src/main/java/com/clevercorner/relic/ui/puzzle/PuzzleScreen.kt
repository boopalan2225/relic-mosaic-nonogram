package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.ui.art.plotArtwork
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.HomeButton
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.CrossGlyph
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.LightbulbGlyph
import com.clevercorner.relic.ui.common.PlotThumbnail
import com.clevercorner.relic.ui.common.UndoGlyph
import com.clevercorner.relic.ui.common.labelRes
import com.clevercorner.relic.ui.theme.RelicTheme
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.roundToInt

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
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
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

            else -> PuzzleContent(state, viewModel, onBackToMap, onHome, onSettings)
        }
    }
}

@Composable
private fun PuzzleContent(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PuzzleHeader(state, onBackToMap, onHome, onSettings)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            BoardViewport(
                state = state,
                viewModel = viewModel,
                maxRowClues = maxRowClues,
                maxColumnClues = maxColumnClues,
                measurer = measurer,
                clueStyle = clueStyle,
            )
        }

        state.hint?.let { hint ->
            HintCard(hint = hint, onDismiss = viewModel::dismissHint)
        }

        if (state.isComplete) {
            RestoredActions(onBackToMap)
        } else {
            SolvingControls(state, viewModel)
            FieldNoteCard(
                artwork = state.artwork,
                source = expedition.art.size,
                grid = expedition.grid,
                plot = plot,
                note = expedition.note,
            )
        }
    }
}

/**
 * The board, its clues, its zoom and its screen-reader tree.
 *
 * Zoom exists because §7 requires precision input: a 10x10 board on a phone
 * puts cells well under the 48dp comfortable-target size, and "just make the
 * board bigger" is not available when the board has to be square and share
 * the screen with clues.
 *
 * The transform is applied with `graphicsLayer` *before* the pointer input in
 * the modifier chain, which means Compose hands the gesture detector
 * coordinates that are already in unscaled board space. So every bit of cell
 * math below -- and the semantics overlay, which sits inside the same layer
 * -- keeps working untouched at any zoom level. No inverse matrix by hand.
 */
@Composable
private fun BoardViewport(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    maxRowClues: Int,
    maxColumnClues: Int,
    measurer: androidx.compose.ui.text.TextMeasurer,
    clueStyle: androidx.compose.ui.text.TextStyle,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val session = state.session ?: return
    val colors = RelicTheme.colors

    var scale by remember(session.puzzleId) { mutableFloatStateOf(1f) }
    var offset by remember(session.puzzleId) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(Size.Zero) }

    val interactive = state.phase == PuzzlePhase.SOLVING
    val boardLayout = remember(viewport, session.size, maxRowClues, maxColumnClues) {
        if (viewport == Size.Zero) null
        else layoutBoard(viewport, session.size, maxRowClues, maxColumnClues)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it.toSize() }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
            .pointerInput(session.puzzleId, interactive, state.paintMode) {
                if (!interactive) return@pointerInput
                val layoutFor = {
                    layoutBoard(size.toSize(), session.size, maxRowClues, maxColumnClues)
                }
                detectBoardGestures(
                    onPaintStart = { point -> layoutFor().cellAt(point)?.let(viewModel::startStroke) },
                    onPaintContinue = { point -> layoutFor().cellAt(point)?.let(viewModel::extendStroke) },
                    onPaintFinish = viewModel::endStroke,
                    onTap = { point ->
                        layoutFor().cellAt(point)?.let { cell ->
                            viewModel.startStroke(cell)
                            viewModel.endStroke()
                        }
                    },
                    onTransform = { pan, zoom ->
                        scale = (scale * zoom).coerceIn(1f, MAX_BOARD_ZOOM)
                        // Pan arrives in unscaled content units, so it is
                        // scaled back up to the layer's translation units.
                        val panned = offset + pan * scale
                        val limitX = (scale - 1f) * viewport.width / 2f
                        val limitY = (scale - 1f) * viewport.height / 2f
                        offset = Offset(
                            x = panned.x.coerceIn(-limitX, limitX),
                            y = panned.y.coerceIn(-limitY, limitY),
                        )
                    },
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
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
                solidFill = state.solidFillMode,
                hintCells = state.hintCells,
                focus = state.focusedCell,
            )
            drawClues(session, layout, measurer, clueStyle, colors, state.focusedCell)
        }

        if (boardLayout != null && interactive) {
            BoardSemanticsOverlay(
                session = session,
                layout = boardLayout,
                onCellActivated = { cell ->
                    viewModel.startStroke(cell)
                    viewModel.endStroke()
                },
            )
        }
    }
}

/** Enough magnification to make a 10x10 board comfortable, not a microscope. */
private const val MAX_BOARD_ZOOM = 3.5f

/**
 * Back, a centered "Title / Plot N of total" and the hint count + settings --
 * matching the concept's puzzle header exactly, rather than the badge-and-
 * thumbnail layout an earlier pass invented.
 */
@Composable
private fun PuzzleHeader(
    state: PuzzleUiState,
    onBackToMap: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val colors = RelicTheme.colors

    val plotNumber = expedition.grid.indexOf(plot) + 1
    val plotText = stringResource(R.string.puzzle_plot, plotNumber, expedition.plotCount)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Back leaves the plot for the map it came from, which is exactly
        // what `onBackToMap` already did for the button on the finished
        // state -- same action, now reachable before you solve it too.
        BackButton(onBackToMap)
        if (onHome != null) HomeButton(onHome)

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = expedition.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
            Text(
                text = plotText,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }

        CircleIconButton(onSettings, stringResource(R.string.cd_settings)) {
            GearGlyph(colors.textPrimary)
        }
    }
}

@Composable
private fun SolvingControls(state: PuzzleUiState, viewModel: PuzzleViewModel) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaintModeToggle(state.paintMode, viewModel::setPaintMode)

        Box(
            Modifier
                .size(width = 1.dp, height = 32.dp)
                .background(colors.gridLineMajor),
        )

        PillButton(
            onClick = viewModel::undo,
            enabled = state.canUndo,
            modifier = Modifier.weight(1f),
        ) {
            UndoGlyph(if (state.canUndo) colors.textPrimary else colors.textSecondary)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.puzzle_undo), color = colors.textPrimary)
        }

        PillButton(
            onClick = viewModel::useHint,
            enabled = state.hintsRemaining > 0,
            modifier = Modifier.weight(1f),
        ) {
            LightbulbGlyph(if (state.hintsRemaining > 0) colors.gold else colors.textSecondary)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.puzzle_hint), color = colors.textPrimary)
            Spacer(Modifier.size(6.dp))
            HintCountBadge(state.hintsRemaining)
        }
    }
}

/**
 * The board toolbar's button shape: a bordered pill on the surface.
 *
 * One definition for Undo and Hint rather than two `OutlinedButton`s with
 * matching-by-accident padding. Material's own outlined button brings a
 * colour scheme and corner radius that would both have to be overridden
 * here anyway.
 */
@Composable
private fun PillButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            // Section 7: 48dp minimum for anything tappable.
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.gridLineMajor, shape)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Hints left, on the Hint button itself.
 *
 * This used to be a separate chip up in the header, which meant the control
 * and the number it governs sat at opposite ends of the screen. The design
 * puts them together and it is plainly right.
 *
 * The label takes Material's `onPrimary` rather than a hardcoded white:
 * white clears 5:1 on the light teal but only 2.9:1 on the brighter dark-
 * theme teal, and `onPrimary` is already the per-theme answer to exactly
 * that question.
 */
@Composable
private fun HintCountBadge(count: Int) {
    val colors = RelicTheme.colors
    Box(
        modifier = Modifier
            .size(22.dp)
            .background(if (count > 0) colors.action else colors.textSecondary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/**
 * Fill/Cross as one segmented control rather than two separate chips.
 *
 * The two marks are mutually exclusive paint modes, not independent filters,
 * so a single toggle with a moving highlight communicates "pick one" at a
 * glance in a way two chips sitting side by side do not.
 *
 * A pill with an inset chip, per the design: the selected half is a warm
 * cream key that reads as pressed in both themes, rather than the teal fill
 * it used to take -- teal is the app's "go" colour and a paint mode is a
 * state, not an action.
 */
@Composable
private fun PaintModeToggle(mode: PaintMode, onModeChange: (PaintMode) -> Unit) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.gridLineMajor, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PaintMode.entries.forEach { entry ->
            val selected = mode == entry
            val tint = if (selected) colors.paintOnSelected else colors.textSecondary
            Box(
                modifier = Modifier
                    .size(width = 52.dp, height = 40.dp)
                    .clip(shape)
                    .background(if (selected) colors.paintSelected else Color.Transparent)
                    .clickable { onModeChange(entry) },
                contentAlignment = Alignment.Center,
            ) {
                when (entry) {
                    PaintMode.FILL -> FilledSquareGlyph(tint)
                    PaintMode.CROSS -> CrossGlyph(tint)
                }
            }
        }
    }
}

@Composable
private fun FilledSquareGlyph(tint: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .background(tint, RoundedCornerShape(3.dp)),
    )
}

/**
 * A collapsible discovery note, tappable to expand.
 *
 * The thumbnail reuses the plot's own artwork crop, matching the concept's
 * field-note card without a second illustration to source or ship.
 */
@Composable
private fun FieldNoteCard(
    artwork: ImageBitmap?,
    source: SourceSize,
    grid: MapGrid,
    plot: PlotCoord,
    note: String,
) {
    val colors = RelicTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .clickable { expanded = !expanded }
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PlotThumbnail(
            artwork = artwork,
            source = source,
            grid = grid,
            plot = plot,
            placeholder = colors.plotCover,
            modifier = Modifier.size(40.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.puzzle_field_note),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
            )
        }
    }
}

@Composable
private fun RestoredActions(onBackToMap: () -> Unit) {
    val colors = RelicTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.puzzle_restored),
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
            Text(stringResource(R.string.puzzle_back_to_map))
        }
    }
}
