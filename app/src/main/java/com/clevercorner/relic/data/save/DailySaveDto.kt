package com.clevercorner.relic.data.save

import kotlinx.serialization.Serializable

/**
 * Daily Dig save shape. Wire format only; see `DailySaveRepository`.
 *
 * Kept apart from the expedition and economy fields on purpose: completing a
 * daily dig awards no coins and restores no plot. Its streak is not stored
 * either -- it is derived from [records] (see `dailyStreak`).
 */
@Serializable
data class DailySaveDto(
    /** Unfinished digs, keyed by [dailySessionKey]. Several may coexist. */
    val sessions: Map<String, DailySessionDto> = emptyMap(),
    /** Completed digs, newest first. */
    val records: List<DailyRecordDto> = emptyList(),
    /**
     * The game-day (`LocalDate.toEpochDay()`) this install started, where the
     * calendar begins. -1 until stamped; see `DailySaveRepository.ensureJoined`.
     */
    val joinedEpochDay: Long = -1,
)

/**
 * One unfinished dig. Pinned to the scheduled date and the exact content
 * version it was started against, so a clock or bank change can never
 * reinterpret these marks against a different answer.
 */
@Serializable
data class DailySessionDto(
    val challengeId: String,
    val contentVersion: Int,
    val scheduledEpochDay: Long,
    /** `PuzzleMarks.encode()`. */
    val marks: String,
    /** One `'1'`/`'0'` per cell: whether it still holds an authored sketch mark. */
    val sketch: String,
    val openRegions: List<String> = emptyList(),
    /** `FILL` or `CROSS`, restored on resume. */
    val paintMode: String = "FILL",
    val hintsUsed: Int = 0,
    /** Hints earned by ad. Additive: an older save reads as zero. */
    val hintsGranted: Int = 0,
    /** Corrupted Tablet: the line the player correctly flagged, as `ROW:3` or `COLUMN:0`. Additive. */
    val flaggedLine: String? = null,
    /** Corrupted Tablet: whether the "totals disagree" hint was spent. Additive. */
    val totalsRevealed: Boolean = false,
    val startedAtMillis: Long = 0,
)

/**
 * A completed dig. Carries its own copy of everything the calendar shows, so
 * the record still reads correctly after the bank rotates or is re-authored.
 */
@Serializable
data class DailyRecordDto(
    val challengeId: String,
    val contentVersion: Int,
    val scheduledEpochDay: Long,
    val completedAtMillis: Long,
    /** `ChallengeKind` name. */
    val kind: String,
    val title: String,
    val completionNote: String,
    val subject: String,
    val artId: String,
    /** Normalised `[left, top, right, bottom]`. */
    val crop: List<Float>,
    val hintsUsed: Int = 0,
)

/** One unfinished dig per scheduled date and exact challenge version. */
fun dailySessionKey(scheduledEpochDay: Long, challengeId: String, version: Int): String =
    "$scheduledEpochDay:$challengeId@$version"
