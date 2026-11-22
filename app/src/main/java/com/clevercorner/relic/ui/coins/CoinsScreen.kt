package com.clevercorner.relic.ui.coins

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import com.clevercorner.relic.ui.common.LaurelSprig
import com.clevercorner.relic.ui.common.LaurelFlourish
import com.clevercorner.relic.ui.common.PaintedScreenHeader
import com.clevercorner.relic.ui.common.RibbonHeading
import com.clevercorner.relic.ui.common.safeBottomPadding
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
        PaintedScreenHeader(
            title = stringResource(R.string.coins_title),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeBottomPadding()
                .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) })
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            TreasuryCard(
                coins = state.coins,
                lifetimeEarned = state.lifetimeEarned,
                lifetimeSpent = state.lifetimeSpent,
            )

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RibbonHeading(stringResource(R.string.coins_earn_title))

                // Rewarded ads are the player's own choice, so the card is
                // there for everyone. An ad-free owner also gets the daily
                // stipend.
                RewardedAdCard(
                    remainingToday = state.adRewardsRemainingToday,
                    message = state.adRewardMessage,
                    onEarned = viewModel::onAdRewardEarned,
                    onMessageShown = viewModel::consumeAdRewardMessage,
                )
                if (state.adFreeOwned) {
                    PatronStipendCard(
                        claimedToday = state.stipendClaimedToday,
                        onClaim = viewModel::claimStipend,
                    )
                }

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
                RibbonHeading(stringResource(R.string.coins_activity_title))
                ActivityLog(transactions = state.transactions)
            }

            // The treasury's last word: the same laurels that flank Home's
            // button, around a coin, so the page ends rather than stops.
            LaurelFlourish { CoinGlyph(colors.gold, size = 18.dp) }
        }
    }
}

/**
 * The hero of the screen: a glowing, twinkling medallion, the balance in
 * its biggest type anywhere in the app, and lifetime earned/spent as a
 * pair of small gold-rimmed pills rather than plain stacked text -- the
 * same move [com.clevercorner.relic.ui.catalog.ExpeditionCard] makes with
 * its ribbon badge, here applied to a number instead of a word.
 *
 * The balance itself never jumps straight to a new value: it rolls there
 * ([animateIntAsState]), and the medallion gives one quick punch exactly
 * when the roll is upward ([rememberCoinGainBeat]) -- the two together are
 * the whole difference between "a label that states a number" and "coins
 * landing in the purse". Neither is gated on reduced motion: both are
 * one-shot reactions to something that just happened, not ambient
 * decoration, which is exactly the distinction WCAG 2.2.2 draws and the
 * same one [com.clevercorner.relic.ui.puzzle.PuzzleLives] already makes
 * for a lost heart. [GoldGlow] and [CoinSparkles] *are* ambient, so they
 * stay on [rememberMotionEnabled]'s leash, same as always.
 */
