package com.clevercorner.relic.data.save

import com.clevercorner.relic.domain.model.ClockReading
import com.clevercorner.relic.domain.model.PassDeadline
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
    /** Whether the banner and the between-levels video are shown. Rewarded ads are never affected. */
    val adsEnabled: Boolean,
    /** Owns the one-time ad-free purchase. */
    val adFreeOwned: Boolean,
    /** Has ad-free time banked from watching rewarded ads. */
    val passActive: Boolean,
    val soundEnabled: Boolean,
    val hapticsEnabled: Boolean,
    val solidFillMode: Boolean,
    /** The player's switch for local reminders. The system permission is a separate gate. */
    val remindersEnabled: Boolean,
)

/** The banked ad-free time, as the typed value the rest of the app reasons about. */
internal fun GameSaveDto.passDeadline() = PassDeadline(adFreePassUntilElapsedMs, adFreePassBootCount)

internal fun GameSaveDto.toPreferences(now: ClockReading): Preferences {
    val passActive = passDeadline().isActive(now)
    return Preferences(
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
        // Two ways to have no banner: own the purchase and switch ads off, or
        // have pass time banked. Nobody else can. This is the single place the
        // rule lives, so an old save with the switch off, or a tampered one,
        // simply shows ads. Evaluated when the save changes, so the moment time
        // runs out is a write -- see `AdFreeRepository.settleExpired` -- and
        // not something this function can notice by itself.
        adsEnabled = if (adFreeOwned) adsEnabled else !passActive,
        adFreeOwned = adFreeOwned,
        passActive = passActive,
        soundEnabled = soundEnabled,
        hapticsEnabled = hapticsEnabled,
        solidFillMode = solidFillMode,
        remindersEnabled = nudges.enabled,
    )
}
