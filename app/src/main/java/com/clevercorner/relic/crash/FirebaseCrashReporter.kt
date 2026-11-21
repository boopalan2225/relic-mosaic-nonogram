package com.clevercorner.relic.crash

import com.google.firebase.crashlytics.FirebaseCrashlytics

/** Crashlytics behind [CrashReporter]. */
class FirebaseCrashReporter(
    private val crashlytics: FirebaseCrashlytics = FirebaseCrashlytics.getInstance(),
) : CrashReporter {

    override fun log(message: String) = crashlytics.log(message)

    override fun setKey(key: String, value: String) = crashlytics.setCustomKey(key, value)

    override fun recordException(throwable: Throwable) = crashlytics.recordException(throwable)

    override fun setCollectionEnabled(enabled: Boolean) =
        crashlytics.setCrashlyticsCollectionEnabled(enabled)
}
