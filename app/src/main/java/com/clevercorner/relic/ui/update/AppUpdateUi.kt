package com.clevercorner.relic.ui.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.update.AppUpdateCoordinator
import com.clevercorner.relic.update.UpdateBanner
import com.clevercorner.relic.update.UpdateHost
import com.clevercorner.relic.update.UpdateState

/**
 * What a screen needs to show the update banners: the state, and what each
 * button does. One object, so Home and Settings do not each learn how the
 * store flow works.
 *
 * [debugShow] is for Settings' Developer Tools only; it summons a state from
 * the mock store.
 */
@Immutable
class AppUpdateUi(
    val state: UpdateState,
    val isMock: Boolean,
    val onUpdate: () -> Unit,
    val onRestart: () -> Unit,
    val onLater: (UpdateBanner) -> Unit,
    val debugShow: (UpdateState?) -> Unit,
) {
    companion object {
        /** Outside a provider (previews): nothing to offer, buttons do nothing. */
        val None = AppUpdateUi(UpdateState.UpToDate, false, {}, {}, {}, {})
    }
}

/**
 * Not `static`, deliberately. A static local invalidates everything beneath
 * it when its value changes, and a download reports progress many times a
 * second -- that would recompose the whole app to move a progress strip.
 * As a plain local, only the screens that actually read it recompose.
 */
val LocalAppUpdates = compositionLocalOf { AppUpdateUi.None }

/**
 * Owns the update UI for the whole app: reads the coordinator, and holds the
 * launcher that shows Play's own consent sheet (Activity results live in
 * Compose, so the launcher must too).
 *
 * Play reports what happened through its install listener, so the launcher's
 * own result -- yes, no, or failed -- needs no handling here: a "no thanks"
 * leaves the banner exactly where it was, and a "yes" shows up as a download.
 */
@Composable
fun ProvideAppUpdates(coordinator: AppUpdateCoordinator, content: @Composable () -> Unit) {
    val state by coordinator.state.collectAsStateWithLifecycle()
    val isMock by coordinator.isMock.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }
    val host = remember(launcher) { UpdateHost(launcher) }

    val ui = remember(state, isMock, coordinator, host) {
        AppUpdateUi(
            state = state,
            isMock = isMock,
            onUpdate = { coordinator.start(host) },
            onRestart = coordinator::install,
            onLater = coordinator::later,
            debugShow = coordinator::debugShow,
        )
    }
    CompositionLocalProvider(LocalAppUpdates provides ui, content = content)
}
