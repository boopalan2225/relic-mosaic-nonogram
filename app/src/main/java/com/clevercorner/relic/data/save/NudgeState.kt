package com.clevercorner.relic.data.save

import kotlinx.serialization.Serializable

/**
 * Everything remembered for local reminders: enough to be polite, nothing
 * about what the player did inside the game (that is read fresh from the
 * rest of the save when a reminder is considered).
 *
 * Timestamps are wall-clock milliseconds. Unlike the ad-free deadline there
 * is nothing to cheat here: winding the clock only changes when a reminder
 * is shown to the person who wound it.
 */
@Serializable
data class NudgeState(
    /** The player's switch. On by default; the system permission is a separate gate. */
    val enabled: Boolean = true,
    /** The last time the app was entered or left. Zero means never. */
    val lastActiveMillis: Long = 0,
    /** When the last reminder was shown. Zero means never. */
    val lastNudgeMillis: Long = 0,
    /** The highest comeback rung spoken for this absence; reset by returning. */
    val lapseRungsSent: Int = 0,
    /** Reminders ever shown. Only used to rotate the wording so it never repeats back to back. */
    val nudgesSent: Int = 0,
    /** The notification permission has been asked for on the player's own time, once. */
    val permissionAsked: Boolean = false,
    /**
     * What the system last said about notifications: `null` until the app has
     * looked once. It exists to tell a *grant* (refused, then allowed) from a
     * phone that was simply always allowed -- see
     * [NudgeRepository.observeNotificationsAllowed].
     */
    val notificationsAllowed: Boolean? = null,
)
