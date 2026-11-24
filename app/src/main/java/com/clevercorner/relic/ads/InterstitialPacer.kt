package com.clevercorner.relic.ads

import android.os.SystemClock
import com.clevercorner.relic.data.save.InterstitialRepository
import com.clevercorner.relic.domain.model.todayEpochDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Counts finished levels and answers "is a between-levels ad due?".
 *
 * The rules live in [InterstitialPolicy]; this is the bookkeeping around
 * them. The level count is persisted, the time of the last full-screen ad
 * deliberately is not: a fresh launch starts with no breather owed, which is
 * what a player returning after hours would expect.
 *
 * Both ad formats report here ([fullScreenAdShown]) so the breather covers
 * a rewarded ad as well as an interstitial.
 *
 * The daily cap and the new-player grace period both live in the save,
 * because both have to survive a relaunch -- otherwise force-stopping the
 * app would be a way to reset the cap, and a new player would be "new"
 * again on every cold start.
 */
class InterstitialPacer(
    private val repository: InterstitialRepository,
    private val scope: CoroutineScope,
    private val adsEnabled: () -> Boolean,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    /** The game-day the daily cap counts against. Injected so it can be moved in tests. */
    private val today: () -> Long = ::todayEpochDay,
) {
    @Volatile
    private var lastFullScreenAdAt: Long? = null

    /**
     * A level or dig was finished. Fire-and-forget: play never waits on a
     * disk write for an ad.
     *
     * Not counted while ads are off, so switching them back on starts a fresh
     * run of four rather than showing an ad at the very next level.
     */
    fun onLevelCleared() {
        if (!adsEnabled()) return
        scope.launch { repository.levelCleared() }
    }

    /** Any full-screen ad just went up. Starts the breather. */
    fun fullScreenAdShown() {
        lastFullScreenAdAt = clock()
    }

    /** A between-levels ad went up: start the breather and the next four-level run. */
    fun interstitialShown() {
        fullScreenAdShown()
        scope.launch { repository.adShown(today()) }
    }

    suspend fun isDue(): Boolean {
        val since = lastFullScreenAdAt?.let { clock() - it }
        val counters = repository.counters(today())
        return InterstitialPolicy.isDue(
            levelsSinceAd = counters.levelsSinceAd,
            msSinceFullScreenAd = since,
            lifetimeLevelsCleared = counters.lifetimeLevelsCleared,
            shownToday = counters.shownToday,
        )
    }
}
