package com.clevercorner.relic.ui.common

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Whether *decorative* motion -- idle bobs, shimmers, anything that starts
 * on its own and never stops -- should play.
 *
 * Section 8 of the direction asks for WCAG 2.2 AA, and AA includes SC 2.2.2
 * (Pause, Stop, Hide): content that moves automatically, runs past five
 * seconds and sits alongside other content needs a way to turn it off. An
 * idle animation runs forever by definition, so it is squarely in scope.
 *
 * Android's answer to that is already installed: "Remove animations" in
 * Accessibility, and the developer-options animation scales, both of which
 * set [Settings.Global.ANIMATOR_DURATION_SCALE] to zero. Honouring it means
 * the user's existing, system-wide "stop moving things" switch works here
 * too, rather than this app inventing a preference of its own that nobody
 * would find. It is also what people with vestibular disorders will already
 * have set.
 *
 * Read once per composition rather than observed: the platform restarts
 * activities when this changes, and a [android.database.ContentObserver]
 * for a setting that moves perhaps twice in a device's life is not worth
 * the lifecycle it would need.
 *
 * Motion is also suppressed in previews, where an animation mid-frame makes
 * a screenshot differ from itself.
 *
 * This gates **decoration only**. Transitions that carry meaning -- a
 * progress bar advancing, a patch being revealed -- communicate something
 * and should keep working; shorten them if needed, but do not silently drop
 * the information they carry.
 */
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    val inspecting = LocalInspectionMode.current
    return remember(context, inspecting) {
        if (inspecting) {
            false
        } else {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        }
    }
}