@Composable
private fun TreasuryCard(coins: Int, lifetimeEarned: Int, lifetimeSpent: Int) {
    val colors = RelicTheme.colors
    val displayedCoins by animateIntAsState(
        targetValue = coins,
        animationSpec = tween(durationMillis = BalanceRollMillis, easing = LinearOutSlowInEasing),
        label = "wallet-balance-roll",
    )
    val gainBeat = rememberCoinGainBeat(coins)

    WalletCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LaurelSprig(R.drawable.laurel_sprig_left, BalanceSprigSize)
            Text(
                text = stringResource(R.string.coins_balance_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.heroOnSurfaceMuted,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            LaurelSprig(R.drawable.laurel_sprig_right, BalanceSprigSize)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .graphicsLayer {
                    scaleX = gainBeat
                    scaleY = gainBeat
                },
        ) {
            GoldGlow(size = 84.dp)
            CoinSparkles(size = 84.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CoinGlyph(colors.heroOnSurface, size = 22.dp)
                Text(
                    text = displayedCoins.toString(),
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

/**
 * One quick punch on the medallion, exactly when the balance just moved
 * upward -- never on a spend, and never merely on arriving at the screen.
 *
 * Keyed on the *direction* of the change, the same convention
 * [com.clevercorner.relic.ui.puzzle.PuzzleLives]' loss beat uses for
 * exactly the same reason: a medallion that punched on every recomposition
 * would mean nothing by the tenth time, and one that punched on a spend
 * would be celebrating the wrong half of the ledger.
 */
@Composable
private fun rememberCoinGainBeat(coins: Int): Float {
    val beat = remember { Animatable(1f) }
    var previous by remember { mutableIntStateOf(coins) }

    LaunchedEffect(coins) {
        val gained = coins > previous
        previous = coins
        if (!gained) return@LaunchedEffect
        beat.animateTo(GainPunch, tween(durationMillis = 140, easing = FastOutSlowInEasing))
        beat.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }
    return beat.value
}

/** Painted, not the vector glyph: at this size the glyph falls apart into dashes. */
private val BalanceSprigSize = 30.dp

/** How long the balance takes to roll from one value to the next. */
private const val BalanceRollMillis = 650

/** How far the medallion punches outward on a gain, before it settles back to 1f. */
private const val GainPunch = 1.14f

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

/**
 * One line of the ledger: a small coin-medallion badge (gold for an earn,
 * muted for a spend -- the same colour the amount itself takes), the
 * source and when, and the amount.
 *
 * Was a flat, unbadged card -- fine as a table row, but a wallet's ledger
 * is not a table, it is a record of coins actually moving. The medallion
 * is the same [CoinGlyph] the Treasury's own balance and lifetime pills
 * wear, so an earn in this list reads as "a small coin arrived" rather
 * than "a line of text was logged."
 */
@Composable
private fun TransactionRow(transaction: TransactionDto) {
    val colors = RelicTheme.colors
    val source = runCatching { CoinSource.valueOf(transaction.source) }.getOrNull()
    val earned = transaction.type == "EARN"
    val amountColor = if (earned) colors.gold else colors.textSecondary
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            // A gold-tinted edge on an earn, same neutral hairline on a
            // spend -- the direction is legible from the frame alone
            // before a reader even reaches the +/- sign.
            .border(1.dp, if (earned) colors.gold.copy(alpha = 0.4f) else colors.outline, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransactionBadge(earned)
        Column(Modifier.weight(1f)) {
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
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = amountColor,
        )
    }
}

/**
 * The ledger row's coin medallion. Cut from the same tonal-wash recipe
 * [com.clevercorner.relic.ui.settings.IconChip] uses -- calibrated for this
 * row's flat `colors.surface`, not the wallet hero card's gradient -- so it
 * carries the same contrast guarantee rather than borrowing
 * [WalletIconBadge]'s hero-surface-only one.
 */
@Composable
private fun TransactionBadge(earned: Boolean) {
    val colors = RelicTheme.colors
    val tint = if (earned) colors.gold else colors.textSecondary
    val wash = tint.copy(alpha = if (RelicTheme.isDark) 0.22f else 0.15f)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(50))
            .background(wash),
        contentAlignment = Alignment.Center,
    ) {
        CoinGlyph(tint, size = 16.dp)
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
    CoinSource.HINT_REFILL -> R.string.coins_source_HINT_REFILL
    CoinSource.HEARTS_REFILL -> R.string.coins_source_HEARTS_REFILL
    CoinSource.PATRON_STIPEND -> R.string.coins_source_PATRON_STIPEND
    CoinSource.EXPEDITION_PURCHASE -> R.string.coins_source_EXPEDITION_PURCHASE
    CoinSource.DEBUG_GRANT -> R.string.coins_source_DEBUG_GRANT
}

/** Short enough for a ledger row; the save only ever keeps a bounded recent window anyway. */
private fun formatTimestamp(epochMillis: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(epochMillis))
