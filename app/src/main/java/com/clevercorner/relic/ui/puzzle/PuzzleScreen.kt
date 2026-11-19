package com.clevercorner.relic.ui.puzzle

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.ui.art.plotArtwork
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The plot: a painted nameplate, a framed board, the few controls a calm
 * puzzle needs, and ruins along the foot of the page.
 *
 * No timer and no fail state -- section 1 is firm about that, and it is
 * load-bearing for the whole product rather than a nicety. Lives (item 2
 * of the redesign brief) are the one piece of tension this screen does
 * carry: three wrong marks freezes the board behind [OutOfLivesDialog],
 * which offers a reset or an ad rather than ending anything.
 *
 * ### This screen is not a special case any more
 *
 * It used to be: a jewel-green "dig table" with its own palette, identical
 * in both themes on the argument that a table does not change colour when
 * the lights go on. The cost was a light theme assembled out of dark-theme
 * values and chrome that matched nothing else in Relic. It now stands on
 * [puzzleGround] -- the same crown/surface/ground ramp Home paints -- and
 * everything around the board is cut from the same hero material as the
 * cards everywhere else.
 *
 * What stayed special is the thing that earns it: the board, which really
 * is an object rather than a page. See [BoardPalette].
 */
@Composable
fun PuzzleScreen(
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
    onSettings: () -> Unit,
    reservesNavigationBarSpace: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(puzzleGround()),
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

            else -> PuzzleContent(state, viewModel, onBackToMap, onSettings, reservesNavigationBarSpace)
        }

        if (state.isOutOfLives) {
            OutOfLivesDialog(
                onRestart = viewModel::restartPlot,
                onLivesRefilled = viewModel::refillLives,
            )
        }
    }
}

@Composable
private fun PuzzleContent(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    onBackToMap: () -> Unit,
    onSettings: () -> Unit,
    reservesNavigationBarSpace: Boolean,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    // The board will not draw without a session either, but the plaque and
    // the toolbar around it have no business appearing before the puzzle.
    val session = state.session ?: return

    // 20 distinct clue strings per puzzle, so the cache never thrashes.
    val measurer = rememberTextMeasurer(cacheSize = 64)
    // Clue ink is board ink, and it comes from the board's own palette --
    // *not* from the page's text tokens and no longer from the grid rule
    // either. The numbers sit on the plaque, there are now two plaque
    // masters, and a single dark brown was legible on exactly one of them.
    val palette = rememberBoardPalette()
    val clueStyle = MaterialTheme.typography.labelMedium.copy(color = palette.clueInk)
    // A finished line's numbers are spent. Faded rather than hidden, and
    // only part way: the player still has to read them to count the line
    // next door, so this is a "done" state, not a disabled one.
    val clueDoneStyle = clueStyle.copy(color = palette.clueSpent)

    val plotNumber = expedition.grid.indexOf(plot) + 1

    // Gutters are sized from the clue numbers as they will actually be
    // drawn -- see [measureClueGutters]. The plaque needs them as much as
    // the board does: it is cut to fit.
    val gutters = remember(session.puzzleId, clueStyle) {
        measureClueGutters(session, measurer, clueStyle)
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
            livesRemaining = state.livesRemaining,
            // Back leaves the plot for the map it came from -- the same
            // action the finished state's button has always offered, now
            // reachable before you solve it too.
            onBack = onBackToMap,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = BoardGutter),
            verticalArrangement = Arrangement.spacedBy(BoardGutter),
        ) {
            // The board gets a thinner side margin than the controls below
            // it. The board is the one thing on this screen that is
            // *width-bound*, so every dp of margin here is a slice of every
            // cell the finger has to hit; the toolbar is not, and sitting
            // 4dp from the screen edge would just look cramped.
            Box(Modifier.weight(1f).padding(horizontal = BoardInset)) {
                BoardSlot(
                    boardSize = session.size,
                    gutters = gutters,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    BoardViewport(
                        state = state,
                        viewModel = viewModel,
                        palette = palette,
                        gutters = gutters,
                        measurer = measurer,
                        clueStyle = clueStyle,
                        clueDoneStyle = clueDoneStyle,
                    )
                }
            }

            // The hardware end of the page: the hint, when there is one,
            // and the controls. Grouped in their own column so the gutter
            // between them exists only when the hint does -- a `spacedBy`
            // in the outer column would hold a gap open for a card that
            // is not there.
            //
            // The hint used to float over the foot of the board, which
            // kept the board a constant size at the price of *covering
            // the bottom two rows of the puzzle it was explaining*. It
            // takes real height again, and [animateContentSize] is what
            // makes that affordable: the board eases into its new size
            // instead of snapping, so the cost is a moment of motion
            // rather than the thing you are reading about disappearing.
            Column(
                modifier = Modifier
                    .padding(horizontal = PageInset)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(ColumnGutter),
            ) {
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
                    SolvingControls(state, viewModel, onSettings)
                }
            }
        }

        // Last row, so whatever the nav host puts below -- the ad banner,
        // or nothing -- lands under the skyline rather than in front of it.
        //
        // [reservesNavigationBarSpace] only ever lifts the *footer*, not the
        // controls above it: the toolbar is already clear of the gesture
        // bar by however tall the footer is, and when an ad banner is
        // present it carries its own clearance -- padding here too would
        // just be a blank gap sitting above the banner. See `RelicNavHost`.
        PuzzleFooter(
            modifier = if (reservesNavigationBarSpace) {
                Modifier.navigationBarsPadding()
            } else {
                Modifier
            },
        )
    }
}

