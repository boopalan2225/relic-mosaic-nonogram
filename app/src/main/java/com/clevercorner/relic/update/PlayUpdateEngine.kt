package com.clevercorner.relic.update

import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The real thing: Google Play's *flexible* in-app update.
 *
 * Flexible rather than immediate, because immediate takes over the whole
 * screen until the player is done, and Relic promises never to interrupt a
 * dig. The player keeps playing while the update downloads, then chooses when
 * to restart.
 *
 * Play only answers for an app it installed. A debug build, a sideload or an
 * offline phone simply gets a failed check, and that is reported as nothing:
 * "no update" is the honest reading, and an error toast for a state the
 * player cannot fix would be noise. That is also why the developer tools
 * carry a mock -- see [MockUpdateEngine].
 *
 * Process-lifetime, like the rest of the container: the install listener is
 * registered once and never removed, because it lives exactly as long as the
 * process that owns it.
 */
class PlayUpdateEngine(context: Context) : UpdateEngine {

    private val manager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.UpToDate)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** The offer Play last made, kept because starting the flow needs the same object back. */
    private var offer: AppUpdateInfo? = null

    private val installListener = InstallStateUpdatedListener(::onInstallState)

    init {
        runCatching { manager.registerListener(installListener) }
    }

    /**
     * Asks Play what is on offer. Cheap and cached on Play's side, so it is
     * fine to call on every return to the app -- which is also how an update
     * that finished downloading while the app was closed becomes [UpdateState.Ready].
     */
    fun refresh() {
        runCatching {
            manager.appUpdateInfo
                .addOnSuccessListener(::apply)
                .addOnFailureListener { /* Not from Play, or offline: nothing to offer. */ }
        }
    }

    override fun start(host: UpdateHost) {
        val info = offer ?: return
        val options = AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
        // The sheet is Play's. Its answer arrives on the launcher; a "no thanks"
        // changes nothing here, so the banner simply stays as it was.
        runCatching { manager.startUpdateFlowForResult(info, host.launcher, options) }
    }

    override fun install() {
        runCatching {
            manager.completeUpdate()
                .addOnFailureListener { /* Play lost connection or install aborted; next refresh recovers. */ }
        }
    }

    private fun apply(info: AppUpdateInfo) {
        _state.value = when {
            info.installStatus() == InstallStatus.DOWNLOADED -> UpdateState.Ready
            info.installStatus() == InstallStatus.DOWNLOADING ||
                info.installStatus() == InstallStatus.PENDING -> UpdateState.Downloading(null)
            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                offer = info
                UpdateState.Available
            }
            else -> UpdateState.UpToDate
        }
    }

    private fun onInstallState(install: InstallState) {
        when (install.installStatus()) {
            InstallStatus.PENDING -> _state.value = UpdateState.Downloading(null)
            InstallStatus.DOWNLOADING -> _state.value = UpdateState.Downloading(install.fractionDone())
            InstallStatus.DOWNLOADED -> _state.value = UpdateState.Ready
            InstallStatus.INSTALLED -> _state.value = UpdateState.UpToDate
            // A failed or cancelled download is not the end of the offer: ask again.
            InstallStatus.FAILED, InstallStatus.CANCELED -> refresh()
            else -> Unit
        }
    }

    private fun InstallState.fractionDone(): Float? =
        totalBytesToDownload().takeIf { it > 0 }?.let { (bytesDownloaded().toFloat() / it).coerceIn(0f, 1f) }
}
