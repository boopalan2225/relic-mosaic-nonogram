package com.clevercorner.relic.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import com.clevercorner.relic.log.AppLog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.ads.InterstitialPacer
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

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
 * **Which unit serves is decided per build type**, exactly like [AdBanner]:
 * `BuildConfig.ADMOB_REWARDED_ID`, set from `AdIds` in `app/build.gradle.kts`.
 * Release serves Relic's real rewarded unit; debug and benchmark serve
 * Google's published test unit (https://developers.google.com/admob/android/test-ads),
 * which always returns a clearly-labelled test creative.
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
    private val pacer: InterstitialPacer,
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

        runCatching {
            RewardedAd.load(
                context,
                BuildConfig.ADMOB_REWARDED_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        // What the impression earns, if it is ever shown.
                        // Rewarded is usually the highest-value format in the
                        // app, so leaving it unreported would skew every
                        // revenue-per-player number downwards.
                        ad.setOnPaidEventListener { value ->
                            analytics.log(
                                Events.adRevenue(
                                    format = "rewarded",
                                    valueMicros = value.valueMicros,
                                    currency = value.currencyCode,
                                    precision = value.precisionType,
                                )
                            )
                        }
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
                        AppLog.w(TAG) { "Rewarded ad failed to load: code=${error.code} ${error.message}" }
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
        }.onFailure {
            AppLog.w(TAG, it) { "Rewarded ad load threw synchronously" }
            fail(if (context.isOnline()) AdFailure.UNREACHABLE else AdFailure.OFFLINE)
        }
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
                AppLog.w(TAG) { "Rewarded ad failed to show: code=${error.code} ${error.message}" }
                analytics.log(Events.adShowFailed(error.code))
                fail(AdFailure.UNREACHABLE)
            }
        }

        state = RewardedAdState.SHOWING
        pacer.fullScreenAdShown()
        analytics.log(Events.adShown(placement))
        runCatching {
            ad.show(activity) {
                analytics.log(Events.adRewardEarned(placement))
                onEarned()
            }
        }.onFailure {
            AppLog.w(TAG, it) { "Rewarded ad show threw synchronously" }
            fail(AdFailure.UNREACHABLE)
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
 * Owns the app's ad controller and keeps it stocked -- see [KeepAdStocked].
 *
 * Always on *for the player*: rewarded ads are their own choice -- a refill,
 * coins, the way to buy ad-free time -- so an ad-free owner who wants coins
 * still gets them. Only the *automatic* ads (banner and between-levels video)
 * follow [LocalAdsEnabled].
 *
 * But it is never on ahead of **consent**. [permitted] is the consent
 * answer (see `ConsentManager.canRequestAds`); until it is true no ad is
 * requested, because a request is the thing consent is for. Before this
 * parameter the rewarded unit was fetched at launch whatever the player had
 * been asked, while the banner and the interstitial waited.
 */
@Composable
fun ProvideRewardedAds(
    permitted: Boolean,
    analytics: AnalyticsTracker,
    pacer: InterstitialPacer,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val controller = remember { RewardedAdController(context, analytics, pacer) }

    KeepAdStocked(
        enabled = permitted,
        state = controller.state,
        needsLoad = controller.state == RewardedAdState.IDLE,
        failed = controller.state == RewardedAdState.UNAVAILABLE,
        load = controller::load,
        retryQuietly = controller::retryQuietly,
    )

    CompositionLocalProvider(
        LocalRewardedAdController provides controller,
        content = content,
    )
}

private const val TAG = "RewardedAd"

/** Just long enough that "Try again" visibly does something when the answer is "still offline". */
private const val OFFLINE_ANSWER_DELAY_MS = 600L

/** Compose's [LocalContext] is routinely a wrapper; the SDK needs the real Activity. */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
