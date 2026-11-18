package com.clevercorner.relic.ui.coins

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.save.TransactionDto
import com.clevercorner.relic.domain.model.CoinSource
import com.clevercorner.relic.ui.common.CoinAmount
import com.clevercorner.relic.ui.common.CoinGlyph
import com.clevercorner.relic.ui.common.LaurelSprigGlyph
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.theme.RelicTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The wallet: balance, lifetime totals, and every honest way this offline
 * game has to earn more -- a rewarded ad, today's featured dig, and a
 * referral code.
 *
 * Dressed in the same material as Home, deliberately: a gold-framed card
 * is the one object this app has ever called "important," and a treasury
 * is exactly the kind of thing that word belongs to. See [WalletCard].
 *
 * Reached from the purse chip wherever it appears (Home, Museum, the
 * category browser), from the new Wallet entry on Settings, and from the
 * unlock till's "Earn more coins" when a player is short. Those are the
 * two moods this screen has to serve: idle curiosity about where coins
 * came from, and someone who just hit a wall and wants to know what to do
 * about it right now. The balance sits at the top for the first mood;
 * "Ways to earn coins" sits right under it, not buried below the activity
 * log, for the second.
 *
 * @param onOpenDailyFeature expedition id and plot index of today's
 *   featured dig, for the "Go dig it" button.
 */
@Composable
fun CoinsScreen(
    viewModel: CoinsViewModel,
    onOpenDailyFeature: (expeditionId: String, plotIndex: Int) -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(
            title = stringResource(R.string.coins_title),
            onBack = onBack,
            onHome = onHome,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            TreasuryCard(
                coins = state.coins,
                lifetimeEarned = state.lifetimeEarned,
                lifetimeSpent = state.lifetimeSpent,
            )

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                WalletSectionLabel(stringResource(R.string.coins_earn_title))

                RewardedAdCard(
                    remainingToday = state.adRewardsRemainingToday,
                    message = state.adRewardMessage,
                    onEarned = viewModel::onAdRewardEarned,
                    onMessageShown = viewModel::consumeAdRewardMessage,
                )

                DailyFeatureCard(
                    feature = state.dailyFeature,
                    claimedToday = state.claimedToday,
                    streakCount = state.streakCount,
                    onGoDig = onOpenDailyFeature,
                )

                ReferralCard(
                    code = state.referralCode,
                    redeemed = state.referralRedeemed,
                    message = state.referralMessage,
                    onRedeem = viewModel::redeemReferral,
                    onMessageShown = viewModel::consumeReferralMessage,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WalletSectionLabel(stringResource(R.string.coins_activity_title), dot = colors.textSecondary)
                ActivityLog(transactions = state.transactions)
            }
        }
    }
}

/**
 * The hero of the screen: a glowing medallion, the balance in its biggest
 * type anywhere in the app, and lifetime earned/spent as a pair of small
 * gold-rimmed pills rather than plain stacked text -- the same move
 * [com.clevercorner.relic.ui.catalog.ExpeditionCard] makes with its ribbon
 * badge, here applied to a number instead of a word.
 */
@Composable
private fun TreasuryCard(coins: Int, lifetimeEarned: Int, lifetimeSpent: Int) {
    val colors = RelicTheme.colors

    WalletCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LaurelSprigGlyph(colors.heroOnSurfaceMuted)
            Text(
                text = stringResource(R.string.coins_balance_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.heroOnSurfaceMuted,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            LaurelSprigGlyph(colors.heroOnSurfaceMuted, mirrored = true)
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            GoldGlow(size = 84.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CoinGlyph(colors.heroOnSurface, size = 22.dp)
                Text(
                    text = coins.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LifetimeStatPill(
                label = stringResource(R.string.coins_lifetime_earned_label),
                amount = lifetimeEarned,
                modifier = Modifier.weight(1f),
            )
            LifetimeStatPill(
                label = stringResource(R.string.coins_lifetime_spent_label),
                amount = lifetimeSpent,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One lifetime stat, as a small gold-rimmed capsule rather than bare text. */
@Composable
private fun LifetimeStatPill(label: String, amount: Int, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.heroSurfaceDeep)
            .border(1.dp, goldFrame(), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
        )
        CoinAmount(amount = amount, tint = colors.heroOnSurface, glyphSize = 12.dp)
    }
}

/** Newest-first list of recent earns and spends. Bounded by `MAX_TRANSACTIONS`, so a plain Column is enough. */
@Composable
private fun ActivityLog(transactions: List<TransactionDto>) {
    val colors = RelicTheme.colors

    if (transactions.isEmpty()) {
        Text(
            text = stringResource(R.string.coins_activity_empty),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            transactions.forEach { TransactionRow(it) }
        }
    }
}

@Composable
private fun TransactionRow(transaction: TransactionDto) {
    val colors = RelicTheme.colors
    val source = runCatching { CoinSource.valueOf(transaction.source) }.getOrNull()
    val earned = transaction.type == "EARN"
    val amountColor = if (earned) colors.gold else colors.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = source?.let { stringResource(it.labelRes()) } ?: transaction.source,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
            Text(
                text = formatTimestamp(transaction.atEpochMillis),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }
        Text(
            text = "${if (earned) "+" else "\u2212"}${transaction.amount}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = amountColor,
        )
    }
}

/** Display name for a ledger line's source. */
private fun CoinSource.labelRes(): Int = when (this) {
    CoinSource.PLOT_RESTORED -> R.string.coins_source_PLOT_RESTORED
    CoinSource.EXPEDITION_COMPLETE -> R.string.coins_source_EXPEDITION_COMPLETE
    CoinSource.WELCOME_BONUS -> R.string.coins_source_WELCOME_BONUS
    CoinSource.DAILY_PUZZLE -> R.string.coins_source_DAILY_PUZZLE
    CoinSource.STREAK_MILESTONE -> R.string.coins_source_STREAK_MILESTONE
    CoinSource.REFERRAL -> R.string.coins_source_REFERRAL
    CoinSource.REWARDED_AD -> R.string.coins_source_REWARDED_AD
    CoinSource.EXPEDITION_PURCHASE -> R.string.coins_source_EXPEDITION_PURCHASE
    CoinSource.DEBUG_GRANT -> R.string.coins_source_DEBUG_GRANT
}

/** Short enough for a ledger row; the save only ever keeps a bounded recent window anyway. */
private fun formatTimestamp(epochMillis: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(epochMillis))
