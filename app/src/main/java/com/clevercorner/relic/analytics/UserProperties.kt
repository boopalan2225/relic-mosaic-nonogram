package com.clevercorner.relic.analytics

import com.clevercorner.relic.data.save.Preferences

/**
 * Tells analytics who is playing, in terms of the settings they chose.
 *
 * Settings are the slow-changing traits worth segmenting every other report
 * by: "do dark-theme players finish more levels?", "do ad-free players
 * come back more?". Called whenever [Preferences] changes, so a flipped
 * switch re-labels the player from then on.
 */
fun AnalyticsTracker.describe(preferences: Preferences) {
    setUserProperty(UserProperties.THEME_MODE, preferences.themeMode.name.lowercase())
    setUserProperty(UserProperties.ADS_ENABLED, preferences.adsEnabled.toString())
    setUserProperty(UserProperties.AD_FREE_OWNER, preferences.adFreeOwned.toString())
    setUserProperty(UserProperties.SOLID_FILL, preferences.solidFillMode.toString())
}

/** Firebase caps user property names at 24 characters. */
object UserProperties {
    const val THEME_MODE = "theme_mode"
    const val ADS_ENABLED = "ads_enabled"
    const val AD_FREE_OWNER = "ad_free_owner"
    const val SOLID_FILL = "solid_fill"
}
