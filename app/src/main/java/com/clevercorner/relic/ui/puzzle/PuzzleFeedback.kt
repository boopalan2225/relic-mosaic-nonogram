package com.clevercorner.relic.ui.puzzle

import android.view.SoundEffectConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * The board's sense of touch: a tick per mark, a thump per finished line.
 *
 * This exists because Settings has offered "Sound effects — a soft click
 * when you mark a cell" and "Haptic feedback" since before the board could
 * do either. A preference that controls nothing is worse than no
 * preference, and a nonogram with no response to a mark feels like a form,
 * not a game.
 *
 * Two weights, deliberately:
 *
 * - **every mark** gets `TextHandleMove`, the lightest tick Compose
 *   exposes. A drag across nine cells fires it nine times, so anything
 *   heavier turns a stroke into a drill.
 * - **a line falling into place** gets `LongPress`. It is the only moment
 *   in a plot that is worth more than a tick, and it is earned.
 *
 * Both are driven off counters rather than off the session, so the effects
 * cannot re-fire when the board recomposes for an unrelated reason -- a
 * theme change replaying the last twelve clicks would be a delightful bug
 * to find in the wild.
 */
@Composable
fun BoardFeedback(state: PuzzleUiState) {
    val haptics = LocalHapticFeedback.current
    val session = state.session

    MarkTickFeedback(state.markTicks, state.soundEnabled, state.hapticsEnabled)
    val hapticsOn by rememberUpdatedState(state.hapticsEnabled)

    val linesDone = (session?.satisfiedRows?.size ?: 0) + (session?.satisfiedColumns?.size ?: 0)
    // Only *gaining* a line is an event. Losing one (a cleared cross, say)
    // is not a punishment the hand needs to feel.
    val previousLines = remember(session?.puzzleId) { mutableIntStateOf(linesDone) }
    LaunchedEffect(linesDone) {
        val gained = linesDone > previousLines.intValue
        previousLines.intValue = linesDone
        if (!gained) return@LaunchedEffect
        if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

/**
 * One neutral tick per landed mark. Never correctness-coded: the same click
 * for a right mark and a wrong one, which is what lets the Daily Dig share it.
 */
@Composable
fun MarkTickFeedback(markTicks: Int, soundEnabled: Boolean, hapticsEnabled: Boolean) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    // Read through `rememberUpdatedState` so the effect always sees the
    // current preference without restarting on a toggle.
    val soundOn by rememberUpdatedState(soundEnabled)
    val hapticsOn by rememberUpdatedState(hapticsEnabled)

    LaunchedEffect(markTicks) {
        if (markTicks == 0) return@LaunchedEffect
        if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (soundOn) view.playSoundEffect(SoundEffectConstants.CLICK)
    }
}
