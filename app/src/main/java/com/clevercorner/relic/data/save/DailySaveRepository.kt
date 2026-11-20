package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Reads and writes Daily Dig sessions and records.
 *
 * A focused adapter over the shared save store rather than more methods on
 * the already-large `SaveRepository` (section 21). Every write is one
 * `DataStore.updateData`, which is atomic and serialised -- so completion
 * (drop the session, add the record) cannot half-happen.
 *
 * Deliberately has no coin or plot method: the daily loop pays out
 * nothing but the discovery itself.
 */
class DailySaveRepository(private val store: DataStore<GameSaveDto>) {

    val daily: Flow<DailySaveDto> = store.data.map { it.daily }

    /**
     * Stamps the day this install started, once. Called at app start so the
     * date is the day the player *joined*, not the day they first opened
     * Daily Dig.
     *
     * A save from before this field existed has no stamp, and the join day
     * of those players is unknowable; the earliest dig on record is the best
     * evidence there is, falling back to [today] when there is none.
     */
    suspend fun ensureJoined(today: Long) {
        store.updateData { save ->
            if (save.daily.joinedEpochDay >= 0) return@updateData save
            val earliest = save.daily.records.minOfOrNull { it.scheduledEpochDay }
            save.copy(daily = save.daily.copy(joinedEpochDay = minOf(today, earliest ?: today)))
        }
    }

    suspend fun saveSession(key: String, session: DailySessionDto) {
        store.updateData { save ->
            save.copy(daily = save.daily.copy(sessions = save.daily.sessions + (key to session)))
        }
    }

    /** Drops one unfinished dig, and only that one. */
    suspend fun discardSession(key: String) {
        store.updateData { save ->
            save.copy(daily = save.daily.copy(sessions = save.daily.sessions - key))
        }
    }

    /**
     * Completes a dig atomically and idempotently: a second call for the same
     * date and challenge version records nothing new. Returns once durable,
     * which is what lets the caller say "recorded" truthfully.
     */
    suspend fun complete(key: String, record: DailyRecordDto) {
        store.updateData { save ->
            val alreadyRecorded = save.daily.records.any {
                it.challengeId == record.challengeId &&
                    it.contentVersion == record.contentVersion &&
                    it.scheduledEpochDay == record.scheduledEpochDay
            }
            save.copy(
                daily = save.daily.copy(
                    sessions = save.daily.sessions - key,
                    records = if (alreadyRecorded) save.daily.records else listOf(record) + save.daily.records,
                ),
            )
        }
    }
}
