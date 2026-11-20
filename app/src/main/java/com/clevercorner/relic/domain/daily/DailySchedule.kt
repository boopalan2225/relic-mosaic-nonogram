package com.clevercorner.relic.domain.daily

/**
 * One stretch of the calendar: from [startEpochDay], day N gets
 * `challengeIds[N mod size]`.
 */
data class ScheduleEpoch(val startEpochDay: Long, val challengeIds: List<String>) {
    init {
        require(challengeIds.isNotEmpty()) { "A schedule epoch needs at least one challenge" }
    }
}

/**
 * Which challenge belongs to which local date.
 *
 * Explicit epochs instead of `epochDay mod bankSize` (section 12): growing
 * the bank must not reshuffle the past. A bank update appends an epoch that
 * starts in the future, so every date already handed out keeps its dig.
 * Dates before the first epoch fall back to that epoch's rotation, which is
 * stable and only ever reached by a device clock set into the past.
 */
class DailySchedule(epochs: List<ScheduleEpoch>) {
    private val epochs = epochs.sortedBy { it.startEpochDay }

    init {
        require(this.epochs.isNotEmpty()) { "A schedule needs at least one epoch" }
    }

    fun challengeIdFor(epochDay: Long): String {
        val epoch = epochs.lastOrNull { it.startEpochDay <= epochDay } ?: epochs.first()
        val offset = (epochDay - epoch.startEpochDay).mod(epoch.challengeIds.size.toLong())
        return epoch.challengeIds[offset.toInt()]
    }

    val referencedIds: Set<String> get() = epochs.flatMap { it.challengeIds }.toSet()
}

/** Everything the Daily Dig needs from content, validated as a whole at load. */
class DailyBank(
    /** Every authored challenge, in bank order. Only tooling needs the whole list. */
    val challenges: List<DailyChallenge>,
    val schedule: DailySchedule,
) {
    private val byId: Map<String, DailyChallenge> = challenges.associateBy { it.id }

    init {
        require(byId.size == challenges.size) { "Daily bank repeats a challenge id" }
        val missing = schedule.referencedIds - byId.keys
        require(missing.isEmpty()) { "Daily schedule references unknown challenges $missing" }
    }

    fun challenge(id: String): DailyChallenge? = byId[id]

    fun challengeFor(epochDay: Long): DailyChallenge =
        byId.getValue(schedule.challengeIdFor(epochDay))
}
