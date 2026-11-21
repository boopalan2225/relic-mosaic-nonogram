package com.clevercorner.relic.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Sends events to Firebase Analytics.
 *
 * Nothing game-specific lives here: it only knows how to turn an
 * [AnalyticsEvent] into a [Bundle] within Firebase's limits.
 */
class FirebaseAnalyticsTracker(
    private val firebaseAnalytics: FirebaseAnalytics,
) : AnalyticsTracker {

    constructor(context: Context) : this(FirebaseAnalytics.getInstance(context.applicationContext))

    override fun log(event: AnalyticsEvent) {
        firebaseAnalytics.logEvent(event.name.take(MAX_NAME_LENGTH), event.params.toBundle())
    }

    override fun setUserProperty(name: String, value: String?) {
        firebaseAnalytics.setUserProperty(name.take(MAX_PROPERTY_NAME_LENGTH), value?.take(MAX_PROPERTY_VALUE_LENGTH))
    }

    fun setCollectionEnabled(enabled: Boolean) = firebaseAnalytics.setAnalyticsCollectionEnabled(enabled)

    private fun Map<String, Any>.toBundle(): Bundle = Bundle().also { bundle ->
        forEach { (key, value) ->
            val name = key.take(MAX_NAME_LENGTH)
            when (value) {
                is Int -> bundle.putLong(name, value.toLong())
                is Long -> bundle.putLong(name, value)
                is Float -> bundle.putDouble(name, value.toDouble())
                is Double -> bundle.putDouble(name, value)
                // Firebase has no boolean parameter type; 1/0 keeps it chartable.
                is Boolean -> bundle.putLong(name, if (value) 1L else 0L)
                else -> bundle.putString(name, value.toString().take(MAX_VALUE_LENGTH))
            }
        }
    }

    private companion object {
        // Firebase's documented limits: 40 chars for event and parameter
        // names, 100 for parameter values, 24 / 36 for user properties.
        const val MAX_NAME_LENGTH = 40
        const val MAX_VALUE_LENGTH = 100
        const val MAX_PROPERTY_NAME_LENGTH = 24
        const val MAX_PROPERTY_VALUE_LENGTH = 36
    }
}
