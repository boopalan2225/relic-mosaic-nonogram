package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.saveable.listSaver
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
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
 * The plot: a painted header, a framed board, the few controls a calm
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
    onHowToPlay: () -> Unit,
    reservesNavigationBarSpace: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    // Where the patch sits on the board, so the finish can lift it from there.
    var artBounds by remember { mutableStateOf<Rect?>(null) }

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

            else -> PuzzleContent(
                state, viewModel, onBackToMap, onSettings, onHowToPlay, reservesNavigationBarSpace, { artBounds = it },
            )
        }

        if (state.isComplete) {
            PuzzleCelebration(state, artBounds, onBackToMap, onBonusAdEarned = viewModel::onBonusAdEarned)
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
    onHowToPlay: () -> Unit,
    reservesNavigationBarSpace: Boolean,
    onArtBounds: (Rect) -> Unit,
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
            onSettings = onSettings,
        )

        // The board's own region: takes whatever the header, hint, controls
        // and footer leave, and scrolls only if that is less than the board
        // can be played in.
        //
        // An earlier version put the hint and the controls *inside* this
        // scroll area. In a bounded column that made the board claim the
        // whole viewport, which pushed the controls below the fold and
        // under the footer scenery -- clipped, and reachable only by
        // dragging on the board, which paints instead of scrolling. They
        // are pinned below now, exactly as before; only the board scrolls.
        BoxWithConstraints(Modifier.weight(1f)) {
            // Read *here*, outside the scroll modifier below: inside
            // `verticalScroll` the max height is infinite.
            val boardHeight = (maxHeight - BoardGutter * 2).coerceAtLeast(MinBoardHeight)
            Box(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) })
                    .padding(vertical = BoardGutter)
            ) {
            // The viewport, or the least the board will accept, whichever is
            // larger. Normally the viewport: the board fits and nothing
            // scrolls. In landscape the viewport is shorter than
            // [MinBoardHeight] and the page scrolls instead of squeezing the
            // cells to one pixel, which is what `cellSizeFor`'s guard used
            // to be quietly doing.
            // The board gets a thinner side margin than the controls below
            // it. It is the one thing on this screen that is *width-bound*,
            // so every dp of margin here is a slice of every cell the
            // finger has to hit.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(boardHeight)
                    .padding(horizontal = BoardInset)
            ) {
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
                        onArtBounds = onArtBounds,
                    )
                }
            }
            }
        }

        // The hardware end of the page: the hint, when there is one, and the
        // controls. Pinned, so they are always on screen and never under the
        // footer. Grouped in their own column so the gutter between them
        // exists only when the hint does.
        //
        // The hint takes real height ([animateContentSize] eases the board
        // into its new size) rather than floating over the foot of the
        // board, which used to cover the bottom two rows of the puzzle it
        // was explaining.
        Column(
            modifier = Modifier
                .padding(horizontal = PageInset)
                .padding(bottom = BoardGutter)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(ColumnGutter),
        ) {
            state.hint?.let { hint ->
                HintCard(hint = hint, onDismiss = viewModel::dismissHint)
            }

            // The finish is an overlay (see PuzzleCelebration); under it there is nothing to play.
            if (!state.isComplete) SolvingControls(state, viewModel, onHowToPlay)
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
internal fun BoardSlot(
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
    onArtBounds: (Rect) -> Unit,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val session = state.session ?: return
    val plaque = puzzleBoardPlaque()

    // `rememberSaveable`, so a rotation does not throw away the zoom the
    // player set up to tap a 12x12 grid accurately. Still keyed on the
    // puzzle id: a *different* puzzle should start at 1x.
    //
    // Offset needs an explicit Saver because `Offset` is a value class over
    // a packed Long and is not one of the types the default bundle Saver
    // knows. Stored as two floats rather than the raw packed bits, which
    // are an implementation detail nobody should persist.
    var scale by rememberSaveable(session.puzzleId) { mutableFloatStateOf(1f) }
    var offset by rememberSaveable(session.puzzleId, stateSaver = OffsetSaver) {
        mutableStateOf(Offset.Zero)
    }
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
    //
    // Left wrapped and unwrapped inside the `Canvas` lambda: the board is
    // the most expensive thing this app draws, and reading the fade here
    // would redraw *and* recompose it on all 450ms of every mistake.
    var flashing by remember(session.puzzleId) { mutableStateOf(emptySet<CellCoord>()) }
    if (state.blunderCells.isNotEmpty()) flashing = state.blunderCells
    val blunderFade = animateFloatAsState(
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
        Canvas(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates ->
                    // In root coordinates, zoom included, so the finish lifts the patch from where it is.
                    val board = layoutBoard(coordinates.size.toSize(), session.size, gutters).boardRect
                    onArtBounds(Rect(coordinates.localToRoot(board.topLeft), coordinates.localToRoot(board.bottomRight)))
                },
        ) {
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
                blunderFade = blunderFade.value,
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
 * Was [PageInset] (14dp), then 4dp, then none, now 2dp. The board is the one
 * thing on this screen that is *width-bound*, so every dp of margin here
 * comes straight out of every cell the finger has to hit -- which is why it
 * is only 2dp. At none, the plaque's gold rule sat flush against the glass on
 * width-bound phones while height-bound ones floated it free, so the gap to
 * the screen edge differed from device to device. 2dp is a floor that every
 * device now shares: it costs under half a percent of the board and keeps the
 * rule off the bezel and off curved glass. If a device still clips it, this
 * is the one constant to raise.
 */
private val BoardInset = 2.dp

/** Space between the hint card and the toolbar, when there is a hint. */
private val ColumnGutter = 14.dp

/**
 * The least vertical room the board will accept before the page starts
 * scrolling instead of squeezing it.
 *
 * 280dp is about where a 10x10 grid stops being tappable: below that the
 * cells fall under the ~48dp minimum touch target that WCAG 2.2 SC 2.5.8
 * asks for, and a nonogram you cannot reliably tap is not a nonogram.
 */
private val MinBoardHeight = 280.dp

/**
 * Persists an [Offset] as the two floats it actually is.
 *
 * `Offset` packs x and y into a single `Long`, which a bundle cannot store
 * and which would be a poor thing to persist even if it could -- it is an
 * internal representation, not a format.
 */
private val OffsetSaver = listSaver<Offset, Float>(
    save = { listOf(it.x, it.y) },
    restore = { Offset(it[0], it[1]) },
)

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
