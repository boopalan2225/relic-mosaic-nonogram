package com.clevercorner.relic.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.RelicWordmark
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The wordmark and the settings gear, over the top of the painted scene.
 *
 * **This draws no scenery.** It used to, and that was the mistake behind
 * three failed attempts at fitting the dark backdrop. The painting is now a
 * layer of its own in [HomeScreen], sized to its own full height, and this
 * is a transparent box reserving the part of it that the eye reads as a
 * header -- see [HomeSceneryArt.sceneFraction].
 *
 * Separating the two is what lets the dark backdrop be 451dp tall while the
 * content below it starts at 259dp. As one component it had to be both, and
 * it could only ever be one.
 *
 * The gear sits *on* the painting. That used to be ruled out on contrast
 * grounds, and the objection stands wherever the art is busy; it is
 * answered here rather than dodged. The corner it lands in is open sky in
 * both masters, and the control is an opaque bordered circle rather than a
 * bare glyph.
 *
 * @param height how much of the scene this header stands in front of.
 */
@Composable
internal fun HomeHeader(height: Dp, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors

    Box(modifier.fillMaxWidth().height(height)) {
        RelicWordmark(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = WordmarkTopInset),
        )

        // The drawn circle is 44dp, which the concept matches at roughly 7%
        // of panel width -- and which is under the 48dp a finger needs. No
        // explicit sizing here to fix that: Material 3's `IconButton`
        // already expands its touch target to the platform minimum via
        // `LocalMinimumInteractiveComponentSize`, so forcing a 48dp box
        // around it would only inflate the visible disc.
        CircleIconButton(
            onClick = onSettings,
            contentDescription = stringResource(R.string.cd_settings),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(SettingsInset),
        ) {
            GearGlyph(colors.textPrimary)
        }
    }
}

/**
 * Gap between the status bar and the top of the wordmark.
 *
 * Top-anchored rather than centred: the mark has to clear the status bar
 * and the gear by a fixed amount, and centring made that gap a function of
 * the scene's height, which differs between the two masters.
 */
private val WordmarkTopInset = 10.dp

/** Horizontal and vertical inset of the gear from the band's top-right corner. */
private val SettingsInset = 16.dp
