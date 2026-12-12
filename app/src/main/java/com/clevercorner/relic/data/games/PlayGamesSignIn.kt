package com.clevercorner.relic.data.games

import android.app.Activity
import android.content.Context
import com.clevercorner.relic.log.AppLog
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the player stands with Google Play Games right now. */
enum class PlayGamesStatus {
    /** No answer yet (or none possible: SDK unavailable). Never shown as "signed out". */
    CHECKING,
    SIGNED_IN,
    SIGNED_OUT,
}

/**
 * Google Play Games sign-in, and the status Settings shows for it.
 *
 * Play Games v2 signs a player in on its own once the SDK is initialised, so
 * the automatic path is two cheap calls: [initialize] at process start and
 * [checkSignedIn] when an activity is up. When that did not take (declined
 * once, signed out of Play Games, offline at launch) the player can retry
 * from Settings via [signIn]. Either way the outcome lands in [status].
 *
 * There is deliberately no cloud save and no leaderboards -- nothing in the
 * app consumes them yet, and the day something does, it can grow from here.
 *
 * Best-effort throughout. No Google account, no Play Services, or no network
 * must cost the player nothing: failures are logged and settle on
 * [PlayGamesStatus.SIGNED_OUT], never fatal.
 */
class PlayGamesSignIn {

    private var sdkInitialized = false
    private var signInInFlight = false

    private val _status = MutableStateFlow(PlayGamesStatus.CHECKING)
    val status: StateFlow<PlayGamesStatus> = _status.asStateFlow()

    /** Call once from `Application.onCreate`. Safe to call again. */
    fun initialize(context: Context) {
        if (sdkInitialized) return
        runCatching { PlayGamesSdk.initialize(context) }
            .onSuccess { sdkInitialized = true }
            .onFailure {
                AppLog.w(TAG, it) { "Play Games SDK unavailable; sign-in disabled" }
                _status.value = PlayGamesStatus.SIGNED_OUT
            }
    }

    /** Asks Play Games whether the player is signed in, and publishes the answer to [status]. */
    fun checkSignedIn(activity: Activity) {
        if (!sdkInitialized || signInInFlight || activity.isFinishing || activity.isDestroyed) return
        runCatching {
            PlayGames.getGamesSignInClient(activity).isAuthenticated
                .addOnCompleteListener { task ->
                    if (signInInFlight) return@addOnCompleteListener
                    if (!task.isSuccessful) {
                        AppLog.w(TAG, task.exception) { "Play Games auth check failed" }
                    }
                    publish(task.isSuccessful && task.result?.isAuthenticated == true)
                }
        }.onFailure { fail("Play Games sign-in check failed", it) }
    }

    /**
     * Player-initiated sign-in. Play Games shows its own consent UI if it
     * needs one; whatever happens, [status] is re-read afterwards so a
     * dismissed prompt leaves the row on "Sign in" rather than stuck.
     */
    fun signIn(activity: Activity) {
        if (!sdkInitialized || signInInFlight || activity.isFinishing || activity.isDestroyed) return
        signInInFlight = true
        _status.value = PlayGamesStatus.CHECKING
        runCatching {
            PlayGames.getGamesSignInClient(activity).signIn()
                .addOnCompleteListener { task ->
                    signInInFlight = false
                    if (!task.isSuccessful) {
                        AppLog.w(TAG, task.exception) { "Play Games sign-in task failed" }
                    }
                    publish(task.isSuccessful && task.result?.isAuthenticated == true)
                }
        }.onFailure {
            signInInFlight = false
            fail("Play Games sign-in failed", it)
        }
    }

    private fun publish(signedIn: Boolean) {
        AppLog.i(TAG) { if (signedIn) "Signed in to Play Games" else "Not signed in to Play Games" }
        _status.value = if (signedIn) PlayGamesStatus.SIGNED_IN else PlayGamesStatus.SIGNED_OUT
    }

    private fun fail(message: String, error: Throwable) {
        AppLog.w(TAG, error) { message }
        _status.value = PlayGamesStatus.SIGNED_OUT
    }

    private companion object {
        const val TAG = "PlayGamesSignIn"
    }
}
