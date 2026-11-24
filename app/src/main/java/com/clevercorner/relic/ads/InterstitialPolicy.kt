package com.clevercorner.relic.ads

/**
 * When a between-levels ad may be shown. Pure, so the numbers are the whole
 * conversation and can be argued with in one place.
 *
 * The brief was "not too many, not too few". Four knobs give exactly that,
 * and each one exists because the others cannot do its job:
 *
 *  - **Every [LEVELS_BETWEEN_ADS]th level** is the rhythm. At two or three
 *    minutes a level that is an ad roughly every ten minutes of play.
 *  - **A [MIN_GAP_MS] breather** is the safety net. The rhythm alone cannot
 *    stop an ad landing right after a rewarded one the player just chose to
 *    watch, or a fast player clearing four trivial levels in a minute.
 *  - **A [GRACE_LEVELS] honeymoon.** No interstitial at all until a player
 *    has finished a few levels. The first session is the one that decides
 *    whether they come back, and an ad dropped into it costs far more in
 *    retention than the impression earns. This is the single highest-value
 *    rule here and it is the one most games get wrong.
 *  - **A [DAILY_CAP].** Protects the marathon player, who is also the most
 *    valuable one. Past a certain count the impressions are worth less and
 *    less while the annoyance keeps compounding; capping turns a player who
 *    would have uninstalled into one who comes back tomorrow.
 *
 * A level that is due but blocked by any of these is not forgotten: the
 * counter keeps climbing, so the ad lands at the next natural break.
 */
object InterstitialPolicy {

    /** Finished levels (expedition plots and Daily Digs alike) per ad. */
    const val LEVELS_BETWEEN_ADS = 4

    /** The least time between any two full-screen ads, rewarded ones included. */
    const val MIN_GAP_MS = 120_000L

    /** Levels a new player finishes before the first between-levels ad exists. */
    const val GRACE_LEVELS = 6

    /** The most between-levels ads one player sees in one game-day. */
    const val DAILY_CAP = 8

    /**
     * @param levelsSinceAd levels finished since the last between-levels ad.
     * @param msSinceFullScreenAd time since *any* full-screen ad went up, or
     *   null when none has been shown this launch.
     * @param lifetimeLevelsCleared levels this install has ever finished.
     * @param shownToday between-levels ads already shown this game-day.
     */
    fun isDue(
        levelsSinceAd: Int,
        msSinceFullScreenAd: Long?,
        lifetimeLevelsCleared: Int,
        shownToday: Int,
    ): Boolean = when {
        lifetimeLevelsCleared < GRACE_LEVELS -> false
        shownToday >= DAILY_CAP -> false
        levelsSinceAd < LEVELS_BETWEEN_ADS -> false
        msSinceFullScreenAd != null && msSinceFullScreenAd < MIN_GAP_MS -> false
        else -> true
    }
}
