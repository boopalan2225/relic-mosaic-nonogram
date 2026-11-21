package com.clevercorner.relic.ads

/**
 * When a between-levels ad may be shown. Pure, so the numbers are the whole
 * conversation and can be argued with in one place.
 *
 * The brief was "not too many, not too few". Two knobs give exactly that:
 *
 *  - **Every [LEVELS_BETWEEN_ADS]th level** is the rhythm. At two or three
 *    minutes a level that is an ad roughly every ten minutes of play.
 *  - **A [MIN_GAP_MS] breather** is the safety net. The rhythm alone cannot
 *    stop an ad landing right after a rewarded one the player just chose to
 *    watch, or a fast player clearing four trivial levels in a minute.
 *
 * A level that is due but blocked by the breather is not forgotten: the
 * counter keeps climbing, so the ad lands at the next natural break.
 */
object InterstitialPolicy {

    /** Finished levels (expedition plots and Daily Digs alike) per ad. */
    const val LEVELS_BETWEEN_ADS = 4

    /** The least time between any two full-screen ads, rewarded ones included. */
    const val MIN_GAP_MS = 120_000L

    /**
     * @param levelsSinceAd levels finished since the last between-levels ad.
     * @param msSinceFullScreenAd time since *any* full-screen ad went up, or
     *   null when none has been shown this launch.
     */
    fun isDue(levelsSinceAd: Int, msSinceFullScreenAd: Long?): Boolean =
        levelsSinceAd >= LEVELS_BETWEEN_ADS &&
            (msSinceFullScreenAd == null || msSinceFullScreenAd >= MIN_GAP_MS)
}
