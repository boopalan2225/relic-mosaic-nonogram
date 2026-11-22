package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import com.clevercorner.relic.domain.model.CoinSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The purse, as the screens that *spend* from it see it: a balance and one
 * guarded way to pay.
 *
 * A focused adapter in the mould of [InterstitialRepository]. Earning stays
 * in [SaveRepository], next to the rules for how much each source pays; this
 * is only the everyday small spends (refills), which have no rule beyond
 * "can you afford it".
 */
class WalletRepository(private val store: DataStore<GameSaveDto>) {

    val coins: Flow<Int> = store.data.map { it.coins }.distinctUntilChanged()

    /**
     * Spends [cost] coins, if there are that many.
     *
     * The balance is checked and charged inside one atomic `updateData`, so
     * two quick taps cannot both pass the check and push the purse negative.
     *
     * @return whether the coins were spent.
     */
    suspend fun trySpend(cost: Int, source: CoinSource): Boolean {
        var paid = false
        store.updateData { save ->
            if (cost <= 0 || save.coins < cost) return@updateData save
            paid = true
            save.spend(cost, source)
        }
        return paid
    }
}
