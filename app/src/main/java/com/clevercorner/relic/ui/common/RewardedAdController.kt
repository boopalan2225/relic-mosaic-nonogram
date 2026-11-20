package com.clevercorner.relic.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.delay

/** Where a rewarded ad is in its own lifecycle, for the button that offers it. */
enum class RewardedAdState { IDLE, LOADING, READY, SHOWING, UNAVAILABLE }

/**
 * A rewarded ad, end to end: load it quietly, show it on request, and say
 * exactly once whether the player actually earned the coin for it.
 *
 * This is a **different ad format** from [AdBanner], not the same banner
 * wearing a bigger hat. A banner is a passive rectangle; a rewarded ad is a
 * full-screen unit with its own load/show/callback lifecycle, and the only
 * thing the two share is the SDK they come from.
 *
 * **Everything below is a dummy by request, exactly like [AdBanner]:**
 * [TEST_REWARDED_AD_UNIT_ID] is Google's own published test rewarded unit,
 * documented at https://developers.google.com/admob/android/test-ads. It
 * always serves a clearly-labelled test creative. Going live means buying a
 * real ad unit and swapping this one constant.
 *
 * The coin is granted from exactly one place: [onEarned], which this class
 * only calls from the SDK's own `OnUserEarnedRewardListener` -- never from a
 * tap, a dismiss, or a failed show. "Verified completion" in the reference
 * economy's rules means precisely this: the ad provider says so, not the
 * player.
 */
@Stable
class RewardedAdController(private val context: Context) {

    var state by mutableStateOf(RewardedAdState.IDLE)
        private set

    /** The SDK's reason for the last failed load, for debug builds to show. */
    var lastError by mutableStateOf<String?>(null)
        private set

    private var loadedAd: RewardedAd? = null

    /** Fetches an ad to have ready. Safe to call repeatedly; a load in flight is not duplicated. */
    fun load() {
        if (state == RewardedAdState.LOADING || loadedAd != null) return
        state = RewardedAdState.LOADING
        RewardedAd.load(
            context,
            TEST_REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    loadedAd = ad
                    lastError = null
                    state = RewardedAdState.READY
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    // Never silent: "no ad shows" has several causes (no
                    // network, an emulator image without Play services, a
                    // wrong unit id, no fill) and the error code is the only
                    // thing that tells them apart.
                    Log.w(TAG, "Rewarded ad failed to load: code=${error.code} ${error.message}")
                    lastError = "code ${error.code}: ${error.message}"
                    loadedAd = null
                    state = RewardedAdState.UNAVAILABLE
                }
            },
        )
    }

    /** Lets a failed load be tried again; a no-op in every other state. */
    fun retry() {
        if (state == RewardedAdState.UNAVAILABLE) state = RewardedAdState.IDLE
    }

    /**
     * Shows the ad that [load] fetched, if any is ready.
     *
     * @param onEarned called exactly when, and only when, the SDK reports
     *   the view completed. Never called for a skipped, failed, or merely
     *   opened ad -- there is nothing else in this class that could call it.
     */
    fun show(onEarned: () -> Unit) {
        val ad = loadedAd ?: return
        val activity = context.findActivity() ?: return

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadedAd = null
                state = RewardedAdState.IDLE
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: code=${error.code} ${error.message}")
                loadedAd = null
                state = RewardedAdState.UNAVAILABLE
            }
        }

        state = RewardedAdState.SHOWING
        ad.show(activity) { onEarned() }
    }
}

/** One controller per composition, keeping an ad ready whenever it has none. */
@Composable
fun rememberRewardedAdController(): RewardedAdController {
    val context = LocalContext.current
    val controller = remember { RewardedAdController(context) }
    // Re-fetches every time state drops back to IDLE -- the first time this
    // composes, and again after every watched or dismissed ad -- so the
    // button is ready for a second view without the player having to leave
    // and re-enter the screen. `load()`'s own guard against an in-flight or
    // already-held ad keeps this from double-fetching.
    LaunchedEffect(controller.state) {
        when (controller.state) {
            RewardedAdState.IDLE -> controller.load()
            // A failed load used to stay failed for the life of the screen,
            // so one early miss (network not up yet, SDK still starting)
            // meant no ad until the player left and came back.
            RewardedAdState.UNAVAILABLE -> {
                delay(RETRY_DELAY_MS)
                controller.retry()
            }
            else -> Unit
        }
    }
    return controller
}

private const val TAG = "RewardedAd"

/** Long enough not to hammer the ad server, short enough that a dialog left open recovers. */
private const val RETRY_DELAY_MS = 10_000L

/** Compose's [LocalContext] is routinely a wrapper; the SDK needs the real Activity. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Google's published test rewarded unit. See the class doc for why this is safe to ship.
 *
 * TODO(RELEASE-KEYS): replace with Relic's real rewarded ad unit id, together
 * with the AdMob App ID in AndroidManifest.xml.
 */
private const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