/**
 * Sizes the board's plaque and nothing more.
 *
 * There is no surface or frame drawn here: the plaque *is* a bitmap, and
 * [layoutBoard] places the grid and its clue gutters inside that bitmap's
 * painted parchment. A second frame wrapped around the outside would
 * double the gold rule the art already draws once.
 *
 * Centred rather than top-aligned. The column around it now spends real
 * height on a header band and a footer, so on most screens the plaque has
 * slack either side of it -- and a plaque pinned to the top of its slack
 * with a gap underneath looks like a layout bug rather than a margin.
 */
@Composable
private fun BoardSlot(
    boardSize: Int,
    gutters: ClueGutters,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        // Asked for in pixels and answered in pixels, because the clue
        // gutters inside are a measured pixel width rather than a share of
        // the board -- so the plaque's shape depends on its size, and a
        // single aspect ratio cannot describe it. See [plaqueSizeFor].
        val plaque = with(density) {
            plaqueSizeFor(
                available = Size(maxWidth.toPx(), maxHeight.toPx()),
                boardSize = boardSize,
                gutters = gutters,
            )
        }

        Box(
            Modifier
                .width(with(density) { plaque.width.toDp() })
                .height(with(density) { plaque.height.toDp() })
        ) {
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
    palette: BoardPalette,
    gutters: ClueGutters,
    measurer: TextMeasurer,
    clueStyle: TextStyle,
    clueDoneStyle: TextStyle,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val session = state.session ?: return
    val plaque = puzzleBoardPlaque()

    var scale by remember(session.puzzleId) { mutableFloatStateOf(1f) }
    var offset by remember(session.puzzleId) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(Size.Zero) }

    val interactive = state.canPlay
    val boardLayout = remember(viewport, session.size, gutters) {
        if (viewport == Size.Zero) null
        else layoutBoard(viewport, session.size, gutters)
    }

    // The red on a wrong mark is an event, not a state, so it fades out
    // on its own clock. The cells outlive the fade in a local: the view
    // model clears them when the flash is over, and a set that vanishes
    // mid-animation would cut the fade off at whatever alpha it had
    // reached.
    var flashing by remember(session.puzzleId) { mutableStateOf(emptySet<CellCoord>()) }
    if (state.blunderCells.isNotEmpty()) flashing = state.blunderCells
    val blunderFade by animateFloatAsState(
        targetValue = if (state.blunderCells.isEmpty()) 0f else 1f,
        animationSpec = tween(if (state.blunderCells.isEmpty()) BlunderFadeMs else 0),
        label = "blunderFade",
    )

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
                    layoutBoard(size.toSize(), session.size, gutters)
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
            val layout = layoutBoard(size, session.size, gutters)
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
                boardBackground = plaque,
                artPlacement = placement,
                layout = layout,
                palette = palette,
                isComplete = state.isComplete,
                solidFill = state.solidFillMode,
                hintCells = state.hintCells,
                blunderCells = flashing,
                blunderFade = blunderFade,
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

/**
 * Margin either side of the toolbar and the hint card.
 *
 * Modest, because the plaque is not the only thing providing one: the
 * bitmap carries about 4% of transparent margin of its own on each side,
 * so a generous inset here gets added to that and the board ends up
 * floating in the middle of the screen looking undersized. That is why the
 * board itself uses the thinner [BoardInset] instead.
 */
private val PageInset = 14.dp

/**
 * Margin either side of the board.
 *
 * Was [PageInset] (14dp), then 4dp, now none. The board is the one thing on
 * this screen that is *width-bound*, so every dp of margin here comes
 * straight out of every cell the finger has to hit: 14dp to 0 is worth
 * roughly 9% on a 10x10 at 360dp. The plaque's own gold rule is the
 * margin now -- the art is cropped to its alpha bounds, so the frame
 * itself is the outermost thing drawn. If a device with curved glass clips
 * that rule, this is the one constant to raise.
 */
private val BoardInset = 0.dp

/** Space between the hint card and the toolbar, when there is a hint. */
private val ColumnGutter = 14.dp

/**
 * Space above the plaque, below it, and between it and the controls.
 *
 * Was [ColumnGutter] (14dp) in all three places, 42dp in total. On most
 * phones the plaque is *height*-bound, not width-bound -- the header, the
 * skyline footer and the toolbar leave it less height than its width wants
 * -- so those 42dp were coming straight out of the card and the grid, and
 * showed up as gaps down either side of a card that could not reach the
 * screen edge. 6dp is enough to keep the card from touching its
 * neighbours; the rest is cells.
 */
private val BoardGutter = 6.dp

/** Enough magnification to make a 10x10 board comfortable, not a microscope. */
private const val MAX_BOARD_ZOOM = 3.5f

/** How long the red takes to leave a corrected mistake. */
private const val BlunderFadeMs = 450
