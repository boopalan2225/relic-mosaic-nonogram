package com.clevercorner.relic.ui.coins

import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.AdFreeRepository
import com.clevercorner.relic.data.save.AdRewardResult
import com.clevercorner.relic.data.save.ReferralResult
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.data.save.TransactionDto
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.domain.model.dailyFeaturedPlot
import com.clevercorner.relic.domain.model.todayEpochDay
import com.clevercorner.relic.domain.model.unlockedExpeditionIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Where today's featured plot lives, for the wallet's "go dig it" card. */
data class DailyFeature(val expeditionId: String, val expeditionTitle: String, val plotIndex: Int)

/** Everything the wallet screen shows. */
@Immutable
data class CoinsUiState(
    val isLoading: Boolean = true,
    val coins: Int = 0,
    val lifetimeEarned: Int = 0,
    val lifetimeSpent: Int = 0,
    val transactions: List<TransactionDto> = emptyList(),
    val referralCode: String = "",
    val referralRedeemed: Boolean = false,
    val referralMessage: ReferralResult? = null,
    val streakCount: Int = 0,
    val claimedToday: Boolean = false,
    val dailyFeature: DailyFeature? = null,
    val adRewardsRemainingToday: Int = CoinEconomy.RewardedAdDailyCap,
    val adRewardMessage: AdRewardResult? = null,
    /** Owns the ad-free purchase, so the wallet offers the daily stipend instead of ad coins. */
    val adFreeOwned: Boolean = false,
    val stipendClaimedToday: Boolean = false,
)

/**
 * Backs the wallet screen: the balance, the lifetime totals, the activity
 * log, and every earning method this offline app can honestly offer.
 *
 * Deliberately its own ViewModel rather than more fields bolted onto
 * [com.clevercorner.relic.ui.catalog.CatalogViewModel]. That one answers
 * "what is installed and how far along is it" for three screens that all
 * ask the same question; this answers a different one -- "where do my
 * coins come from" -- that only one screen asks, and bolting it on would
 * have meant every catalogue screen recomposing on an ad-cap tick it does
 * not care about.
 */
/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class CoinsViewModel(
    private val content: ContentRepository,
    private val saves: SaveRepository,
    private val adFree: AdFreeRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    private val _state = MutableStateFlow(CoinsUiState())
    val state: StateFlow<CoinsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val code = saves.ensureReferralCode()
            _state.value = _state.value.copy(referralCode = code)
        }

        viewModelScope.launch {
            combine(
                saves.coins,
                saves.lifetimeCoinsEarned,
                saves.lifetimeCoinsSpent,
                saves.recentTransactions,
                saves.referralRedeemed,
            ) { coins, earned, spent, transactions, redeemed ->
                WalletSnapshot(coins, earned, spent, transactions, redeemed)
            }.collect { snapshot ->
                _state.value = _state.value.copy(
                    isLoading = false,
                    coins = snapshot.coins,
                    lifetimeEarned = snapshot.earned,
                    lifetimeSpent = snapshot.spent,
                    transactions = snapshot.transactions,
                    referralRedeemed = snapshot.redeemed,
                )
            }
        }

        val today = todayEpochDay()
        viewModelScope.launch {
            combine(
                saves.dailyStreakCount,
                saves.dailyStreakLastEpochDay,
                saves.adRewardsRemainingToday(today),
            ) { streak, lastClaimed, adRemaining ->
                Triple(streak, lastClaimed == today, adRemaining)
            }.collect { (streak, claimedToday, adRemaining) ->
                _state.value = _state.value.copy(
                    streakCount = streak,
                    claimedToday = claimedToday,
                    adRewardsRemainingToday = adRemaining,
                )
            }
        }

        viewModelScope.launch { loadDailyFeature(today) }

        viewModelScope.launch {
            combine(adFree.owned, adFree.stipendClaimedOn(today)) { owned, claimed -> owned to claimed }
                .collect { (owned, claimed) ->
                    _state.value = _state.value.copy(adFreeOwned = owned, stipendClaimedToday = claimed)
                }
        }
    }

    /**
     * Picks today's featured plot once, the same way
     * [com.clevercorner.relic.ui.puzzle.PuzzleViewModel] privately checks
     * whether a given plot *is* that pick -- see that class for why this is
     * not kept reactive to every progress change instead.
     */
    private suspend fun loadDailyFeature(epochDay: Long) {
        val catalog = runCatching { content.catalog() }.getOrNull() ?: return
        val progressById = saves.allProgress(catalog.expeditions).first()
        val purchasedIds = saves.purchasedExpeditionIds.first()
        val unlocked = unlockedExpeditionIds(catalog.expeditions, progressById, purchasedIds)
        val featured = dailyFeaturedPlot(catalog.expeditions, progressById, unlocked, epochDay)
            ?: return
        val (expedition, plot) = featured
        _state.value = _state.value.copy(
            dailyFeature = DailyFeature(
                expeditionId = expedition.id,
                expeditionTitle = expedition.title,
                plotIndex = expedition.grid.indexOf(plot),
            ),
        )
    }

    /** Redeems a friend's code. See [SaveRepository.redeemReferralCode] for the honesty limits. */
    fun redeemReferral(code: String) {
        viewModelScope.launch {
            val ownCode = _state.value.referralCode
            val result = saves.redeemReferralCode(code, ownCode)
            analytics.log(Events.referralRedeemed(result.name.lowercase()))
            _state.value = _state.value.copy(referralMessage = result)
        }
    }

    fun consumeReferralMessage() {
        _state.value = _state.value.copy(referralMessage = null)
    }

    /**
     * Called only from [com.clevercorner.relic.ui.common.RewardedAdController]'s
     * earned-reward callback -- never from a tap, a dismiss, or a failed show.
     */
    fun onAdRewardEarned() {
        viewModelScope.launch {
            val result = saves.grantAdReward(todayEpochDay())
            _state.value = _state.value.copy(adRewardMessage = result)
        }
    }

    fun consumeAdRewardMessage() {
        _state.value = _state.value.copy(adRewardMessage = null)
    }

    /** The ad-free owner's daily coins. The repository refuses a second claim and a non-owner. */
    fun claimStipend() {
        viewModelScope.launch { adFree.claimStipend(todayEpochDay()) }
    }

    /** The three flows a wallet row is built from, carried together -- see [CatalogSnapshot]'s cousin in CatalogViewModel. */
    private data class WalletSnapshot(
        val coins: Int,
        val earned: Int,
        val spent: Int,
        val transactions: List<TransactionDto>,
        val redeemed: Boolean,
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CoinsViewModel(
                    content = container.content,
                    saves = container.saves,
                    adFree = container.adFree,
                    analytics = container.telemetry.analytics,
                )
            }
        }
    }
}
