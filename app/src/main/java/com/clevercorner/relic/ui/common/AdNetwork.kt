package com.clevercorner.relic.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import com.google.android.gms.ads.AdRequest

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
internal fun Context.isOnline(): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return true
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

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
    manager.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
    return { manager.unregisterNetworkCallback(callback) }
}
