package com.clevercorner.relic.ui.daily

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.model.SealBreak
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.SettingsButton
import com.clevercorner.relic.ui.puzzle.BoardSlot
import com.clevercorner.relic.ui.puzzle.HintIcon
import com.clevercorner.relic.ui.puzzle.IconLabelButton
import com.clevercorner.relic.ui.puzzle.PaintModeToggle
import com.clevercorner.relic.ui.puzzle.toolbarSurface
import com.clevercorner.relic.ui.puzzle.detectBoardGestures
import com.clevercorner.relic.ui.puzzle.drawClues
import com.clevercorner.relic.ui.puzzle.layoutBoard
import com.clevercorner.relic.ui.puzzle.measureClueGutters
import com.clevercorner.relic.ui.puzzle.puzzleBoardPlaque
import com.clevercorner.relic.ui.puzzle.rememberBoardPalette
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Today's dig, start to finish.
 *
 * Deliberately one screen with no doors in it. There is no approach picker
 * in front of it (`docs/DAILY-DIG-V1.md` 12.2 -- the seal is earned by
 * behaviour, not declared), no reward dialog after it, and nothing to
 * navigate between. Open it, solve it, watch the thing come out of the
 * ground, leave.
 */
@Composable
fun DailyDigScreen(
    viewModel: DailyDigViewModel,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Column(modifier.fillMaxSize().background(colors.background)) {
        DailyHeader(
            site = state.site,
            seal = state.seal.brokenBy,
            showSeal = state.phase == DigPhase.DIGGING,
            onBack = onBack,
            onSettings = onSettings,
        )

        when (state.phase) {
            DigPhase.LOADING -> Box(Modifier.weight(1f))

            DigPhase.UNAVAILABLE -> Box(
                Modifier.weight(1f).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.daily_dig_unavailable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 40.dp),
                )
            }

            DigPhase.DIGGING, DigPhase.REVEALING ->
                DailyDigContent(state, viewModel, onBack, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DailyDigContent(
    state: DailyDigUiState,
    viewModel: DailyDigViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = state.session ?: return
    val palette = rememberBoardPalette()
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val clueStyle = MaterialTheme.typography.labelMedium.copy(color = palette.clueInk)
    val clueDoneStyle = clueStyle.copy(color = palette.clueSpent)
    val plaque = puzzleBoardPlaque()

    val gutters = remember(session.puzzleId, clueStyle) {
        measureClueGutters(session, measurer, clueStyle)
    }

    val revealing = state.phase == DigPhase.REVEALING
    val pastSettle = revealing && state.reveal != RevealBeat.SETTLE

    // One animated number drives the whole visual change: cells merging,
    // crosses and grid fading. The beats decide *when* it moves; this
    // decides how it looks while it does.
    val merge by animateFloatAsState(
        targetValue = if (pastSettle) 1f else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "merge",
    )
    val blunderFade by animateFloatAsState(
        targetValue = if (state.blunderCells.isEmpty()) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "blunderFade",
    )

    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            BoardSlot(boardSize = session.size, gutters = gutters) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(session.puzzleId, state.canPlay, state.paintMode) {
                            if (!state.canPlay) return@pointerInput
                            val layoutFor = { layoutBoard(size.toSize(), session.size, gutters) }
                            detectBoardGestures(
                                onPaintStart = { p ->
                                    layoutFor().cellAt(p)?.let(viewModel::startStroke)
                                },
                                onPaintContinue = { p ->
                                    layoutFor().cellAt(p)?.let(viewModel::extendStroke)
                                },
                                onPaintFinish = viewModel::endStroke,
                                onTap = { p -> layoutFor().cellAt(p)?.let(viewModel::tap) },
                                // The daily board does not zoom. One 10x10
                                // at full width is already comfortable, and
                                // a pinch handler that never earns its keep
                                // is a gesture competing with painting for
                                // nothing.
                                onTransform = { _, _ -> },
                            )
                        },
                ) {
                    val layout = layoutBoard(size, session.size, gutters)
                    drawDailyBoard(
                        session = session,
                        boardBackground = plaque,
                        layout = layout,
                        palette = palette,
                        focusedCell = state.focusedCell.takeIf { !revealing },
                        hintCells = state.hintCells,
                        blunderCells = state.blunderCells,
                        blunderFade = blunderFade,
                        merge = merge,
                    )
                    if (merge < 1f) {
                        drawClues(session, layout, measurer, clueStyle, clueDoneStyle)
                    }
                }
            }
        }

        // One fixed-height panel for both states. The controls and the
        // catalogue entry used to be different heights in a column under a
        // `weight(1f)` board, so the board slid down when the controls left
        // and back up when the caption arrived -- two jolts in the one
        // sequence that is supposed to be still. Fixed, the board never
        // moves and the caption simply fades in where the controls were.
        Box(
            Modifier.fillMaxWidth().height(BottomPanelHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (revealing) {
                RevealCaption(state, onBack)
            } else {
                DiggingControls(state, viewModel)
            }
        }
    }
}

