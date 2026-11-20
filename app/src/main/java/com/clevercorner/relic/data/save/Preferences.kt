package com.clevercorner.relic.data.save

import com.clevercorner.relic.ui.theme.ThemeMode

/**
 * Every player preference the UI reads, as one value.
 *
 * Read through `AppContainer.preferences`, a `StateFlow` that is `null` only
 * until the save file has been read once. The app does not compose any
 * screen before that (the splash is held instead), so no screen ever renders
 * against a *guessed* preference and then flips: a light-theme player on a
 * dark phone no longer gets one dark frame, an ad-free player no longer gets
 * an ad slot built and torn down, and Settings' switches no longer animate
 * from a default to the saved position as the screen slides in.
 */
data class Preferences(
    val themeMode: ThemeMode,
    val adsEnabled: Boolean,
    val soundEnabled: Boolean,
    val hapticsEnabled: Boolean,
    val solidFillMode: Boolean,
)

internal fun GameSaveDto.toPreferences(): Preferences = Preferences(
    themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
    adsEnabled = adsEnabled,
    soundEnabled = soundEnabled,
    hapticsEnabled = hapticsEnabled,
    solidFillMode = solidFillMode,
)
