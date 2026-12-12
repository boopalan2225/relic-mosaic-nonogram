package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.log.AppLog
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * The one ad slot for the whole app -- a real AdMob banner, not a reserved
 * rectangle.
 *
 * Section 9: banner ads only, reserved layout space, never blocking a saved
 * reveal. [com.clevercorner.relic.ui.RelicNavHost] still owns both of those
 * rules; this composable only renders whatever the SDK gives it.
 *
 * ## Standard banner, on purpose
 *
 * A fixed `AdSize.BANNER` (320x50). The large anchored adaptive family is
 * 90dp+ tall and, on a puzzle screen, eats room the board needs; a standard
 * banner is the size players expect and the one that leaves the game alone.
 *
 * The size is one constant, [AdBannerSize], shared with the rail that
 * reserves the space, so the slot and the ad cannot disagree: no gap, no
 * clipping, no layout shift when the creative arrives.
 *
 * ## Paused with the app
 *
 * An `AdView` left running in the background keeps refreshing and keeps a
 * `WebView` warm. Both cost battery, and impressions served to a screen
 * nobody is looking at are exactly the kind of traffic that damages an
 * account's quality score. The lifecycle observer below is five lines and
 * removes the whole category of problem.
 *
 * ## Revenue reporting
 *
 * `setOnPaidEventListener` is the only way an app learns what an impression
 * was actually worth. Without it there is no ARPDAU, no LTV and no way to
 * tell a good acquisition cohort from a bad one -- the dashboard knows, but
 * the app's own analytics never finds out. See [Events.adRevenue].
 *
 * **Which ad unit serves** is decided per build type, not here: see
 * `AdIds` in `app/build.gradle.kts`. Release serves Relic's real banner;
 * debug and benchmark serve Google's published test unit, which always
 * returns a clearly labelled test creative and never real revenue.
 */
@Composable
fun AdBanner(
    analytics: AnalyticsTracker,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var needsRetry by remember(context) { mutableStateOf(false) }

    val adView = remember(context) {
        AdView(context).apply {
            setAdSize(AdBannerSize)
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    needsRetry = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    needsRetry = true
                    AppLog.w(TAG) { "Banner failed to load: code=${error.code} ${error.message}" }
                }
            }
            // Value per impression, in micros of [currencyCode].
            setOnPaidEventListener { value ->
                analytics.log(
                    Events.adRevenue(
                        format = "banner",
                        valueMicros = value.valueMicros,
                        currency = value.currencyCode,
                        precision = value.precisionType,
                    )
                )
            }
            if (context.isOnline()) {
                runCatching { loadAd(AdRequest.Builder().build()) }
                    .onFailure { needsRetry = true }
            } else {
                needsRetry = true
            }
        }
    }

    // Retry immediately once connectivity returns if the banner missed its load while offline.
    DisposableEffect(context, adView) {
        val stopListening = context.onNetworkAvailable {
            if (needsRetry) {
                needsRetry = false
                runCatching { adView.loadAd(AdRequest.Builder().build()) }
                    .onFailure { needsRetry = true }
            }
        }
        onDispose(stopListening)
    }

    // Stop refreshing while the app is away; resume when it is back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, adView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        modifier = modifier.size(AdBannerSize.width.dp, AdBannerSize.height.dp),
        factory = { adView },
        onRelease = { runCatching { it.destroy() } },
    )
}

/**
 * The one banner size, standard 320x50. `AdSize.BANNER` is not part of the
 * family ads SDK 25 deprecated, so there is nothing to migrate here.
 */
internal val AdBannerSize: AdSize = AdSize.BANNER

/** The height to reserve for the banner, before any padding around it. */
val AdBannerHeight: Dp = AdBannerSize.height.dp

private const val TAG = "AdBanner"
