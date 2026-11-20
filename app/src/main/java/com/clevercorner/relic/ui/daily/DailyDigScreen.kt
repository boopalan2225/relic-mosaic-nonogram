package com.clevercorner.relic.ui.daily

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.OutOfHintsDialog
import com.clevercorner.relic.ui.common.SettingsButton
import com.clevercorner.relic.ui.common.rememberFullArtwork
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.puzzle.MarkTickFeedback
import com.clevercorner.relic.ui.puzzle.OutOfLivesDialog
import com.clevercorner.relic.ui.theme.RelicTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Daily Dig: today's excavation, start to finish.
 *
 * Top to bottom: the header, a hero card (the day's kind, hearts, title,
 * story, the painting being uncovered, progress), the board, one objective
 * line, and the toolbar. The rules are one tap away under Help (section 18).
 */
@Composable
fun DailyDigScreen(
    viewModel: DailyDigViewModel,
    artwork: ArtImageCache,
    reservesNavigationBarSpace: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onJournal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var confirmRestart by rememberSaveable { mutableStateOf(false) }
    // Where the picture sits on the board, so the celebration can lift it from there.
    var artBounds by remember { mutableStateOf<Rect?>(null) }
    val reveal = rememberReveal(state)
    val fullArt = state.challenge?.let { rememberFullArtwork(artwork, it.composition.art).value }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDay() }
    // A stroke interrupted by leaving the app never lands half-drawn.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.cancelStroke() }
    MarkTickFeedback(state.markTicks, state.soundEnabled, state.hapticsEnabled)

    Box(modifier.fillMaxSize().background(RelicTheme.colors.background)) {
        Column(
            Modifier
                .fillMaxSize()
                // A bleeding screen: it paints under the bars and clears them
                // itself. The bottom is the ad rail's job unless ads are off.
                .statusBarsPadding()
                .then(if (reservesNavigationBarSpace) Modifier.navigationBarsPadding() else Modifier),
        ) {
            DailyHeader(
                subtitle = state.dateSubtitle(),
                showHelp = state.challenge != null,
                onDevShuffle = if (BuildConfig.DEBUG && state.challenge != null) viewModel::devShuffle else null,
                onBack = onBack,
                onHelp = { showHelp = true },
                onSettings = onSettings,
            )
            when (state.phase) {
                DailyPhase.LOADING -> Box(Modifier.weight(1f))
                DailyPhase.UNAVAILABLE -> Unavailable(viewModel::retryLoad, Modifier.weight(1f))
                else -> DailyContent(state, viewModel, artwork, fullArt, reveal, { artBounds = it }, Modifier.weight(1f))
            }
        }

        // Over everything, header included: the finish is the whole screen's moment.
        val record = state.record
        val finished = state.challenge
        if (state.phase == DailyPhase.COMPLETED && record != null && finished != null && reveal >= 1f) {
            DailyCelebration(
                challenge = finished,
                record = record,
                art = fullArt,
                from = artBounds,
                animate = state.revealThisVisit,
                hapticsEnabled = state.hapticsEnabled,
                showRecorded = state.devPreview == null,
                onDone = onBack,
                onJournal = onJournal,
            )
        }
    }

    val challenge = state.challenge
    if (state.isOutOfLives) {
        OutOfLivesDialog(
            onRestart = viewModel::restart,
            onLivesRefilled = viewModel::refillLives,
            body = stringResource(R.string.daily_lives_out_body),
            restartLabel = stringResource(R.string.daily_restart),
        )
    }
    if (state.hintsExhausted) {
        OutOfHintsDialog(onGranted = viewModel::grantHint, onDismiss = viewModel::dismissHintsDialog)
    }
    if (showHelp && challenge != null) {
        DailyHelpDialog(
            kind = challenge.kind,
            onRestart = { showHelp = false; confirmRestart = true },
            onDismiss = { showHelp = false },
        )
    }
    if (confirmRestart) {
        RestartDialog(
            onConfirm = { confirmRestart = false; viewModel.restart() },
            onDismiss = { confirmRestart = false },
        )
    }
}

