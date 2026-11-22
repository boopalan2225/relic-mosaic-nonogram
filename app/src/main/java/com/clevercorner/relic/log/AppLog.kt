package com.clevercorner.relic.log

import android.util.Log
import com.clevercorner.relic.BuildConfig

/**
 * The app's only door to Logcat, and it is shut in release.
 *
 * Everything routes through here so "no logs in release" is one `if`, not a
 * promise every call site has to keep. The message is a lambda and the
 * functions are `inline`: with `BuildConfig.DEBUG` a compile-time `false`, R8
 * deletes the whole call -- the string template is never even built.
 *
 * Crash reporting is separate (see `crash/`), so real failures still reach
 * Crashlytics; this only silences the chatter.
 */
object AppLog {

    inline fun d(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) Log.d(tag, message())
    }

    inline fun i(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) Log.i(tag, message())
    }

    inline fun w(tag: String, error: Throwable? = null, message: () -> String) {
        if (BuildConfig.DEBUG) Log.w(tag, message(), error)
    }
}
