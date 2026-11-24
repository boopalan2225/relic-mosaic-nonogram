package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.plotUv
import com.clevercorner.relic.ui.common.CelebrationArt
import com.clevercorner.relic.ui.common.CelebrationBonusAd
import com.clevercorner.relic.ui.common.CompletionCelebration

/**
 * The finish of an expedition plot: the patch just restored is lifted off
 * the board, framed, and the pay packet arrives beneath it.
 *
 * The coin lines appear only when there is something to say: a plot paid
 * twice today for two different reasons should read as two lines, not one
 * unexplained big number, and a "+0 coins" would be a worse lie than silence.
 * There is no score and no stars; the picture is the celebration.
 */
@Composable
internal fun PuzzleCelebration(
    state: PuzzleUiState,
    from: Rect?,
    onBackToMap: () -> Unit,
    onBonusAdEarned: () -> Unit,
) {
    val expedition = state.expedition ?: return
    val plot = state.plot ?: return
    val session = state.session ?: return

    val art = remember(state.artwork, expedition, plot) {
        CelebrationArt(state.artwork, expedition.art.size, expedition.grid.plotUv(plot))
    }
    val bonus = state.dailyBonusAwarded
    val streak = state.dailyStreakAfterClaim
    CompletionCelebration(
        art = art,
        from = from,
        kicker = stringResource(R.string.puzzle_restored),
        title = expedition.title,
        note = stringResource(R.string.puzzle_restored_body, session.targetCount),
        rewards = buildList {
            if (state.coinsAwarded > 0) add(stringResource(R.string.coins_earned, state.coinsAwarded))
            if (bonus > 0) {
                add(
                    streak?.let { stringResource(R.string.daily_bonus_earned_with_streak, bonus, it) }
                        ?: stringResource(R.string.daily_bonus_earned, bonus),
                )
            }
        },
        chips = emptyList(),
        primaryLabel = stringResource(R.string.puzzle_back_to_map),
        onPrimary = onBackToMap,
        hapticsEnabled = state.hapticsEnabled,
        bonus = {
            CelebrationBonusAd(
                available = state.bonusAdAvailable,
                earned = state.bonusAdEarned,
                onEarned = onBonusAdEarned,
            )
        },
    )
}
