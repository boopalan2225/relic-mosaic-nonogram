package com.clevercorner.relic.nudge

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/**
 * The one pending alarm that wakes the app to *consider* a reminder.
 *
 * Inexact on purpose. An exact alarm needs a special permission that Play
 * restricts to clocks and calendars, and a reminder that arrives a little
 * late is still a reminder. `setAndAllowWhileIdle` still fires in Doze, which
 * is where a phone spends most of the hours this runs in.
 *
 * Only one alarm ever exists: the pending intent is the same every time, so
 * scheduling replaces and cancelling cancels.
 */
internal class NudgeScheduler(private val context: Context) {

    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun scheduleAt(time: ZonedDateTime) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.toInstant().toEpochMilli(), pending())
    }

    fun cancel() = alarms.cancel(pending())

    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, NudgeReceiver::class.java).setAction(NudgeReceiver.ACTION_CONSIDER),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
