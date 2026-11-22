package com.clevercorner.relic.domain.nudge

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** What a reminder is about. The words live in resources; see `NudgeCopy`. */
enum class NudgeKind {
    /** A daily-dig streak worth keeping is about to lapse. */
    STREAK_SAVER,

    /** The current expedition is nearly finished: a cliffhanger. */
    ALMOST_THERE,

    /** The current expedition is under way: come and restore the next plot. */
    UNFINISHED_DIG,

    /** The player has never restored a plot. */
    FRESH_START,

    /** A few days away: the dig site is gathering dust. */
    DUSTY,

    /** A week away, and the last word. After this the app stays quiet. */
    FAREWELL,
}

/** The expedition a reminder can name. */
data class ExpeditionFacts(val title: String, val restored: Int, val total: Int) {
    val remaining: Int get() = total - restored
}

/** Everything [NudgePolicy.decide] looks at, gathered by the caller. No Android in here. */
data class NudgeFacts(
    val now: ZonedDateTime,
    /** When the player last left or entered the app. `null` if never. */
    val lastActive: ZonedDateTime?,
    val lastNudge: ZonedDateTime?,
    /** The highest comeback rung already spoken for this absence. */
    val lapseRungsSent: Int,
    /** The daily-dig streak still alive right now. */
    val streak: Int,
    val dailyDoneToday: Boolean,
    /** The unfinished expedition the player is on, if any. */
    val expedition: ExpeditionFacts?,
    /** Plots restored across everything, so a veteran is never told "your first relic awaits". */
    val plotsRestored: Int,
)

/** [lapseRung] is the comeback rung this spends, or 0 for a streak saver, which spends none. */
data class NudgeDecision(val kind: NudgeKind, val lapseRung: Int = 0)

/**
 * When to nudge, and when to keep our mouth shut.
 *
 * Quiet is the default. Every rule below only ever says *no*; a nudge is what
 * is left when nothing objects:
 *
 *  - never outside daytime, however late the system delivers the alarm;
 *  - never within hours of the player leaving: they are not gone yet;
 *  - never twice in a day;
 *  - a comeback ladder with exactly [LadderDays].size rungs per absence, then
 *    silence until the player returns and the ladder resets;
 *  - the one exception to "an absence" is the streak saver, and it exists only
 *    for someone with something to lose.
 *
 * Pure functions of their arguments, so the rules can be read, and later
 * tested, without a phone.
 */
object NudgePolicy {

    /** Whole days away at which each comeback rung opens. Three rungs: a nudge, a nudge, goodbye. */
    val LadderDays = listOf(1, 3, 7)

    private val EarliestDelivery = LocalTime.of(9, 0)
    private val LatestDelivery = LocalTime.of(21, 30)

    /** The habit time is the hour they last played, pulled into sensible waking hours. */
    private val EarliestHabit = LocalTime.of(10, 0)
    private val LatestHabit = LocalTime.of(20, 0)

    private val RecentlyActive = Duration.ofHours(4)
    private val MinGap = Duration.ofHours(20)

    private const val MinStreakWorthSaving = 2
    private const val AlmostThereFraction = 0.7f

    /** The comeback ladder is spent: nothing more to say until the player is back. */
    fun isExhausted(lapseRungsSent: Int): Boolean = lapseRungsSent >= LadderDays.size

    fun decide(facts: NudgeFacts): NudgeDecision? {
        val lastActive = facts.lastActive ?: return null
        val now = facts.now
        if (now.toLocalTime() !in EarliestDelivery..LatestDelivery) return null
        if (Duration.between(lastActive, now) < RecentlyActive) return null
        if (facts.lastNudge != null && Duration.between(facts.lastNudge, now) < MinGap) return null

        if (facts.streak >= MinStreakWorthSaving && !facts.dailyDoneToday) {
            return NudgeDecision(NudgeKind.STREAK_SAVER)
        }

        val daysAway = ChronoUnit.DAYS.between(lastActive.toLocalDate(), now.toLocalDate())
        val rung = LadderDays.count { daysAway >= it }
        // Skipped rungs (the phone was off for ten days) are spent, not queued:
        // one message, never a burst.
        if (rung <= facts.lapseRungsSent) return null
        return NudgeDecision(kindForRung(rung, facts), rung)
    }

    private fun kindForRung(rung: Int, facts: NudgeFacts): NudgeKind = when (rung) {
        1 -> opener(facts)
        2 -> NudgeKind.DUSTY
        else -> NudgeKind.FAREWELL
    }

    private fun opener(facts: NudgeFacts): NudgeKind {
        val expedition = facts.expedition
        return when {
            facts.plotsRestored == 0 -> NudgeKind.FRESH_START
            expedition == null -> NudgeKind.DUSTY
            expedition.remaining > 0 &&
                expedition.restored.toFloat() / expedition.total >= AlmostThereFraction -> NudgeKind.ALMOST_THERE
            else -> NudgeKind.UNFINISHED_DIG
        }
    }

    /**
     * The next moment worth waking up for: the player's own habit time, the
     * next time it comes round after [now].
     *
     * A reminder at the hour someone actually plays is a reminder; at a
     * random hour it is an interruption.
     */
    fun nextCheck(lastActive: ZonedDateTime, now: ZonedDateTime): ZonedDateTime {
        val habit = lastActive.toLocalTime()
            .coerceIn(EarliestHabit, LatestHabit)
            .truncatedTo(ChronoUnit.MINUTES)
        val today = now.with(habit)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }
}
