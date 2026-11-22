package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.data.save.WalletRepository
import com.clevercorner.relic.domain.model.CoinSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The purse as a refill dialog sees it: how much is in it, and one way to
 * pay out of it.
 *
 * App-wide for the same reason as the rewarded-ad controller -- a dozen
 * dialogs want the same two things and none should know about DataStore.
 * [coins] is a state read, so only the composables that show a balance
 * recompose when it changes; the object itself never changes.
 */
@Stable
class Wallet internal constructor(
    private val repository: WalletRepository,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
) {
    var coins by mutableIntStateOf(0)
        internal set

    fun canAfford(cost: Int): Boolean = coins >= cost

    /**
     * Pays [cost] and, only if it was paid, calls [onPaid].
     *
     * A refused payment (the purse emptied between the tap and the write)
     * does nothing at all -- no reward and no charge.
     */
    fun spend(cost: Int, source: CoinSource, onPaid: () -> Unit) {
        scope.launch {
            if (repository.trySpend(cost, source)) {
                analytics.log(Events.coinsSpent(source.name.lowercase(), cost))
                onPaid()
            }
        }
    }
}

/** The app's wallet. Null outside [ProvideWallet], so a preview simply offers no coin option. */
val LocalWallet = staticCompositionLocalOf<Wallet?> { null }

@Composable
fun ProvideWallet(
    repository: WalletRepository,
    analytics: AnalyticsTracker,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val wallet = remember(repository) { Wallet(repository, analytics, scope) }
    LaunchedEffect(wallet) { repository.coins.collect { wallet.coins = it } }
    CompositionLocalProvider(LocalWallet provides wallet, content = content)
}
