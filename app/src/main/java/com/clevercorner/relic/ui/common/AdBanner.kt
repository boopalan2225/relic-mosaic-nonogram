package com.clevercorner.relic.ui.common

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
 * ## Anchored adaptive, not 320x50
 *
 * The slot used to be a fixed `AdSize.BANNER`: 320dp wide whatever the
 * device, which on anything wider than a 2014 phone is a postage stamp in a
 * gutter. An anchored adaptive banner asks for the full available width and
 * an SDK-chosen height for that width, which Google's own demand prefers --
 * the same impression is simply worth more. It is also the format AdMob
 * recommends and the one most mediation partners bid hardest on.
 *
 * The height comes from the SDK rather than a constant, so the reserved box
 * is exactly as tall as the ad that will land in it: no gap, no clipping,
 * no layout shift when the creative arrives.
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
    val adSize = rememberAdaptiveAdSize()

    val adView = remember(adSize) {
        AdView(context).apply {
            setAdSize(adSize)
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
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
            loadAd(AdRequest.Builder().build())
        }
    }

    // Stop refreshing while the app is away; resume when it is back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, adView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                Lifecycle.Event.ON_RESUME -> adView.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(adSize.height.dp),
        factory = { adView },
        onRelease = { it.destroy() },
    )
}

/**
 * The anchored adaptive size for this window, recomputed when the window
 * changes so a rotation or an unfolded device re-asks for the size that now
 * fits.
 *
 * Shared with the rail that reserves the space, which is the point: the
 * slot and the ad are sized from one source, so there is no constant to
 * keep in step and no gap or clipping when they disagree.
 *
 * The width is `Configuration.screenWidthDp`, which is the width of *this
 * window* (so split-screen and freeform get the width they really have) and
 * exists on every API level we support. An earlier version asked
 * `WindowManager.currentWindowMetrics` for the same number; that is API 30+
 * and would have thrown `NoSuchMethodError` on Android 8 to 10.
 *
 * `getLarge…` and not `getCurrentOrientation…`: ads SDK 25 deprecated the
 * whole non-large anchored adaptive family. The large sizes are taller, so
 * the banner now occupies more of the screen -- which costs nothing to
 * follow here, because the reserved slot is measured from this same AdSize
 * rather than from a constant. If that height ever crowds the board, this
 * one call is the knob.
 */
@Composable
internal fun rememberAdaptiveAdSize(): AdSize {
    val context = LocalContext.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    return remember(widthDp, context) {
        AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
    }
}

/** The height to reserve for the banner, before any padding around it. */
@Composable
fun rememberAdBannerHeight(): Dp = rememberAdaptiveAdSize().height.dp

private const val TAG = "AdBanner"
