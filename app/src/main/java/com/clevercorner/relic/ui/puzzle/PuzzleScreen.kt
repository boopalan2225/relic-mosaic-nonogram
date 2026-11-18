package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.art.plotArtwork
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The dig table: a jewel-green field, a stepped clue-and-grid assembly on
 * it, and the few controls a calm puzzle needs.
 *
 * No timer, no lives, no fail state. Section 1, and it is load-bearing for
 * the whole product rather than a nicety.
 *
 * The teal field is the puzzle screen's own identity, not a parchment page
 * wearing a tint -- it is deliberately the one screen in Relic that reads
 * as a table rather than a page, because a dig table is what the board
 * actually is. Dark theme only takes the lights down on the same table.
 */
@Composable
fun PuzzleScreen(
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val boardBackground = ImageBitmap.imageResource(R.drawable.puzzle_board_frame)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.jewelField, colors.jewelFieldDeep))),
    ) {
        FieldFlourishes(Modifier.fillMaxSize())

        when (state.phase) {
            PuzzlePhase.LOADING -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            PuzzlePhase.FAILED_TO_LOAD -> Text(
                text = state.error ?: "Could not load this puzzle",
                color = colors.jewelOnPanelMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
            )

            else -> PuzzleContent(state, viewModel, onBackToMap, onSettings)
        }
    }
}

/**
 * Two faint gold arcs on the field, echoing the mosaic arches elsewhere in
 * the app's art. Purely atmospheric: drawn once, under everything, at low
 * alpha, and never interactive or informative.
 */
@Composable
private fun FieldFlourishes(modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    Canvas(modifier) {
        val stroke = size.minDimension * 0.012f
        drawArc(
            color = colors.gold.copy(alpha = 0.08f),
            startAngle = 150f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(-size.width * 0.35f, -size.height * 0.08f),
            size = Size(size.width * 0.9f, size.width * 0.9f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = colors.gold.copy(alpha = 0.06f),
            startAngle = 300f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(size.width * 0.45f, size.height * 0.78f),
            size = Size(size.width * 0.95f, size.width * 0.95f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
    }
}

@Composable
private fun PuzzleContent(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
    onSettings: () -> Unit,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    // The board will not draw without a session either, but the panel and
    // the toolbar around it have no business appearing before the puzzle.
    val session = state.session ?: return
    val colors = RelicTheme.colors

    // 20 distinct clue strings per puzzle, so the cache never thrashes.
    val measurer = rememberTextMeasurer(cacheSize = 64)
    // Clue ink is board ink, not page ink, and the board is now a painted
    // parchment plaque -- the *same* light parchment in both themes, because
    // it is one bitmap. So the numbers take the board's own dark tokens
    // rather than `jewelOnPanel`, which is cream in dark theme and would be
    // cream-on-cream here.
    val clueStyle = MaterialTheme.typography.labelMedium.copy(color = colors.jewelBoardRule)
    // A finished line's numbers are spent. Faded rather than hidden, and
    // only part way: the player still has to read them to count the line
    // next door, so this is a "done" state, not a disabled one.
    val clueDoneStyle = clueStyle.copy(color = colors.jewelCross.copy(alpha = 0.7f))

    val plotNumber = expedition.grid.indexOf(plot) + 1

    // Gutters are sized from the actual clue counts, so a puzzle whose
    // longest row clue is one number does not reserve space for five. The
    // panel needs them as much as the board does: it is cut to fit.
    val maxRowClues = remember(session.puzzleId) {
        session.clues.rows.maxOf { it.runs.size.coerceAtLeast(1) }
    }
    val maxColumnClues = remember(session.puzzleId) {
        session.clues.columns.maxOf { it.runs.size.coerceAtLeast(1) }
    }

    Column(Modifier.fillMaxSize()) {
        // Not drawn: this is the board's tick, thump and click. Hoisted to
        // the content root so it survives the board being rebuilt.
        BoardFeedback(state)

        PuzzleHeaderBand(
            title = expedition.title,
            plotLabel = stringResource(R.string.puzzle_plot, plotNumber, expedition.plotCount),
            progress = state.progress,
            found = session.foundCount,
            target = session.targetCount,
            // Back leaves the plot for the map it came from -- the same
            // action the finished state's button has always offered, now
            // reachable before you solve it too.
            onBack = onBackToMap,
            onSettings = onSettings,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BoardSlot(
                aspect = boardAspectRatio(session.size, maxRowClues, maxColumnClues),
                modifier = Modifier.weight(1f),
            ) {
                BoardViewport(
                    state = state,
                    viewModel = viewModel,
                    maxRowClues = maxRowClues,
                    maxColumnClues = maxColumnClues,
                    measurer = measurer,
                    clueStyle = clueStyle,
                    clueDoneStyle = clueDoneStyle,
                )
            }

            state.hint?.let { hint ->
                HintCard(hint = hint, onDismiss = viewModel::dismissHint)
            }

            if (state.isComplete) {
                RestoredActions(
                    tiles = session.targetCount,
                    coinsAwarded = state.coinsAwarded,
                    dailyBonusAwarded = state.dailyBonusAwarded,
                    dailyStreakAfterClaim = state.dailyStreakAfterClaim,
                    onBackToMap = onBackToMap,
                )
            } else {
                SolvingControls(state, viewModel)
            }
        }
    }
}

/**
 * Sizes the board's canvas and nothing more.
 *
 * There is no surface, frame or padding drawn here any more. The stepped
 * clue panels and the cream sheet are objects on the dig table in their
 * own right now -- see `drawCluePanels`/`drawSheet` in
 * [PuzzleBoardDrawing.kt] -- and they are painted directly on the teal
 * field by the board's own canvas, at exactly the rect [layoutBoard]
 * computes. A second frame wrapped around the outside would double the
 * gold rule the mock shows once, around the grid itself.
 */
@Composable
private fun BoardSlot(
    aspect: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        // Width-first, then capped by the height on offer: a wide board on
        // a short screen must shrink rather than overflow the column.
        val width = minOf(maxWidth, maxHeight * aspect)
        val height = minOf(maxHeight, width / aspect)

        Box(Modifier.width(width).height(height)) {
            content()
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
    measurer: TextMeasurer,
    clueStyle: TextStyle,
    clueDoneStyle: TextStyle,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val session = state.session ?: return
    val boardPalette = rememberBoardPalette()
    // Loaded here, not inside the Canvas: `imageResource` is a composable
    // (it caches against the composition), and a draw lambda is not a
    // composable scope. Hoisting it also means the bitmap is decoded once
    // per board rather than once per frame.
    val boardBackground = ImageBitmap.imageResource(R.drawable.puzzle_board_frame)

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
                boardBackground = boardBackground,
                artPlacement = placement,
                layout = layout,
                palette = boardPalette,
                isComplete = state.isComplete,
                solidFill = state.solidFillMode,
                hintCells = state.hintCells,
                focus = state.focusedCell,
            )
            drawClues(session, layout, measurer, clueStyle, clueDoneStyle)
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
