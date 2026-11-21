package com.clevercorner.relic.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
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
 * exactly once whether the player actually earned the reward for it.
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
 * The reward is granted from exactly one place: [onEarned], which this class
 * only calls from the SDK's own `OnUserEarnedRewardListener` -- never from a
 * tap, a dismiss, or a failed show. "Verified completion" in the reference
 * economy's rules means precisely this: the ad provider says so, not the
 * player.
 *
 * ### One instance for the whole app
 *
 * It is created once by [ProvideRewardedAds] and read through
 * [LocalRewardedAdController]. It used to be one per composable that wanted
 * an ad, which meant every dialog opened with an empty hand ("Fetching an
 * ad...") and the puzzle screen asked the ad server twice. Now the next ad
 * is fetched while the player is still digging, so the dialog usually
 * opens with it ready.
 *
 * ### Why the UI reads [offer], not [state]
 *
 * [state] is the machine; [offer] is what the player is told. After a
 * failure the machine cycles through IDLE and LOADING on every background
 * retry, and a UI wired to it blinks "fetching" over "offline" every few
 * seconds. [offer] holds the last failure until an ad is actually in hand.
 */
@Stable
class RewardedAdController(
    private val context: Context,
    private val analytics: AnalyticsTracker,
) {

    var state by mutableStateOf(RewardedAdState.IDLE)
        private set

    /** Why the last load failed; held until an ad loads, so retries stay quiet. */
    var failure by mutableStateOf<AdFailure?>(null)
        private set

    /** True from a tap on "Try again" until that attempt resolves. */
    private var playerRetrying by mutableStateOf(false)

    private var loadedAd: RewardedAd? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    /** What to tell the player. Stable across silent background retries. */
    val offer: AdOffer
        get() {
            if (state == RewardedAdState.READY) return AdOffer.READY
            if (state == RewardedAdState.SHOWING) return AdOffer.SHOWING
            val held = failure
            return if (held == null || playerRetrying) AdOffer.PREPARING else held.toOffer()
        }

    /** Fetches an ad to have ready. Safe to call repeatedly; a load in flight is not duplicated. */
    fun load() {
        if (state == RewardedAdState.LOADING || loadedAd != null) return
        state = RewardedAdState.LOADING

        // No signal: say so without bothering the SDK. Answered after a
        // beat, not instantly -- a "Try again" that changes nothing on
        // screen reads as a dead button.
        if (!context.isOnline()) {
            mainHandler.postDelayed({ fail(AdFailure.OFFLINE) }, OFFLINE_ANSWER_DELAY_MS)
            return
        }

        RewardedAd.load(
            context,
            TEST_REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    loadedAd = ad
                    failure = null
                    playerRetrying = false
                    state = RewardedAdState.READY
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    // Never silent: "no ad shows" has several causes (no
                    // network, an emulator image without Play services, a
                    // DNS filter, no fill) and the code is the only thing
                    // that tells them apart. Logged, not shown: the player
                    // gets [AdFailure], the developer gets the log.
                    Log.w(TAG, "Rewarded ad failed to load: code=${error.code} ${error.message}")
                    val reason = adFailureFor(error.code, context.isOnline())
                    // `failure` is held until an ad loads, so while it is
                    // set this is a retry of the same outage, not news.
                    if (failure == null) {
                        analytics.log(Events.adLoadFailed(error.code, reason.name.lowercase()))
                    }
                    fail(reason)
                }
            },
        )
    }

    private fun fail(reason: AdFailure) {
        loadedAd = null
        failure = reason
        playerRetrying = false
        state = RewardedAdState.UNAVAILABLE
    }

    /** The player asked again. Shows progress, unlike [retryQuietly]. */
    fun retry() {
        if (state != RewardedAdState.UNAVAILABLE) return
        playerRetrying = true
        state = RewardedAdState.IDLE
    }

    /** A timed or reconnect-triggered retry: the player is not told. */
    internal fun retryQuietly() {
        if (state == RewardedAdState.UNAVAILABLE) state = RewardedAdState.IDLE
    }

    /**
     * Shows the ad that [load] fetched, if any is ready.
     *
     * @param placement which offer the player tapped, for the funnel.
     * @param onEarned called exactly when, and only when, the SDK reports
     *   the view completed. Never called for a skipped, failed, or merely
     *   opened ad -- there is nothing else in this class that could call it.
     */
    fun show(placement: AdPlacement, onEarned: () -> Unit) {
        val ad = loadedAd ?: return
        val activity = context.findActivity() ?: return

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadedAd = null
                state = RewardedAdState.IDLE
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: code=${error.code} ${error.message}")
                analytics.log(Events.adShowFailed(error.code))
                fail(AdFailure.UNREACHABLE)
            }
        }

        state = RewardedAdState.SHOWING
        analytics.log(Events.adShown(placement))
        ad.show(activity) {
            analytics.log(Events.adRewardEarned(placement))
            onEarned()
        }
    }

    /** A dialog offering an ad (or its free stand-in) just opened. */
    fun promptShown(placement: AdPlacement) = analytics.log(Events.refillPromptShown(placement))
}

/** The app's one rewarded-ad controller. See the class doc. */
val LocalRewardedAdController = staticCompositionLocalOf<RewardedAdController> {
    error("No RewardedAdController provided; wrap the app in ProvideRewardedAds")
}

/**
 * Whether ads are on. When they are off -- today the Settings switch,
 * tomorrow an ad-free purchase -- nothing is loaded and every place that
 * would have offered an ad grants its reward directly instead. Read by the
 * UI so it can drop the ad wording; enforced here so nothing fetches.
 */
val LocalAdsEnabled = staticCompositionLocalOf { true }

/**
 * Owns the app's ad controller and keeps it stocked.
 *
 * Fetches whenever the controller drops back to IDLE (first run, and after
 * every watched or dismissed ad) so a second view needs no trip off-screen;
 * `load()`'s own guard stops that double-fetching. A failed load is retried
 * on a slow timer *and* the instant the network comes back, so a player who
 * walks out of a tunnel is not waiting on a clock.
 */
@Composable
fun ProvideRewardedAds(enabled: Boolean, analytics: AnalyticsTracker, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val controller = remember { RewardedAdController(context, analytics) }

    LaunchedEffect(enabled, controller.state) {
        if (!enabled) return@LaunchedEffect
        when (controller.state) {
            RewardedAdState.IDLE -> controller.load()
            RewardedAdState.UNAVAILABLE -> {
                delay(RETRY_DELAY_MS)
                controller.retryQuietly()
            }
            else -> Unit
        }
    }

    DisposableEffect(enabled, context) {
        val stopListening = if (enabled) context.onNetworkAvailable(controller::retryQuietly) else ({})
        onDispose(stopListening)
    }

    CompositionLocalProvider(
        LocalRewardedAdController provides controller,
        LocalAdsEnabled provides enabled,
        content = content,
    )
}

private const val TAG = "RewardedAd"

/** Long enough not to hammer the ad server, short enough that a dialog left open recovers. */
private const val RETRY_DELAY_MS = 15_000L

/** Just long enough that "Try again" visibly does something when the answer is "still offline". */
private const val OFFLINE_ANSWER_DELAY_MS = 600L

/** Compose's [LocalContext] is routinely a wrapper; the SDK needs the real Activity. */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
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