/**
 * The catalogue entry, arriving after the shape has been allowed to land.
 *
 * Gated on [RevealBeat.NAME] rather than on "solved", because the hold
 * before it is the point: naming the thing the instant the last cell drops
 * tells the player what they are looking at before they have looked at it.
 */
@Composable
private fun RevealCaption(state: DailyDigUiState, onBack: () -> Unit) {
    val colors = RelicTheme.colors
    val artifact = state.artifact ?: return

    AnimatedVisibility(
        visible = state.reveal == RevealBeat.NAME,
        enter = fadeIn(animationSpec = tween(durationMillis = 480)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = artifact.name,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = artifact.note,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (state.seal.isIntact) {
                Text(
                    text = stringResource(R.string.daily_seal_intact),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.gold,
                )
            }
            Spacer(Modifier.height(4.dp))
            PrimaryActionPill(
                label = stringResource(R.string.daily_dig_done),
                onClick = onBack,
                fill = PillFill.ACTION,
            )
        }
    }
}

/**
 * The paint toggle and the hint, on the app's own toolbar furniture.
 *
 * The hint is an [IconLabelButton] rather than a [PrimaryActionPill]: the
 * pill is a full-width hero CTA and calls `fillMaxWidth()` on whatever
 * modifier it is handed, so putting one in this Row starved the paint
 * toggle to zero width and it vanished off the screen entirely. It is also
 * simply the wrong voice -- asking for help is not the headline action of
 * this screen, and the board is.
 *
 * No hint badge, because daily hints are unlimited. The price is the seal,
 * and the seal is reported in the header.
 */
@Composable
private fun DiggingControls(state: DailyDigUiState, viewModel: DailyDigViewModel) {
    val colors = RelicTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = when (state.seal.brokenBy) {
                null -> stringResource(R.string.daily_seal_hint_warning)
                SealBreak.HINT -> stringResource(R.string.daily_seal_broken_hint)
                SealBreak.MISTAKE -> stringResource(R.string.daily_seal_broken_mistake)
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaintModeToggle(
                mode = state.paintMode,
                onModeChange = viewModel::setPaintMode,
                modifier = Modifier.weight(1f),
            )
            IconLabelButton(
                onClick = viewModel::useHint,
                enabled = state.canPlay,
                label = stringResource(R.string.puzzle_hint),
                modifier = Modifier.toolbarSurface(RoundedCornerShape(ControlCorner)),
            ) {
                LampGlyph(tint = colors.gold, size = HintIcon)
            }
        }
    }
}

/** Tall enough for the catalogue entry, the largest thing that lives below the board. */
private val BottomPanelHeight = 232.dp

/** Matches the toolbar's own corner on the puzzle screen. */
private val ControlCorner = 10.dp

/**
 * Site, seal, and the two chrome buttons.
 *
 * The seal lives in the header rather than beside the hint button on
 * purpose: it is *status*, not a control, and it has to be visible at the
 * moment a mark goes down as well as the moment a hint is considered.
 */
@Composable
private fun DailyHeader(
    site: String,
    seal: SealBreak?,
    showSeal: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onBack)
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.daily_dig_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            if (site.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.daily_dig_site, site),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
            }
        }
        if (showSeal) {
            SealMark(seal)
            Spacer(Modifier.size(4.dp))
        }
        SettingsButton(onSettings)
    }
}

/**
 * The wax seal: whole, or visibly not.
 *
 * A filled gold disc while the dig is clean, a cracked grey one after.
 * Deliberately small and quiet -- it is a stake the player can choose to
 * care about, not a scoreboard shouting at them.
 */
@Composable
private fun SealMark(seal: SealBreak?) {
    val colors = RelicTheme.colors
    val intact = seal == null
    val description = when (seal) {
        null -> stringResource(R.string.daily_seal_intact)
        SealBreak.HINT -> stringResource(R.string.daily_seal_broken_hint)
        SealBreak.MISTAKE -> stringResource(R.string.daily_seal_broken_mistake)
    }

    Canvas(
        Modifier
            .size(18.dp)
            .semantics { contentDescription = description },
    ) {
        val radius = size.minDimension / 2f
        drawCircle(
            color = if (intact) colors.gold else colors.heroOnSurfaceMuted,
            radius = radius,
        )
        if (!intact) {
            // A crack, not a cross: the seal is broken, not wrong.
            drawLine(
                color = colors.background,
                start = Offset(size.width * 0.38f, 0f),
                end = Offset(size.width * 0.62f, size.height),
                strokeWidth = radius * 0.34f,
            )
        }
    }
}
