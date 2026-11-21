package com.clevercorner.relic.review

import com.clevercorner.relic.data.save.ReviewState

/**
 * Decides *when* to ask for a store review -- never *who* to ask.
 *
 * Play's In-App Review guidelines forbid screening players by sentiment ("do
 * you like the game?", then sending only the happy ones to the store). The
 * only lever left is timing: catch people mid-win, never mid-struggle. So the
 * rule is "a run of good levels, and nothing frustrating since".
 *
 * Pure Kotlin on purpose. The rules are the part worth testing; showing an
 * Android sheet is not.
 */
object ReviewPolicy {

    /** A player on a roll is enjoying themselves; that is the whole signal. */
    const val STREAK_REQUIRED = 3

    /** Nobody can judge a game they have played for four minutes. */
    const val MIN_LEVELS_CLEARED = 5

    /** A "no thanks" has to buy real quiet, measured in levels played. */
    const val LEVELS_BETWEEN_ASKS = 30

    /** Asked three times and ignored three times means the answer is no. */
    const val MAX_ASKS = 3

    /**
     * Hearts that must be left for a win to count as a happy one: at most one
     * slip. A win on the last heart is a relief, not a good mood.
     */
    const val MIN_HEARTS_FOR_HAPPY_WIN = 2

    /**
     * Whether a finished level was a pleasant one. Running out of hearts or
     * restarting at any point taints it, even if the player then won -- they
     * were frustrated on the way, and that is what they will remember.
     */
    fun isHappyWin(heartsLeft: Int, struggled: Boolean): Boolean =
        !struggled && heartsLeft >= MIN_HEARTS_FOR_HAPPY_WIN

    /** A happy win extends the streak. */
    fun afterHappyWin(state: ReviewState): ReviewState = state.copy(
        winStreak = state.winStreak + 1,
        levelsCleared = state.levelsCleared + 1,
    )

    /** A level finished the hard way still counts as played, but ends the run. */
    fun afterRoughWin(state: ReviewState): ReviewState = state.copy(
        winStreak = 0,
        levelsCleared = state.levelsCleared + 1,
    )

    /** Out of hearts, a restart, or walking away from a level: the run is over. */
    fun afterFrustration(state: ReviewState): ReviewState = state.copy(winStreak = 0)

    /** True when the player has just had a good run and the quota allows an ask. */
    fun shouldAsk(state: ReviewState): Boolean {
        if (state.timesAsked >= MAX_ASKS) return false
        if (state.winStreak < STREAK_REQUIRED) return false
        if (state.levelsCleared < MIN_LEVELS_CLEARED) return false

        val firstAsk = state.timesAsked == 0
        return firstAsk || state.levelsCleared - state.levelsAtLastAsk >= LEVELS_BETWEEN_ASKS
    }

    /**
     * Records that we asked. The streak resets too: the next ask must be
     * earned with a fresh run, not the tail of the one already cashed in.
     */
    fun afterAsk(state: ReviewState): ReviewState = state.copy(
        timesAsked = state.timesAsked + 1,
        levelsAtLastAsk = state.levelsCleared,
        winStreak = 0,
    )
}
