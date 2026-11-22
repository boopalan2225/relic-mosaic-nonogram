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
import com.clevercorner.relic.ui.adfree.AdFreeTimerPill
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.CoinPurse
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
 * bare glyph. The purse opposite it answers the same objection the same
 * way: an opaque, gold-ruled chip, in the other patch of open sky.
 *
 * @param height how much of the scene this header stands in front of.
 * @param coins the purse, shown here because Home is where a player asks
 *   "can I afford to skip ahead yet?" before going looking for somewhere
 *   to spend it.
 */
@Composable
internal fun HomeHeader(height: Dp, coins: Int, onOpenCoins: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height)) {
        RelicWordmark(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = WordmarkTopInset),
        )
        // Opposite the purse, in the other open patch of sky. Draws nothing
        // unless ad-free time is banked, so Home is exactly as it was without it.
        AdFreeTimerPill(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(PurseInset),
        )
        CoinPurse(
            coins = coins,
            onClick = onOpenCoins,
            shimmer = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(PurseInset),
        )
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

/** Horizontal and vertical inset of the purse from the band's top-right corner. */
private val PurseInset = 16.dp
