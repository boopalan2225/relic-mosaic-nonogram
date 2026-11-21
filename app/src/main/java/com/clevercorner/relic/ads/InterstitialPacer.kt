package com.clevercorner.relic.ads

import android.os.SystemClock
import com.clevercorner.relic.data.save.InterstitialRepository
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
 */
class InterstitialPacer(
    private val repository: InterstitialRepository,
    private val scope: CoroutineScope,
    private val adsEnabled: () -> Boolean,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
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
        scope.launch { repository.adShown() }
    }

    suspend fun isDue(): Boolean {
        val since = lastFullScreenAdAt?.let { clock() - it }
        return InterstitialPolicy.isDue(repository.levelsSinceAd(), since)
    }
}
