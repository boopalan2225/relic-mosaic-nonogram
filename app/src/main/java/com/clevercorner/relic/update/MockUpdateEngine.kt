package com.clevercorner.relic.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A pretend store, for Settings' Developer Tools.
 *
 * Play only offers updates to an app it installed, and only when a newer
 * build is actually live -- so without this, the banners could be seen only
 * by publishing a release. The mock lets any state be summoned on demand,
 * and plays the whole journey out when its banner is used: *Update* runs a
 * four-second download that ends in *Ready*, and *Restart* ends the story.
 *
 * It sits behind the very same [UpdateEngine] the real store does, which is
 * the point: the banners, the buttons and the coordinator under test are the
 * production ones, with only the store swapped out.
 *
 * `null` means "not pretending": the real engine's state shows through.
 */
class MockUpdateEngine(private val scope: CoroutineScope) : UpdateEngine {

    private val _override = MutableStateFlow<UpdateState?>(null)
    val override: StateFlow<UpdateState?> = _override.asStateFlow()

    private var download: Job? = null

    /** Pretends the store is in [state], or stops pretending when it is `null`. */
    fun show(state: UpdateState?) {
        download?.cancel()
        _override.value = state
    }

    override fun start(host: UpdateHost) {
        if (_override.value != UpdateState.Available) return
        download?.cancel()
        download = scope.launch {
            for (step in 0..DownloadSteps) {
                _override.value = UpdateState.Downloading(step / DownloadSteps.toFloat())
                delay(DownloadStepMillis)
            }
            _override.value = UpdateState.Ready
        }
    }

    override fun install() {
        download?.cancel()
        // A real restart would end this process; "up to date" is its closest honest echo.
        _override.value = UpdateState.UpToDate
    }

    private companion object {
        const val DownloadSteps = 20
        const val DownloadStepMillis = 200L
    }
}
