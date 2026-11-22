package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.clevercorner.relic.ui.common.LocalFeedback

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
 * - **every mark** gets the lightest tick. A drag across nine cells fires
 *   it nine times, so anything heavier turns a stroke into a drill.
 * - **a line falling into place** gets a thump. It is the only moment
 *   in a plot that is worth more than a tick, and it is earned.
 *
 * Both are driven off counters rather than off the session, so the effects
 * cannot re-fire when the board recomposes for an unrelated reason -- a
 * theme change replaying the last twelve clicks would be a delightful bug
 * to find in the wild.
 *
 * How the effects reach the player (and why not the system's own UI
 * feedback) is explained on [com.clevercorner.relic.ui.common.Feedback].
 */
@Composable
fun BoardFeedback(state: PuzzleUiState) {
    val feedback = LocalFeedback.current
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
        if (gained) feedback.thump(haptics = hapticsOn)
    }
}

/**
 * One neutral tick per landed mark. Never correctness-coded: the same click
 * for a right mark and a wrong one, which is what lets the Daily Dig share it.
 */
@Composable
fun MarkTickFeedback(markTicks: Int, soundEnabled: Boolean, hapticsEnabled: Boolean) {
    val feedback = LocalFeedback.current
    // Read through `rememberUpdatedState` so the effect always sees the
    // current preference without restarting on a toggle.
    val soundOn by rememberUpdatedState(soundEnabled)
    val hapticsOn by rememberUpdatedState(hapticsEnabled)

    LaunchedEffect(markTicks) {
        if (markTicks == 0) return@LaunchedEffect
        feedback.tick(sound = soundOn, haptics = hapticsOn)
    }
}
