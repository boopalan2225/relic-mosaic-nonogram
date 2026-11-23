package com.clevercorner.relic.update

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest

/**
 * Where an app update stands, as the player needs to see it.
 *
 * Four states, not Play's dozen: the player does not care whether a download
 * is "pending" or "downloading", only whether there is something to take, it
 * is on its way, or it is waiting for them to restart.
 */
sealed interface UpdateState {

    /** Nothing to offer. Also the answer while Play has not replied yet. */
    data object UpToDate : UpdateState

    /** A newer version exists and nothing has been downloaded. */
    data object Available : UpdateState

    /** On its way. [fraction] is 0..1, or `null` while the size is still unknown. */
    data class Downloading(val fraction: Float?) : UpdateState

    /** Downloaded and waiting. Restarting the app installs it. */
    data object Ready : UpdateState
}

/**
 * Which banner an [UpdateState] belongs to, or `null` when it has none.
 *
 * Downloading belongs to the *available* banner: it is the same card, still
 * asking the same question, and the strip across it is what shows the progress.
 * Dismissal is remembered per banner for this the same reason -- "later" on
 * the first must not hide the second when it arrives.
 */
enum class UpdateBanner { AVAILABLE, READY }

val UpdateState.banner: UpdateBanner?
    get() = when (this) {
        UpdateState.UpToDate -> null
        UpdateState.Available, is UpdateState.Downloading -> UpdateBanner.AVAILABLE
        UpdateState.Ready -> UpdateBanner.READY
    }

/**
 * What a player's tap on a banner does. Two methods, so the real store flow
 * and the developer-tools mock are interchangeable behind the same buttons.
 */
interface UpdateEngine {
    /** Begin taking the update. [host] is the screen's way of showing the store's own consent sheet. */
    fun start(host: UpdateHost)

    /** Restart into a downloaded update. */
    fun install()
}

/**
 * The part of the screen the store flow needs: the launcher that shows
 * Play's consent dialog and delivers its answer. Created in Compose, where
 * the Activity result machinery lives, and handed to the engine on demand.
 */
class UpdateHost(val launcher: ActivityResultLauncher<IntentSenderRequest>)
