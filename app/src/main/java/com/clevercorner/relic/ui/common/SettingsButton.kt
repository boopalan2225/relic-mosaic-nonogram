package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Open Settings", as a [CircleIconButton] in the gold-ring/hero-gradient
 * emblem material -- same ring as [BackButton], same reasoning for why its
 * on-colour is `heroOnSurface` rather than `textPrimary`.
 *
 * One declaration shared by every screen that offers Settings, and always in
 * the header's right corner: Museum, Archive, Daily Dig, the expedition map
 * and the puzzle all put it in the same place.
 *
 * Deliberately absent from Home, which draws its own gear as part of its
 * hero card rather than as header chrome, and from Settings itself.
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
        // A size up from the glyph's own 18dp default: the gear is the one
        // piece of chrome players stare directly at before a tap rather
        // than skim past, and at 18dp inside a 44dp gold ring it read as an
        // afterthought rather than a control.
        GearGlyph(RelicTheme.colors.heroOnSurface, size = 22.dp)
    }
}
