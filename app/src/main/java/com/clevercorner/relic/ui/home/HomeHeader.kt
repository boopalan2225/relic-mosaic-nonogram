package com.clevercorner.relic.ui.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.RelicWordmark
import com.clevercorner.relic.ui.common.ScenePlacement
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The painted band at the top of Home: ruins, the wordmark over them, and
 * the settings gear.
 *
 * The band runs edge to edge and up behind the status bar, so the gear --
 * not the band -- carries the inset.
 *
 * The gear sits *on* the painting. That used to be ruled out on contrast
 * grounds, and the objection stands wherever the art is busy; it is
 * answered here rather than dodged. The corner it lands in is open sky in
 * both masters, and the control is an opaque bordered circle rather than a
 * bare glyph.
 */
@Composable
internal fun HomeHeader(onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors

    SceneryHeader(
        scene = HeaderScene.HOME,
        modifier = modifier,
        bandAspect = HomeBandAspect,
        // Bleeds to both screen edges, as the concept stages it, so there is
        // no corner to round.
        shape = RectangleShape,
        fadeTo = colors.homeHeaderFade,
        placement = if (RelicTheme.isDark) DarkScenePlacement else LightScenePlacement,
    ) {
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
 * Width:height of the painted band, measured on the full window -- it starts
 * behind the status bar, not below it.
 *
 * The concept gives its header zone the top 325px of a 644px-wide panel,
 * which is a 1.98:1 band and about 27% of the screen's height. Both masters
 * are nearer 1.55:1, so the band crops sky off the top rather than
 * inventing any -- sky being the one part of these scenes that can be
 * spared, and the reason [com.clevercorner.relic.ui.common.SceneryHeader]
 * anchors everything to the bottom.
 */
private const val HomeBandAspect = 1.98f

/**
 * Where the dark painting sits in its band. **Identity, deliberately.**
 *
 * The dark master is already framed correctly and is the regression
 * baseline for this screen: if a change to shared header code moves this
 * painting, the change is wrong. Stated as an explicit no-op rather than
 * left implicit, so the next person to tune the light side can see that the
 * dark side was considered and left alone on purpose.
 */
private val DarkScenePlacement = ScenePlacement.None

/**
 * Where the light painting sits in its band.
 *
 * The two home masters are 1.54 and 1.58 -- near enough that identical
 * containers look like they should produce identical framing, which is
 * exactly the trap. They are separately painted: the light scene's horizon
 * and arches sit higher in frame, so at identity it reads as a wider, more
 * distant shot than its midnight twin.
 *
 * A modest zoom with a nudge downward brings the arches to the same place in
 * the band. The zoom crops a little off each side; the arches stay whole,
 * which is the constraint that matters.
 *
 * These are the direction's opening values, picked by eye against the
 * concept. They are a starting point to be settled by screenshot overlay on
 * a real device, not by another round of guessing -- which is why they are
 * two named constants in one place rather than magic numbers inline.
 */
private val LightScenePlacement = ScenePlacement(scale = 1.09f, offsetY = 10.dp)

/**
 * Gap between the status bar and the top of the wordmark.
 *
 * Top-anchored rather than centred in the band: the mark has to clear the
 * status bar and the gear by a fixed amount, and centring made that gap a
 * function of band height, so it changed every time the aspect was touched.
 */
private val WordmarkTopInset = 12.dp

/** Horizontal and vertical inset of the gear from the band's top-right corner. */
private val SettingsInset = 16.dp
