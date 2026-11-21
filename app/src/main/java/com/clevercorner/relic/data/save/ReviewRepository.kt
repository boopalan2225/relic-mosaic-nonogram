package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore

/**
 * Reads and writes [ReviewState] in the shared save store.
 *
 * A focused adapter, like `DailySaveRepository`, rather than more methods on
 * the already-large `SaveRepository`. One method, because every change the
 * review feature makes is "read the state, decide, write it back" and that
 * must be one atomic `updateData`.
 */
class ReviewRepository(private val store: DataStore<GameSaveDto>) {

    /**
     * Applies [transform] to the stored state, atomically.
     *
     * [transform] must be pure: DataStore is free to run it again.
     */
    suspend fun update(transform: (ReviewState) -> ReviewState) {
        store.updateData { save -> save.copy(review = transform(save.review)) }
    }
}
