package com.clevercorner.relic.analytics

import android.content.Context
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.crash.CrashReporter
import com.clevercorner.relic.crash.FirebaseCrashReporter
import com.clevercorner.relic.crash.NoOpCrashReporter
import com.clevercorner.relic.log.AppLog
import com.google.firebase.FirebaseApp

/**
 * The app's telemetry, assembled in exactly one place.
 *
 * Callers receive two interfaces and never learn whether Firebase is behind
 * them, which is what lets [BuildConfig.FIREBASE_ENABLED] switch the whole
 * thing off without touching a single call site.
 */
class Telemetry private constructor(
    val analytics: AnalyticsTracker,
    val crashReporter: CrashReporter,
    private val firebaseAnalytics: FirebaseAnalyticsTracker?,
) {

    /**
     * Switches collection on or off to match what the player agreed to.
     *
     * Called by [com.clevercorner.relic.consent.ConsentManager]'s answer, so
     * someone who declines in the EEA is not reported on. A no-op when there
     * is no Firebase project behind it, which is the state this repository
     * ships in.
     */
    fun setCollectionEnabled(enabled: Boolean) {
        firebaseAnalytics?.setCollectionEnabled(enabled)
        crashReporter.setCollectionEnabled(enabled)
    }

    companion object {

        private const val TAG = "Telemetry"

        /**
         * Builds the sink stack:
         *
         *   composite -> [ Logcat (debug), Firebase Analytics, Crashlytics breadcrumbs ]
         *
         * With the placeholder `google-services.json` ([BuildConfig.FIREBASE_ENABLED]
         * false) only Logcat is left, in debug builds, so the whole event
         * stream can still be eyeballed with `adb logcat -s Analytics`.
         */
        fun create(context: Context): Telemetry {
            val firebaseReady = BuildConfig.FIREBASE_ENABLED && initializeFirebase(context)

            val crashReporter: CrashReporter =
                if (firebaseReady) FirebaseCrashReporter() else NoOpCrashReporter
            // Collection starts OFF, as the manifest declares, and stays off
            // until the consent layer says otherwise -- see
            // [Telemetry.setCollectionEnabled]. It used to be switched on
            // here, unconditionally, which asked the player nothing.
            crashReporter.setCollectionEnabled(false)

            val firebaseTracker = if (firebaseReady) FirebaseAnalyticsTracker(context) else null
            firebaseTracker?.setCollectionEnabled(false)

            val sinks = buildList {
                if (BuildConfig.DEBUG) add(DebugAnalyticsTracker())
                if (firebaseReady) {
                    add(firebaseTracker!!)
                    add(CrashlyticsBreadcrumbTracker(crashReporter))
                }
            }
            val analytics = if (sinks.isEmpty()) NoOpAnalyticsTracker else CompositeAnalyticsTracker(sinks)
            return Telemetry(analytics, crashReporter, firebaseTracker)
        }

        /**
         * Firebase starts itself from `google-services.json` through its own
         * ContentProvider; this only confirms that worked. A broken config
         * degrades to "no telemetry" instead of crashing on launch.
         */
        private fun initializeFirebase(context: Context): Boolean =
            runCatching { FirebaseApp.initializeApp(context.applicationContext) != null }
                .onFailure { AppLog.w(TAG, it) { "Firebase unavailable; telemetry stays local" } }
                .getOrDefault(false)
    }
}
