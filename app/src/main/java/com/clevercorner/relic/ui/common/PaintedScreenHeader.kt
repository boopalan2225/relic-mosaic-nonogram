package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The painted band a utility screen (Settings, the Wallet) opens with: the
 * same half-excavated scene the Map and the Puzzle wear, Back on the left,
 * and the screen's name on a gold [Nameplate].
 *
 * It replaces a bare title on flat paper. Those screens were the only ones
 * left that did not look like they belonged to the same game as Home.
 *
 * The band bleeds behind the status bar, so a screen using it must be
 * declared `bleeds = true` in `RelicNavHost`, and must clear the bottom bars
 * itself -- see [safeBottomPadding]. The painting dissolves into [bottomFade]
 * at its foot rather than ending on an edge, for the reason recorded
 * on [PuzzleHeaderBand][com.clevercorner.relic.ui.puzzle.PuzzleHeaderBand]:
 * the band and the page are one space, not two objects.
 *
 * It is meant to be **pinned**: put it above the scrolling body, not inside
 * it, so the way back never scrolls out of reach. Pass the colour the body
 * opens with as [bottomFade] when that is not the page colour (the
 * expedition map's parchment).
 */
@Composable
fun PaintedScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    bottomFade: Color = RelicTheme.colors.background,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Decided here because this is the only scope that knows the width.
        // Painted ratio *plus* the status bar, as on the map: the band
        // paints behind the clock and no content may use that strip.
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val height = statusBar + paintedBandHeight(maxWidth, BandAspect, BandMinHeight, BandMaxHeight)

        SceneryHeader(
            scene = HeaderScene.EXPEDITION,
            height = height,
            // The clock sits on the painting; this keeps it readable.
            textScrim = true,
            bottomFade = bottomFade,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .padding(horizontal = ChromeInset, vertical = ChromeInset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackButton(onBack)
                // `fill = false`: a label as wide as its words, not a bar
                // across the face the painting is of.
                Nameplate(title, Modifier.weight(1f, fill = false))
            }
        }
    }
}

/**
 * Keeps a scrolling body above the gesture bar and the keyboard.
 *
 * What `safeDrawingPadding()` on the host did for every ordinary screen,
 * restricted to the bottom edge -- the top belongs to the painted header
 * and the sides are already handled per-destination.
 */
@Composable
fun Modifier.safeBottomPadding(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))

/**
 * The puzzle's proportions, not the map's 3.2: the band is pinned above a
 * scrolling list, and pinned chrome should cost as little of a small phone
 * as it can while still showing the painting.
 */
private const val BandAspect = 4.2f
private val BandMinHeight = 92.dp
private val BandMaxHeight: Dp = 120.dp
private val ChromeInset = 14.dp
