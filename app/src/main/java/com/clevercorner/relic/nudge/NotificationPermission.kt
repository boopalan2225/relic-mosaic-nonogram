package com.clevercorner.relic.nudge

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

/** Before Android 13 notifications need no permission, so there is nothing to ask. */
private val NeedsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Let Home finish drawing and the player take a breath before a system dialog. */
private const val AskDelayMillis = 2_500L

/**
 * Asks for the notification permission, once, when the app opens for a player
 * who has already restored a plot.
 *
 * Not at first launch (they have no reason to say yes yet), and not the moment
 * a plot is finished (the celebration and the review sheet are already
 * competing for that moment). A later session is the one where "want a nudge
 * when you are away?" is a fair question. The ask is recorded *before* the
 * dialog, so a player who dismisses it is never asked again out of the blue;
 * the Settings switch is where they can change their mind.
 */
@Composable
fun ReminderPermissionEffect(reminders: NudgeCoordinator) {
    if (!NeedsRuntimePermission) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // A yes switches reminders on; see NudgeRepository.observeNotificationsAllowed.
        reminders.syncNotificationPermission()
    }
    LaunchedEffect(Unit) {
        delay(AskDelayMillis)
        if (reminders.shouldAskForPermission()) {
            reminders.markPermissionAsked()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** What the Settings switch shows and does. */
class RemindersToggle(
    val checked: Boolean,
    /** The player wants reminders but the system is blocking them: say so. */
    val blockedBySystem: Boolean,
    val onChange: (Boolean) -> Unit,
)

/**
 * The Settings switch for reminders.
 *
 * It shows what is *true*, not what was asked for: on only when the player has
 * it on **and** the system will deliver. Turning it on when the system is
 * blocking asks for the permission, and if that goes nowhere (denied for
 * good, or blocked in system settings) takes the player to the settings
 * page that can fix it, rather than flipping a switch that does nothing.
 */
@Composable
fun rememberRemindersToggle(
    reminders: NudgeCoordinator,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
): RemindersToggle {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(reminders.notificationsAllowed()) }
    // The player may come back from system settings having changed it.
    LifecycleResumeEffect(Unit) {
        allowed = reminders.notificationsAllowed()
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = reminders.notificationsAllowed()
        reminders.syncNotificationPermission()
        if (!allowed) context.openNotificationSettings()
    }
    return RemindersToggle(
        checked = enabled && allowed,
        blockedBySystem = enabled && !allowed,
        onChange = { on ->
            onEnabledChange(on)
            if (on && !allowed) {
                if (NeedsRuntimePermission) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.openNotificationSettings()
                }
            }
        },
    )
}

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
