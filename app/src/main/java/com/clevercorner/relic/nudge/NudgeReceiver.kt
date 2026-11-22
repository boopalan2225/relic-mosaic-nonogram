package com.clevercorner.relic.nudge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.clevercorner.relic.RelicApplication
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Where the system lands when it is time to consider a reminder, and when it
 * has forgotten that it was ever going to.
 *
 * Alarms are wiped by a reboot and by an app update, so both of those
 * re-arm the next one. Everything else is [NudgeCoordinator]'s business.
 *
 * Not exported: only this app's own alarm and the system's two lifecycle
 * broadcasts can reach it.
 */
class NudgeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as RelicApplication).container
        val coordinator = container.nudges
        // Without this the process may be frozen the moment onReceive returns,
        // mid-read of the save. A broadcast gets about ten seconds.
        val pending = goAsync()
        container.background.launch {
            try {
                withTimeoutOrNull(BudgetMillis) {
                    when (intent.action) {
                        ACTION_CONSIDER -> coordinator.onAlarm()
                        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> coordinator.scheduleNext()
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONSIDER = "com.clevercorner.relic.nudge.CONSIDER"
        private const val BudgetMillis = 8_000L
    }
}
