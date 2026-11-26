package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.save.DailyRecordDto
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.ChallengeRules
import com.clevercorner.relic.domain.daily.CorruptionStyle
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailyHint
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.ui.puzzle.asRowText
import com.clevercorner.relic.ui.common.CelebrationArt
import com.clevercorner.relic.ui.common.CelebrationBonusAd
import com.clevercorner.relic.ui.common.CompletionCelebration
import com.clevercorner.relic.ui.common.DialogTone
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.RelicConfirmDialog
import com.clevercorner.relic.ui.common.RestartGlyph
import com.clevercorner.relic.ui.common.WarningGlyph
import com.clevercorner.relic.ui.puzzle.HintCard
import com.clevercorner.relic.ui.puzzle.ControlHeight
import com.clevercorner.relic.ui.puzzle.HintIcon
import com.clevercorner.relic.ui.puzzle.PaintModeToggle
import com.clevercorner.relic.ui.puzzle.explain
import com.clevercorner.relic.ui.puzzle.toolbarSurface
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Fill/Cross, Hint and the "i", all on **one** row. No Undo or Redo: a wrong
 * mark is corrected for the player (as on an expedition board) and touching a
 * marked square clears it, so there is nothing left for them to undo.
 *
 * One row on purpose. The board is what the player's finger has to hit and
 * it takes whatever height the rest of the screen leaves, so every extra row
 * here shrinks every cell. (A labelled "How to play" pill on a row of its own
 * was tried; it cost the board about 48dp of height.)
 *
 * The toggle sizes itself with `weight`, so it must be handed a weight in a
 * full-width row; Hint and the "i" take only what they need.
 */
@Composable
internal fun DailyControls(
    state: DailyDigUiState,
    session: DailySession,
    viewModel: DailyDigViewModel,
    onHelp: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaintModeToggle(state.paintMode, viewModel::setPaintMode, Modifier.weight(1f))
        HintButton(enabled = state.canPlay, hintsLeft = session.hintsRemaining, onClick = viewModel::useHint)
        HowToPlayButton(onHelp)
    }
}

/**
 * The way to the rules: a round "i" on the same material as Hint, beside it.
 * It is read aloud as "How to play".
 */
@Composable
private fun HowToPlayButton(onClick: () -> Unit) {
    val label = stringResource(R.string.daily_help_title)
    Box(
        modifier = Modifier
            .size(HowToPlaySize)
            .toolbarSurface(CircleShape)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        InfoGlyph(tint = RelicTheme.colors.gold, size = HowToPlayGlyph)
    }
}

private val HowToPlaySize = 48.dp
private val HowToPlayGlyph = 26.dp

/**
 * Hint, with what is left written out ("2 left") rather than hidden in a
 * badge. At zero the line becomes "Get more": pressing it offers the ad.
 */
@Composable
private fun HintButton(enabled: Boolean, hintsLeft: Int, onClick: () -> Unit) {
    val colors = RelicTheme.colors
    val spoken = stringResource(if (hintsLeft > 0) R.string.puzzle_hint else R.string.puzzle_hint_watch)
    val lit = enabled && hintsLeft > 0
    Row(
        modifier = Modifier
            .height(ControlHeight)
            .toolbarSurface(RoundedCornerShape(percent = 50), enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                if (!enabled) disabled()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LampGlyph(tint = if (lit) colors.gold else colors.heroOnSurfaceMuted, size = HintIcon)
        Column {
            Text(
                text = stringResource(R.string.puzzle_hint),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.heroOnSurface else colors.heroOnSurfaceMuted,
            )
            Text(
                text = if (hintsLeft > 0) {
                    stringResource(R.string.daily_hints_left, hintsLeft)
                } else {
                    stringResource(R.string.daily_hints_get_more)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (lit) colors.gold else colors.heroOnSurfaceMuted,
            )
        }
    }
}

/**
 * The single message slot above the controls, in priority order: a save
 * problem, an unreadable save, a hint, a covered-cell explanation, and
 * otherwise the day's quiet objective.
 */
@Composable
internal fun DailyMessage(state: DailyDigUiState, session: DailySession, viewModel: DailyDigViewModel) {
    when {
        state.saveFailed -> ActionBanner(
            text = stringResource(R.string.daily_save_failed),
            action = stringResource(R.string.daily_save_retry),
            onAction = viewModel::retrySave,
        )

        state.unreadableSave -> ActionBanner(
            text = stringResource(R.string.daily_unreadable),
            action = stringResource(R.string.daily_unreadable_reset),
            onAction = viewModel::resetUnreadable,
        )

        state.phase == DailyPhase.SAVING_COMPLETION -> Banner(stringResource(R.string.daily_recording))

        state.hint != null -> HintCard(message = state.hint.message(), onDismiss = viewModel::dismissHint)

        state.flagNotice != null -> HintCard(message = state.flagNotice.message(), onDismiss = viewModel::dismissHint)

        state.coverTouched -> HintCard(
            message = stringResource(R.string.daily_covered_notice),
            onDismiss = viewModel::dismissHint,
        )

        else -> session.objective()?.let { Banner(it) }
    }
}

@Composable
private fun DailyHint.message(): String = when (this) {
    is DailyHint.Explained -> deduction.explain()
    DailyHint.Nothing -> stringResource(R.string.daily_hint_nothing)
}

@Composable
private fun FlagNotice.message(): String {
    val line = line.spoken()
    val res = when {
        reading && found -> R.string.daily_reading_found
        reading -> R.string.daily_reading_wrong
        found -> R.string.daily_flag_found
        else -> R.string.daily_flag_wrong
    }
    return stringResource(res, line)
}

@Composable
internal fun LineRef.spoken(): String = stringResource(
    if (orientation == LineOrientation.ROW) R.string.daily_line_row else R.string.daily_line_column,
    index + 1,
)

/**
 * The one line worth showing while playing: in Sealed Discovery, which line
 * lifts the next covering; on a Corrupted Tablet, what to do about the false
 * clue. The other kinds have nothing live to say (their rule is in the story
 * and under Help), so they show nothing and the board gets the room.
 */
@Composable
private fun DailySession.objective(): String? = when (challenge.kind) {
    ChallengeKind.SEALED_DISCOVERY -> {
        val release = nextRelease
        if (release == null) {
            stringResource(R.string.daily_status_sealed_open)
        } else {
            stringResource(R.string.daily_status_sealed, release.line.spoken())
        }
    }

    ChallengeKind.CORRUPTED_TABLET -> corruptionObjective()

    ChallengeKind.RESTORATION, ChallengeKind.LOST_RECORDS, ChallengeKind.MIRROR_RELIC -> null
}

/**
 * What to do about the false clue, in the vocabulary of today's style. Each
 * line names the thing the player can check, because that is the fair
 * way to find a lie: the two readings, the seal's number, or the smudges.
 */
@Composable
private fun DailySession.corruptionObjective(): String {
    val rules = challenge.rules as? ChallengeRules.Corrupted ?: return ""
    if (flaggedLine != null) return stringResource(R.string.daily_status_corrupted_found)
    return when (rules.style) {
        CorruptionStyle.TWIN_INK -> {
            val readings = challenge.twinReadings.orEmpty()
            stringResource(
                R.string.daily_status_twin,
                rules.line.spoken(),
                readings.getOrNull(0)?.asRowText().orEmpty(),
                readings.getOrNull(1)?.asRowText().orEmpty(),
            )
        }
        CorruptionStyle.GRAND_TOTAL -> stringResource(R.string.daily_status_seal, challenge.answerTotal)
        CorruptionStyle.SMUDGED -> stringResource(R.string.daily_status_smudged, (rules.smudged - clearedLines).size)
    }
}

/** A quiet objective strip: a gold rule down the left edge, the text beside it. */
@Composable
private fun Banner(text: String, accent: Color = RelicTheme.colors.gold, trailing: (@Composable () -> Unit)? = null) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp),
        )
        trailing?.invoke()
    }
}

