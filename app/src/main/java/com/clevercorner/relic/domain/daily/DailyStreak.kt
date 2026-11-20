package com.clevercorner.relic.domain.daily

/**
 * Consecutive-day runs of completed Daily Digs.
 *
 * [current] is the run that is still alive: it ends today, or yesterday if
 * today's dig is not done *yet* -- a streak does not die at 00:01, it dies
 * when a whole day passes with nothing finished. [best] is the longest run
 * ever, alive or not.
 *
 * Derived from the completed days rather than stored. The records are
 * already the source of truth for the calendar, so a second counter beside
 * them could only ever disagree with it.
 */
data class DailyStreak(val current: Int, val best: Int)

/** [completedDays] are `LocalDate.toEpochDay()` values; [today] is the same unit. */
fun dailyStreak(completedDays: Set<Long>, today: Long): DailyStreak {
    if (completedDays.isEmpty()) return DailyStreak(current = 0, best = 0)

    var best = 0
    var run = 0
    var previous: Long? = null
    for (day in completedDays.sorted()) {
        run = if (previous == day - 1) run + 1 else 1
        best = maxOf(best, run)
        previous = day
    }

    val alive = if (today in completedDays) today else today - 1
    var current = 0
    var day = alive
    while (day in completedDays) {
        current++
        day--
    }
    return DailyStreak(current, best)
}
