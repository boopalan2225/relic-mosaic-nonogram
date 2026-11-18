package com.clevercorner.relic.ui.coins

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.theme.RelicTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The wallet: balance, lifetime totals, and every honest way this offline
 * game has to earn more -- a rewarded ad, today's featured dig, and a
 * referral code.
 *
 * Reached from the purse chip wherever it appears (Home, Museum, the
 * category browser) and from the unlock till's "Earn more coins" when a
 * player is short. Those are the two moods this screen has to serve:
 * idle curiosity about where coins came from, and someone who just hit a
 * wall and wants to know what to do about it right now. The balance sits
 * at the top for the first mood; "Ways to earn coins" sits right under it,
 * not buried below the activity log, for the second.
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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BalanceCard(
                coins = state.coins,
                lifetimeEarned = state.lifetimeEarned,
                lifetimeSpent = state.lifetimeSpent,
            )

            Text(
                text = stringResource(R.string.coins_earn_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )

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

            ActivityLog(transactions = state.transactions)
        }
    }
}

/** Current spendable balance, with lifetime earned/spent underneath as context. */
@Composable
private fun BalanceCard(coins: Int, lifetimeEarned: Int, lifetimeSpent: Int) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(heroSurfaceGradient())
            .border(FrameWidth, goldFrame(), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.coins_balance_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.heroOnSurfaceMuted,
        )
        CoinAmount(
            amount = coins,
            tint = colors.heroOnSurface,
            glyphSize = 28.dp,
            style = MaterialTheme.typography.headlineMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            LifetimeStat(stringResource(R.string.coins_lifetime_earned_label), lifetimeEarned)
            LifetimeStat(stringResource(R.string.coins_lifetime_spent_label), lifetimeSpent)
        }
    }
}

@Composable
private fun LifetimeStat(label: String, amount: Int) {
    val colors = RelicTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
        )
        CoinAmount(amount = amount, tint = colors.heroOnSurfaceMuted, glyphSize = 12.dp)
    }
}

/** Newest-first list of recent earns and spends. Bounded by `MAX_TRANSACTIONS`, so a plain Column is enough. */
@Composable
private fun ActivityLog(transactions: List<TransactionDto>) {
    val colors = RelicTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.coins_activity_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
        if (transactions.isEmpty()) {
            Text(
                text = stringResource(R.string.coins_activity_empty),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        } else {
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
            .background(colors.surface, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