@Composable
private fun ActionBanner(text: String, action: String, onAction: () -> Unit) {
    Banner(text, accent = RelicTheme.colors.mistake) {
        TextButton(onClick = onAction) { Text(action, fontWeight = FontWeight.Bold) }
    }
}

/**
 * The finish: the painting is lifted off the board and framed, then the
 * record. Says "recorded" only because the write has already completed; no
 * coins, streak or rating -- the painting is the reward.
 */
@Composable
internal fun DailyCelebration(
    challenge: DailyChallenge,
    record: DailyRecordDto,
    art: ImageBitmap?,
    from: Rect?,
    animate: Boolean,
    hapticsEnabled: Boolean,
    showRecorded: Boolean,
    onDone: () -> Unit,
    onCalendar: () -> Unit,
    bonusAdAvailable: Boolean,
    bonusAdEarned: Int,
    onBonusAdEarned: () -> Unit,
) {
    val composition = challenge.composition
    CompletionCelebration(
        art = remember(art, composition) { CelebrationArt(art, composition.art.size, composition.crop) },
        from = from,
        kicker = stringResource(R.string.daily_celebration_kicker),
        title = record.subject,
        note = record.completionNote,
        rewards = emptyList(),
        chips = listOfNotNull(
            stringResource(R.string.daily_recorded).takeIf { showRecorded },
            stringResource(R.string.daily_hints_used, record.hintsUsed).takeIf { record.hintsUsed > 0 },
        ),
        primaryLabel = stringResource(R.string.daily_dig_done),
        onPrimary = onDone,
        secondaryLabel = stringResource(R.string.daily_calendar_button),
        onSecondary = onCalendar,
        animate = animate,
        hapticsEnabled = hapticsEnabled,
        alwaysShowInterstitial = animate,
        bonus = {
            CelebrationBonusAd(
                available = bonusAdAvailable,
                earned = bonusAdEarned,
                onEarned = onBonusAdEarned,
            )
        },
    )
}

@Composable
internal fun RestartDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    RelicConfirmDialog(
        title = stringResource(R.string.daily_restart_title),
        body = stringResource(R.string.daily_restart_confirm),
        tone = DialogTone.GOLD,
        emblem = { tint -> RestartGlyph(tint) },
        keepLabel = stringResource(R.string.daily_restart_keep),
        confirmLabel = stringResource(R.string.daily_restart),
        onKeep = onDismiss,
        onConfirm = onConfirm,
    )
}

/** Asked before a flag lands, because a wrong one costs a heart. */
@Composable
internal fun FlagClueDialog(line: LineRef, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    RelicConfirmDialog(
        title = stringResource(R.string.daily_flag_title),
        body = stringResource(R.string.daily_flag_confirm, line.spoken()),
        tone = DialogTone.GOLD,
        emblem = { tint -> WarningGlyph(tint) },
        keepLabel = stringResource(R.string.daily_flag_keep),
        confirmLabel = stringResource(R.string.daily_flag_action),
        onKeep = onDismiss,
        onConfirm = onConfirm,
    )
}
