package com.clevercorner.relic.data.games

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk

/**
 * Automatic Google Play Games sign-in. Nothing else.
 *
 * Play Games v2 signs a player in on its own once the SDK is initialised, so
 * "auto sign-in" is two cheap calls: [initialize] at process start and
 * [checkSignedIn] when an activity is up. There is deliberately no sign-in
 * button, no cloud save and no leaderboards -- nothing in the app consumes
 * them yet, and the day something does, it can grow from here.
 *
 * Best-effort throughout. No Google account, no Play Services, or an app ID
 * that is still a placeholder must cost the player nothing: failures are
 * logged and swallowed, never shown and never fatal.
 *
 * TODO(RELEASE-KEYS): sign-in cannot succeed until `game_services_app_id`
 * (res/values/donottranslate.xml) is Relic's real Play Games app ID and the
 * release SHA-1 is registered in the Play Console.
 */
class PlayGamesSignIn {

    private var sdkInitialized = false

    /** Call once from `Application.onCreate`. Safe to call again. */
    fun initialize(context: Context) {
        if (sdkInitialized) return
        runCatching { PlayGamesSdk.initialize(context) }
            .onSuccess { sdkInitialized = true }
            .onFailure { Log.w(TAG, "Play Games SDK unavailable; sign-in disabled", it) }
    }

    /**
     * Asks Play Games whether the automatic sign-in went through. It is
     * fire-and-forget: the outcome is logged, since no screen reacts to it.
     */
    fun checkSignedIn(activity: Activity) {
        if (!sdkInitialized) return
        runCatching {
            PlayGames.getGamesSignInClient(activity).isAuthenticated
                .addOnCompleteListener { task ->
                    val signedIn = task.isSuccessful && task.result?.isAuthenticated == true
                    Log.i(TAG, if (signedIn) "Signed in to Play Games" else "Not signed in to Play Games")
                }
        }.onFailure { Log.w(TAG, "Play Games sign-in check failed", it) }
    }

    private companion object {
        const val TAG = "PlayGamesSignIn"
    }
}
