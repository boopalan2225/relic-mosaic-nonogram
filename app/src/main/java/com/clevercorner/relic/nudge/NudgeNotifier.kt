package com.clevercorner.relic.nudge

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.clevercorner.relic.MainActivity
import com.clevercorner.relic.R
import java.util.concurrent.TimeUnit

/**
 * Shows and withdraws the one reminder notification.
 *
 * One channel and one notification id, deliberately: a new reminder
 * *replaces* an unread old one, so the shade never holds a pile of them, and
 * the player can mute the lot from system settings in one switch.
 */
internal class NudgeNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /**
     * Whether a notification posted now would be seen: the Android 13
     * permission *and* the app-wide switch in system settings, both of which
     * this one call folds together.
     */
    fun canPost(): Boolean = manager.areNotificationsEnabled()

    /** Returns `false` when the system would have swallowed it, so nothing is logged as sent. */
    @SuppressLint("MissingPermission") // Guarded by canPost(), which covers POST_NOTIFICATIONS.
    fun post(title: String, body: String): Boolean {
        if (!canPost()) return false
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_relic)
            .setColor(context.getColor(R.color.nudge_accent))
            .setContentTitle(title)
            .setContentText(body)
            // Not truncated to one line: the whole point is that it gets read.
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openGame())
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            // A reminder that is a day old is no longer a reminder.
            .setTimeoutAfter(TimeUnit.HOURS.toMillis(TimeoutHours))
            .setOnlyAlertOnce(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    /** The player is back; whatever we said is now stale. */
    fun dismiss() = manager.cancel(NOTIFICATION_ID)

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.nudge_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.nudge_channel_description) }
        // Creating an existing channel is a no-op, so no "have I?" bookkeeping.
        manager.createNotificationChannel(channel)
    }

    private fun openGame(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val CHANNEL_ID = "dig_reminders"
        const val NOTIFICATION_ID = 4001
        const val TimeoutHours = 20L
    }
}
