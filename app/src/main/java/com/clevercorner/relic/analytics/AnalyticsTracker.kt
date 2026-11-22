package com.clevercorner.relic.analytics

import com.clevercorner.relic.log.AppLog

/**
 * A sink for [AnalyticsEvent]s.
 *
 * One method on purpose. The event vocabulary lives in [Events], so adding an
 * event never forces every implementation to grow another override.
 *
 * Implementations must be cheap and must never throw: callers log from view
 * models, ad SDK callbacks and navigation listeners.
 */
interface AnalyticsTracker {
    fun log(event: AnalyticsEvent)

    /**
     * Segments every report by a slow-changing trait of the player (theme,
     * ads on or off). Optional: a sink with no concept of properties ignores it.
     */
    fun setUserProperty(name: String, value: String?) = Unit
}

/** Drops everything. Used when Firebase is off in a release build, and in previews. */
object NoOpAnalyticsTracker : AnalyticsTracker {
    override fun log(event: AnalyticsEvent) = Unit
}

/** Prints to Logcat. Debug builds only -- it is noisy by design. */
class DebugAnalyticsTracker : AnalyticsTracker {
    override fun log(event: AnalyticsEvent) {
        val params = if (event.params.isEmpty()) "" else " | ${event.params}"
        AppLog.d(TAG) { "EVENT: ${event.name}$params" }
    }

    override fun setUserProperty(name: String, value: String?) {
        AppLog.d(TAG) { "PROPERTY: $name=$value" }
    }

    private companion object {
        const val TAG = "Analytics"
    }
}

/**
 * Fans one event out to several sinks.
 *
 * A failing sink must not silence the others, so each delivery is isolated.
 */
class CompositeAnalyticsTracker(private val sinks: List<AnalyticsTracker>) : AnalyticsTracker {

    override fun log(event: AnalyticsEvent) = eachSink { it.log(event) }

    override fun setUserProperty(name: String, value: String?) =
        eachSink { it.setUserProperty(name, value) }

    private inline fun eachSink(delivery: (AnalyticsTracker) -> Unit) {
        sinks.forEach { sink ->
            runCatching { delivery(sink) }
                .onFailure { AppLog.w(TAG, it) { "Sink ${sink.javaClass.simpleName} failed" } }
        }
    }

    private companion object {
        const val TAG = "Analytics"
    }
}
