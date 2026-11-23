package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Reads and writes [NudgeState] in the shared save store.
 *
 * A focused adapter, like `ReviewRepository`. Each write is one atomic
 * `updateData`, so a reminder being recorded as sent cannot half-happen.
 */
class NudgeRepository(private val store: DataStore<GameSaveDto>) {

    val state: Flow<NudgeState> = store.data.map { it.nudges }

    /** The player is here (or just left). Whatever absence there was is over. */
    suspend fun recordActivity(nowMillis: Long) = update {
        it.copy(lastActiveMillis = nowMillis, lapseRungsSent = 0)
    }

    /** A reminder was shown. [lapseRung] is the comeback rung it spent, or 0 for none. */
    suspend fun recordSent(nowMillis: Long, lapseRung: Int) = update {
        it.copy(
            lastNudgeMillis = nowMillis,
            lapseRungsSent = maxOf(it.lapseRungsSent, lapseRung),
            nudgesSent = it.nudgesSent + 1,
        )
    }

    suspend fun setEnabled(enabled: Boolean) = update { it.copy(enabled = enabled) }

    suspend fun markPermissionAsked() = update { it.copy(permissionAsked = true) }

    /**
     * Records what the system now says about notifications, and treats a
     * move from refused to allowed as the player saying yes to reminders.
     *
     * Reminders are on by default, but a switch that was off -- because the
     * permission was refused, or the player turned it off meanwhile -- must
     * not stay off after they have *granted* the permission: that is the
     * clearest yes there is. Only the move is a grant. The first time the app
     * looks, [NudgeState.notificationsAllowed] is `null`, and that is just a
     * baseline, so an existing player's own choice is never overridden by an
     * update that merely started watching. Once granted, switching reminders
     * off sticks until the permission is revoked and granted again.
     */
    suspend fun observeNotificationsAllowed(allowed: Boolean) = update { state ->
        val granted = allowed && state.notificationsAllowed == false
        state.copy(notificationsAllowed = allowed, enabled = state.enabled || granted)
    }

    private suspend fun update(transform: (NudgeState) -> NudgeState) {
        store.updateData { save -> save.copy(nudges = transform(save.nudges)) }
    }
}
