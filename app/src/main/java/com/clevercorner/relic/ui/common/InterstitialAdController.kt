package com.clevercorner.relic.ui.common

import android.content.Context
import com.clevercorner.relic.log.AppLog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Where the interstitial is in its own lifecycle. */
private enum class InterstitialState { IDLE, LOADING, READY, SHOWING, FAILED }

/**
 * The between-levels ad: a full-screen video the player did not ask for, so
 * it is held to a stricter standard than the rewarded kind.
 *
 *  - **It never blocks.** [showIfDue] always ends in `then()` -- after the ad
 *    closes, or at once when there is no ad, no network, nothing due, or the
 *    ad failed to show. The worst a broken ad stack can do is nothing.
 *  - **It never interrupts play.** It is only asked for from the finish
 *    screen's buttons, the moment a player is already leaving.
 *  - **It is rare.** *When* is [com.clevercorner.relic.ads.InterstitialPolicy]'s
 *    business; this class only does the showing.
 *
 * Unlike [RewardedAdController] there is no offer to word and no failure to
 * explain: the player never knew an ad was coming, so a missing one needs no
 * apology -- which is why this is a fraction of the size.
 *
 * Which unit serves is decided per build type (`BuildConfig.ADMOB_INTERSTITIAL_ID`,
 * set from `AdIds` in `app/build.gradle.kts`): real in release, Google's test unit elsewhere.
 */
@Stable
class InterstitialAdController internal constructor(
    private val context: Context,
    private val analytics: AnalyticsTracker,
    private val pacer: InterstitialPacer,
    private val scope: CoroutineScope,
    private val reviewPending: () -> Boolean,
) {
    private var state by mutableStateOf(InterstitialState.IDLE)
    private var loadedAd: InterstitialAd? = null

    /** False while a decision or an ad is in progress, so a double tap cannot navigate twice. */
    private var busy = false

    /**
     * Set by [ProvideInterstitialAds]; when off, nothing is loaded, nothing
     * is shown, and an ad already in hand is let go rather than kept for
     * the day the switch flips back.
     */
    internal var enabled = true
        set(value) {
            field = value
            if (!value && loadedAd != null && !busy) {
                loadedAd = null
                state = InterstitialState.IDLE
            }
        }

    internal val needsLoad: Boolean get() = state == InterstitialState.IDLE
    internal val failed: Boolean get() = state == InterstitialState.FAILED
    internal val lifecycle: Any get() = state

    internal fun load() {
        if (state != InterstitialState.IDLE) return
        if (!context.isOnline()) {
            // Nobody is waiting on this one: fail quietly and let the
            // network callback or the timer try again.
            state = InterstitialState.FAILED
            return
        }
        state = InterstitialState.LOADING
        runCatching {
            InterstitialAd.load(
                context,
                BuildConfig.ADMOB_INTERSTITIAL_ID,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        // Switched off while it was in flight: let it go.
                        if (!enabled) {
                            state = InterstitialState.IDLE
                            return
                        }
                        // What the impression earns, if it is ever shown. The
                        // only route this figure has into the app's own
                        // analytics; see Events.adRevenue.
                        ad.setOnPaidEventListener { value ->
                            analytics.log(
                                Events.adRevenue(
                                    format = "interstitial",
                                    valueMicros = value.valueMicros,
                                    currency = value.currencyCode,
                                    precision = value.precisionType,
                                )
                            )
                        }
                        loadedAd = ad
                        state = InterstitialState.READY
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        AppLog.w(TAG) { "Interstitial failed to load: code=${error.code} ${error.message}" }
                        state = InterstitialState.FAILED
                    }
                },
            )
        }.onFailure {
            AppLog.w(TAG, it) { "Interstitial load threw synchronously" }
            state = InterstitialState.FAILED
        }
    }

    internal fun retryQuietly() {
        if (state == InterstitialState.FAILED) state = InterstitialState.IDLE
    }

    /**
     * Shows the ad if one is due (or [force] is true) and ready, then runs
     * [then] -- the thing the player was already doing, such as leaving the
     * finish screen. Runs [then] exactly once, however this goes.
     */
    fun showIfDue(force: Boolean = false, then: () -> Unit) {
        val ad = loadedAd
        val activity = context.findActivity()
        if (busy || !enabled || ad == null || activity == null) {
            // `busy` is the double tap: the first press is already handling it.
            if (!busy) then()
            return
        }
        busy = true
        scope.launch {
            // Decided only now, not when the level was cleared, so a rewarded
            // ad watched in between still counts towards the breather.
            if ((!force && !pacer.isDue()) || reviewPending()) {
                busy = false
                then()
                return@launch
            }
            present(ad, activity, then)
        }
    }

    private fun present(ad: InterstitialAd, activity: android.app.Activity, then: () -> Unit) {
        fun finish() {
            loadedAd = null
            state = InterstitialState.IDLE
            busy = false
            then()
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                pacer.interstitialShown()
                analytics.log(Events.adShown(AdPlacement.LEVEL_BREAK))
            }

            override fun onAdDismissedFullScreenContent() = finish()

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                AppLog.w(TAG) { "Interstitial failed to show: code=${error.code} ${error.message}" }
                analytics.log(Events.adShowFailed(error.code))
                finish()
            }
        }
        state = InterstitialState.SHOWING
        runCatching { ad.show(activity) }.onFailure {
            AppLog.w(TAG, it) { "Interstitial show threw synchronously" }
            finish()
        }
    }

    private companion object {
        const val TAG = "InterstitialAd"
    }
}

/**
 * The app's one interstitial controller. The default is a no-op that simply
 * runs `then`, so a preview or a screen outside [ProvideInterstitialAds]
 * degrades to "no ad" instead of crashing.
 */
val LocalInterstitialAds = staticCompositionLocalOf<InterstitialShower> { InterstitialShower { _, then -> then() } }

/** What the finish screen needs from the ad: the one method, so a fake is one line. */
fun interface InterstitialShower {
    fun showIfDue(force: Boolean, then: () -> Unit)
}

/** Owns the app's interstitial controller and keeps it stocked. See [KeepAdStocked]. */
@Composable
fun ProvideInterstitialAds(
    enabled: Boolean,
    analytics: AnalyticsTracker,
    pacer: InterstitialPacer,
    reviewPending: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(context) {
        InterstitialAdController(context, analytics, pacer, scope, reviewPending)
    }
    SideEffect { controller.enabled = enabled }

    KeepAdStocked(
        enabled = enabled,
        state = controller.lifecycle,
        needsLoad = controller.needsLoad,
        failed = controller.failed,
        load = controller::load,
        retryQuietly = controller::retryQuietly,
    )

    CompositionLocalProvider(
        LocalInterstitialAds provides InterstitialShower { force, then -> controller.showIfDue(force, then) },
        // The same switch gates the banner, so it is provided here too: one
        // "automatic ads are on" answer for both.
        LocalAdsEnabled provides enabled,
        content = content,
    )
}
