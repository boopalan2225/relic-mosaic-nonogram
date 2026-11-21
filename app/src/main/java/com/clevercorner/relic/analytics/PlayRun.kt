package com.clevercorner.relic.analytics

import android.os.SystemClock
import com.clevercorner.relic.ads.InterstitialPacer
import com.clevercorner.relic.review.ReviewPolicy
import com.clevercorner.relic.review.ReviewPrompter
import kotlin.math.roundToInt

/**
 * Records one play-through of one puzzle, from first look to finish or exit.
 *
 * Both boards -- an expedition plot and a Daily Dig -- feed this the same
 * handful of facts, which gives two things nobody else has to rebuild:
 *
 *  1. **The funnel.** `puzzle_start` against `puzzle_complete` and
 *     `puzzle_abandon`, split by mode, is the answer to "are they finishing
 *     levels?", with `puzzle_out_of_lives` and `lives_refilled` showing
 *     where, and what happened next.
 *  2. **The mood.** A run that hit zero hearts, was restarted, or was walked
 *     away from is a *struggle*, and the review prompt must never fire on
 *     the back of one. Deciding that here keeps the board code free of
 *     review rules.
 *
 * Not thread-safe, and does not need to be: it lives inside one view model
 * and is driven from the main thread. [elapsedSec] is wall time since the
 * puzzle opened, so it includes time the app spent in the background; read
 * it as "how long this took to come back and finish", not play time.
 *
 * Nothing is reported for developer-tool previews: the callers simply never
 * start a run for them.
 */
class PlayRun(
    private val mode: PlayMode,
    private val analytics: AnalyticsTracker,
    private val reviews: ReviewPrompter,
    private val interstitials: InterstitialPacer,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private var run: Map<String, Any> = emptyMap()
    private var startedAt = 0L
    private var active = false

    private var mistakes = 0
    private var hintsUsed = 0
    private var struggled = false

    /**
     * A puzzle is now on screen. A board that can switch puzzles in place
     * (the Daily Dig's "other digs") must [abandon] the old one first.
     *
     * @param identity which puzzle this is (expedition and plot, or the
     *   challenge id and kind). The mode is added here.
     */
    fun start(identity: Map<String, Any>, resumed: Boolean, progress: Float) {
        run = identity + (Params.MODE to mode.reportingName)
        startedAt = clock()
        active = true
        mistakes = 0
        hintsUsed = 0
        struggled = false
        analytics.log(Events.puzzleStart(run, resumed, progress.asPercent()))
    }

    /** A wrong mark cost a heart. Zero hearts left is the player's worst moment. */
    fun mistake(heartsLeft: Int, progress: Float) {
        if (!active) return
        mistakes++
        analytics.log(Events.puzzleMistake(run, heartsLeft))
        if (heartsLeft <= 0) {
            analytics.log(Events.puzzleOutOfLives(run, elapsedSec(), progress.asPercent()))
            frustrated()
        }
    }

    fun hintUsed(hintsLeft: Int) {
        if (!active) return
        hintsUsed++
        analytics.log(Events.hintUsed(run, hintsLeft))
    }

    /** Hearts came back, by ad or for free. Does *not* undo the struggle. */
    fun livesRefilled() {
        if (active) analytics.log(Events.livesRefilled(run))
    }

    fun hintGranted() {
        if (active) analytics.log(Events.hintGranted(run))
    }

    /** The board was wiped. Starting over is a verdict on the last attempt. */
    fun restarted(progress: Float) {
        if (!active) return
        analytics.log(Events.puzzleRestart(run, progress.asPercent()))
        frustrated()
    }

    /** @param extras facts only the caller knows, e.g. whether this was today's featured plot. */
    fun completed(heartsLeft: Int, extras: Map<String, Any> = emptyMap()) {
        if (!active) return
        active = false
        val happy = ReviewPolicy.isHappyWin(heartsLeft, struggled)
        analytics.log(Events.puzzleComplete(run + extras, elapsedSec(), mistakes, heartsLeft, hintsUsed, happy))
        reviews.onFinished(happy)
        interstitials.onLevelCleared()
    }

    /**
     * The player left without finishing. Call when the screen is being
     * destroyed for good; a no-op after [completed] or before [start].
     *
     * A process killed outright never gets here, so abandonment is a floor,
     * not a census.
     */
    fun abandon(progress: Float) {
        if (!active) return
        active = false
        analytics.log(Events.puzzleAbandon(run, elapsedSec(), progress.asPercent(), mistakes, hintsUsed, struggled))
        reviews.onFrustrated()
    }

    private fun frustrated() {
        struggled = true
        reviews.onFrustrated()
    }

    private fun Float.asPercent(): Int = (this * PERCENT).roundToInt().coerceIn(0, PERCENT)

    private fun elapsedSec(): Long = (clock() - startedAt) / MILLIS_PER_SECOND

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
        const val PERCENT = 100
    }
}
