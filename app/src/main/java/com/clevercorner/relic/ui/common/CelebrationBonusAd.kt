package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Watch a short ad for more coins", offered at the happiest moment in the
 * game: the instant a picture has just been restored.
 *
 * ## Why here
 *
 * A rewarded ad converts best when the player is pleased with themselves and
 * has just been handed a reward, because the ad then reads as *more of the
 * same good thing* rather than as an interruption. It is also the one place
 * the offer is guaranteed to be seen by every player on every win without
 * adding a screen. It is the standard top-performing rewarded placement for
 * a reason, and the app had none.
 *
 * ## Why this does not unbalance the economy
 *
 * It is not a new faucet. It pays the same [CoinEconomy.RewardedAdReward]
 * through the same `grantAdReward` as the Coins screen, so it spends the
 * *same* [CoinEconomy.RewardedAdDailyCap] of five a day. A player who uses
 * all five here has simply used them here instead of there. Whatever
 * balancing went into that cap still holds, and it is enforced in one place:
 * the save.
 *
 * ## Why it hides itself
 *
 * An offer that cannot be honoured is worse than none. It renders only when
 * the cap has room and an ad is actually loaded and ready, so there is never
 * a button that spins, a "try again" on a win screen, or a promise the next
 * tap cannot keep. (The Coins screen is the place that explains failures.)
 *
 * Ad-free owners do not see it: they have chosen not to be shown ads, and a
 * celebration that tries to sell them one would be an unwelcome surprise.
 *
 * @param available whether the daily cap still has room, decided by the save.
 * @param earned the coins already paid by this offer; non-zero swaps the
 *   button for a thank-you so it cannot be pressed twice for one win.
 */
@Composable
fun CelebrationBonusAd(
    available: Boolean,
    earned: Int,
    onEarned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    if (earned > 0) {
        Text(
            text = stringResource(R.string.celebration_bonus_ad_thanks, earned),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.gold,
            modifier = modifier,
        )
        return
    }

    // Ad-free owners opted out of ads, and this is one.
    if (!LocalAdsEnabled.current || !available) return

    val controller = LocalRewardedAdController.current
    // Only a ready ad is offered. Anything else renders nothing, silently.
    if (controller.offer != AdOffer.READY) return

    PrimaryActionPill(
        label = stringResource(R.string.celebration_bonus_ad, CoinEconomy.RewardedAdReward),
        onClick = { controller.show(AdPlacement.CELEBRATION_BONUS, onEarned = onEarned) },
        modifier = modifier.fillMaxWidth().widthIn(max = 320.dp),
        pulsing = false,
        laurels = false,
        // The gold-ruled card material, so it reads as a bonus beside the
        // teal "leave" action rather than competing with it.
        fill = PillFill.CARD,
    )
}
