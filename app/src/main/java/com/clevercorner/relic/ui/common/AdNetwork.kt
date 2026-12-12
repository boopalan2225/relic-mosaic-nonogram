package com.clevercorner.relic.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.clevercorner.relic.log.AppLog
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.AgeRestrictedTreatment
import com.google.android.gms.ads.RequestConfiguration
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Why an ad could not be had, in the three flavours a player can act on.
 *
 * The SDK has more error codes than this, but a player can only do one of
 * three things about them: reconnect, wait, or shrug. Everything else
 * lands in [UNREACHABLE], which is also where a DNS filter that blocks the
 * ad domains ends up -- the SDK reports that as an opaque internal error.
 */
enum class AdFailure { OFFLINE, NO_FILL, UNREACHABLE }

/**
 * What the offer of an ad looks like from the dialog's side of the glass.
 *
 * A flat enum on purpose: the UI picks one line of copy per value, and a
 * value that never changes cannot flicker. See [RewardedAdController.offer].
 */
enum class AdOffer {
    /** First fetch in flight; nothing has gone wrong yet. */
    PREPARING,
    READY,
    SHOWING,
    OFFLINE,
    NO_FILL,
    UNREACHABLE,
    ;

    val isFailure: Boolean get() = this == OFFLINE || this == NO_FILL || this == UNREACHABLE
}

internal fun AdFailure.toOffer(): AdOffer = when (this) {
    AdFailure.OFFLINE -> AdOffer.OFFLINE
    AdFailure.NO_FILL -> AdOffer.NO_FILL
    AdFailure.UNREACHABLE -> AdOffer.UNREACHABLE
}

/** Pure, so the mapping can be checked without an SDK or a network. */
internal fun adFailureFor(errorCode: Int, online: Boolean): AdFailure = when {
    !online -> AdFailure.OFFLINE
    errorCode == AdRequest.ERROR_CODE_NO_FILL -> AdFailure.NO_FILL
    else -> AdFailure.UNREACHABLE
}

/** Whether the device claims to have a route to the internet right now. */
internal fun Context.isOnline(): Boolean = runCatching {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return true
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(false)

/**
 * Calls [onAvailable] on the main thread whenever the default network
 * (re)appears, so an offline player is offered an ad the moment they are
 * back rather than at the next timed retry. Returns the unregister hook.
 */
internal fun Context.onNetworkAvailable(onAvailable: () -> Unit): () -> Unit {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return {}
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = onAvailable()
    }
    val registered = runCatching {
        manager.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
    }.isSuccess
    if (!registered) return {}
    return { runCatching { manager.unregisterNetworkCallback(callback) } }
}

/**
 * Keeps one full-screen ad stocked, for any ad format.
 *
 * Fetches whenever the ad needs one (first run, and after every shown or
 * dismissed ad) so the next view needs no trip off-screen. A failed load is
 * retried on a slow timer *and* the instant the network comes back, so a
 * player who walks out of a tunnel is not waiting on a clock.
 *
 * @param state any value that changes whenever the ad's lifecycle does; it
 *   restarts the check.
 * @param needsLoad true when nothing is loaded and nothing is in flight.
 * @param failed true when the last load failed and a retry is pending.
 */
@Composable
internal fun KeepAdStocked(
    enabled: Boolean,
    state: Any,
    needsLoad: Boolean,
    failed: Boolean,
    load: () -> Unit,
    retryQuietly: () -> Unit,
) {
    val context = LocalContext.current

    LaunchedEffect(enabled, state) {
        if (!enabled) return@LaunchedEffect
        when {
            needsLoad -> load()
            failed -> {
                delay(RETRY_DELAY_MS)
                retryQuietly()
            }
        }
    }

    DisposableEffect(enabled, context) {
        val stopListening = if (enabled) context.onNetworkAvailable(retryQuietly) else ({})
        onDispose(stopListening)
    }
}

/** Long enough not to hammer the ad server, short enough that a dialog left open recovers. */
private const val RETRY_DELAY_MS = 15_000L

/**
 * Starts the ads SDK once, off the main thread, and never before consent.
 *
 * It used to wait for the Settings switch, so an ad-free player's app never
 * talked to an ad network. Rewarded ads now stay available to everyone (they
 * are how coins, refills and ad-free time are earned), so the SDK is always
 * needed -- but it still replaces the start in `Application.onCreate`: the
 * call does real synchronous work (manifest, the ads module, `WebView` init)
 * that would otherwise land in a frame. Loads issued while it is still coming
 * up queue behind it.
 *
 * [permitted] is the consent answer. While it is false nothing is
 * initialised and no request is made, which is the whole point: in the EEA
 * an ad request before consent is the violation, not the ad itself.
 */
@Composable
internal fun EnsureAdsSdkStarted(permitted: Boolean) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(permitted) {
        if (!permitted) return@LaunchedEffect
        withContext(Dispatchers.IO) { AdsSdk.ensureStarted(context) }
    }
}

/**
 * Whether the *automatic* ads -- the banner and the video between levels --
 * are on. Off for an ad-free owner who has switched them off, and for anyone
 * with ad-free play time banked.
 *
 * Deliberately not about rewarded ads, which stay available to everyone:
 * they are the player's own choice, and the way coins are earned.
 */
val LocalAdsEnabled = staticCompositionLocalOf { true }

private object AdsSdk {
    private val started = AtomicBoolean(false)

    fun ensureStarted(context: Context) {
        if (!started.compareAndSet(false, true)) return
        // Declared before the first request, because both of these change
        // which demand is eligible and a late change would apply to the
        // second ad but not the first.
        runCatching {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder()
                    // Relic is a general-audience puzzle game, not a children's
                    // app, and saying otherwise to Google is a legal statement
                    // rather than a setting.
                    //
                    // Ads SDK 25 replaced the two separate int flags
                    // (setTagForChildDirectedTreatment / setTagForUnderAgeOfConsent)
                    // with this one enum, and in doing so dropped the ability to
                    // say "explicitly not child-directed": the only values are
                    // UNSPECIFIED, CHILD and TEEN. UNSPECIFIED is what the old
                    // TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE now maps to. The
                    // declaration that matters legally is the one on the Play
                    // Data Safety form, not this call.
                    .setAgeRestrictedTreatment(AgeRestrictedTreatment.UNSPECIFIED)
                    // Teen. A mosaic puzzle about museum artefacts should not
                    // be serving gambling or dating creatives next to a player
                    // restoring a Roman floor. Costs some fill; worth it.
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T)
                    .build()
            )
            MobileAds.initialize(context)
        }.onFailure {
            started.set(false)
            AppLog.w("AdsSdk", it) { "MobileAds initialization failed" }
        }
    }
}
