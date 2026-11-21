package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.first

/**
 * The one counter behind the between-levels ad, in the shared save store.
 *
 * A focused adapter in the mould of [ReviewRepository], so the already-large
 * `SaveRepository` does not grow for one integer.
 */
class InterstitialRepository(private val store: DataStore<GameSaveDto>) {

    /** Levels finished since the last between-levels ad. */
    suspend fun levelsSinceAd(): Int = store.data.first().levelsSinceInterstitial

    suspend fun levelCleared() {
        store.updateData { it.copy(levelsSinceInterstitial = it.levelsSinceInterstitial + 1) }
    }

    suspend fun adShown() {
        store.updateData { it.copy(levelsSinceInterstitial = 0) }
    }
}
