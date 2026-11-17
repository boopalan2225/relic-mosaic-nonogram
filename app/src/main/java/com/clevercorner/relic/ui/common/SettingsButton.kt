package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Open Settings", as a [CircleIconButton] in the gold-ring/hero-gradient
 * emblem material -- same ring as [BackButton], same reasoning for why its
 * on-colour is `heroOnSurface` rather than `textPrimary`.
 *
 * Pulled out of three near-identical inline `CircleIconButton(onSettings,
 * ...) { GearGlyph(...) }` calls (Museum, Archive, the puzzle header) into
 * one declaration -- the usual story when the same six lines show up a
 * third time.
 *
 * Deliberately absent from the Expedition map and the Home screen: the map
 * never carried a settings control (see `MapHeaderBand`), and Home draws
 * its own gear as part of its hero card rather than as header chrome.
 */
@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CircleIconButton(
        onClick = onClick,
        contentDescription = stringResource(R.string.cd_settings),
        modifier = modifier,
        background = heroSurfaceGradient(),
        borderWidth = FrameWidth,
        borderBrush = goldFrame(),
    ) {
        GearGlyph(RelicTheme.colors.heroOnSurface)
    }
}