/** "Fri 20 Nov": the date this dig belongs to. Null before a dig is open. */
@Composable
private fun DailyDigUiState.dateSubtitle(): String? {
    if (challenge == null) return null
    return LocalDate.ofEpochDay(scheduledEpochDay)
        .format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
}

@Composable
private fun DailyHeader(
    subtitle: String?,
    showHelp: Boolean,
    onDevShuffle: (() -> Unit)?,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onClick = onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.daily_dig_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = colors.gold)
            }
        }
        if (onDevShuffle != null) {
            CircleIconButton(onClick = onDevShuffle, contentDescription = stringResource(R.string.daily_dev_shuffle)) {
                Text("\u21C4", style = MaterialTheme.typography.titleMedium, color = colors.gold)
            }
            Spacer(Modifier.width(8.dp))
        }
        if (showHelp) {
            CircleIconButton(onClick = onHelp, contentDescription = stringResource(R.string.daily_help)) {
                InfoGlyph(tint = colors.gold)
            }
            Spacer(Modifier.width(8.dp))
        }
        SettingsButton(onClick = onSettings)
    }
}

@Composable
private fun Unavailable(onRetry: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.daily_dig_unavailable),
            style = MaterialTheme.typography.bodyLarge,
            color = RelicTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.daily_retry)) }
    }
}

@Composable
private fun DailyContent(
    state: DailyDigUiState,
    viewModel: DailyDigViewModel,
    artwork: ArtImageCache,
    fullArt: ImageBitmap?,
    reveal: Float,
    onArtBounds: (Rect) -> Unit,
    modifier: Modifier,
) {
    val challenge = state.challenge ?: return
    val session = state.session ?: return

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.devPreview?.let { DevPreviewBanner(it, challenge.id, viewModel::openToday) }
        DailyHeroCard(state, challenge, session, artwork)
        Offers(state, viewModel)
        DailyBoard(
            state = state,
            session = session,
            artwork = fullArt,
            reveal = reveal,
            viewModel = viewModel,
            onArtBounds = onArtBounds,
            modifier = Modifier.weight(1f),
        )
        // The finish is an overlay (see DailyCelebration); under it there is nothing to play.
        if (state.phase != DailyPhase.COMPLETED) {
            DailyMessage(state, session, viewModel)
            DailyControls(state, session, viewModel)
        }
        Spacer(Modifier.padding(bottom = 4.dp))
    }
}

/**
 * The reveal: covers, crosses and grid fade off the composition. Plays only
 * for a completion that happened this visit, and only with motion on; a
 * revisited record, or reduced motion, shows the finished painting at once.
 */
@Composable
private fun rememberReveal(state: DailyDigUiState): Float {
    val motion = rememberMotionEnabled()
    val completed = state.phase == DailyPhase.COMPLETED
    val progress = remember(state.challenge?.id, state.scheduledEpochDay) {
        Animatable(if (completed && !state.revealThisVisit) 1f else 0f)
    }
    LaunchedEffect(completed, state.revealThisVisit) {
        when {
            !completed -> progress.snapTo(0f)
            state.revealThisVisit && motion -> progress.animateTo(1f, tween(RevealMs))
            else -> progress.snapTo(1f)
        }
    }
    return progress.value
}

/** Quiet offers: today's dig when viewing an earlier one, and other unfinished digs. */
@Composable
private fun Offers(state: DailyDigUiState, viewModel: DailyDigViewModel) {
    val earlier = state.otherDigs.take(MaxOtherDigs)
    if (state.isToday && earlier.isEmpty()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!state.isToday) {
            OfferChip(stringResource(R.string.daily_today_ready), viewModel::openToday)
        }
        earlier.forEach { dig ->
            OfferChip(stringResource(R.string.daily_earlier_dig, dig.title)) { viewModel.openOther(dig.key) }
        }
    }
}

@Composable
private fun OfferChip(text: String, onClick: () -> Unit) {
    val colors = RelicTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.gold,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, colors.gold.copy(alpha = 0.6f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

private val ScreenPadding = 16.dp
private const val MaxOtherDigs = 2
private const val RevealMs = 1000
