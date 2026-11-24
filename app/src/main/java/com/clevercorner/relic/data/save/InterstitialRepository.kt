package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.first

/** Everything the between-levels ad policy needs, read in one go. */
data class InterstitialCounters(
    val levelsSinceAd: Int,
    val lifetimeLevelsCleared: Int,
    val shownToday: Int,
)

/**
 * The counters behind the between-levels ad, in the shared save store.
 *
 * A focused adapter in the mould of [ReviewRepository], so the already-large
 * `SaveRepository` does not grow for a handful of integers.
 */
class InterstitialRepository(private val store: DataStore<GameSaveDto>) {

    /**
     * Every counter the policy needs, from a single read.
     *
     * One read rather than three: these are consulted together, on the path
     * between finishing a level and the next screen appearing, and three
     * separate `first()` calls on the same flow is three deserialisations of
     * the same document.
     */
    suspend fun counters(epochDay: Long): InterstitialCounters {
        val save = store.data.first()
        return InterstitialCounters(
            levelsSinceAd = save.levelsSinceInterstitial,
            lifetimeLevelsCleared = save.lifetimeLevelsCleared,
            // A count from an earlier day is not today's count.
            shownToday = if (save.interstitialEpochDay == epochDay) save.interstitialsToday else 0,
        )
    }

    suspend fun levelCleared() {
        store.updateData {
            it.copy(
                levelsSinceInterstitial = it.levelsSinceInterstitial + 1,
                lifetimeLevelsCleared = it.lifetimeLevelsCleared + 1,
            )
        }
    }

    suspend fun adShown(epochDay: Long) {
        store.updateData { save ->
            val todaysCount = if (save.interstitialEpochDay == epochDay) save.interstitialsToday else 0
            save.copy(
                levelsSinceInterstitial = 0,
                interstitialsToday = todaysCount + 1,
                interstitialEpochDay = epochDay,
            )
        }
    }
}
