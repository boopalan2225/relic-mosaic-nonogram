package com.clevercorner.relic.crash

/**
 * Crash reporting, kept behind an interface for the same reason analytics is:
 * previews and builds without a Firebase project should not need Firebase.
 */
interface CrashReporter {
    /** Breadcrumb attached to the next crash report. */
    fun log(message: String)

    /** Searchable key on every subsequent report. Value is stringified. */
    fun setKey(key: String, value: String)

    /** A handled problem worth seeing in the dashboard without crashing. */
    fun recordException(throwable: Throwable)

    fun setCollectionEnabled(enabled: Boolean)
}

/** The "state at crash time" keys, spelled once. */
object CrashKeys {
    const val SCREEN = "screen"
    const val EXPEDITION = "expedition_id"
    const val PLOT = "plot_index"
    const val MODE = "play_mode"
}

object NoOpCrashReporter : CrashReporter {
    override fun log(message: String) = Unit
    override fun setKey(key: String, value: String) = Unit
    override fun recordException(throwable: Throwable) = Unit
    override fun setCollectionEnabled(enabled: Boolean) = Unit
}
