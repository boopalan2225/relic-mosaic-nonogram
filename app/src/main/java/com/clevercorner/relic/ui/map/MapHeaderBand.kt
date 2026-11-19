package com.clevercorner.relic.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.common.paintedBandHeight
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The painted band at the top of the map: where you are digging.
 *
 * It leads with the **category**, not the expedition. The expedition names
 * itself a few dp lower on the parchment, and repeating it here would waste
 * the one piece of chrome that can tell a player which of four very
 * different collections they have wandered into.
 *
 * Chrome is Back, full stop. The compass Home button that used to share
 * this row is gone app-wide; Settings and the old info dialog were already
 * gone before that -- the "info" the dialog held, the expedition's field
 * note, is now permanently on the sheet below, and Settings has joined it
 * there rather than coming back up here. The band is cropped hard right
 * onto the arch and the face, so trailing chrome has nowhere to stand that
 * is not on top of the subject.
 */
@Composable
fun MapHeaderBand(
    category: ArtCategory,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // The band's height is decided here because this is the only scope
        // that knows how wide the screen is. It is the painted ratio *plus*
        // the status bar, not a single ratio of the whole thing: the band
        // bleeds behind the clock, and a plain ratio spends the first 40dp
        // of its height on a strip no content may use -- which is exactly
        // how the back button ended up sitting on top of the category
        // emblem on first run.
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val height = statusBar + paintedBandHeight(maxWidth, BandAspect, BandMinHeight, BandMaxHeight)

        SceneryHeader(
            scene = HeaderScene.EXPEDITION,
            height = height,
            // Mandatory wherever text sits on this painting. See [SceneryHeader].
            textScrim = true,
            // The painting ends by *becoming* the parchment below it rather
            // than stopping at an edge. The colour is the sheet's own
            // opening stop, so band and sheet meet on the same value and
            // read as one continuous surface -- which is the job the torn
            // top edge used to do badly.
            bottomFade = RelicTheme.colors.heroSurfaceHighlight,
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    // The band paints behind the status bar; its controls
                    // must not.
                    .statusBarsPadding()
                    .padding(start = ChromeInset, top = ChromeInset),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BackButton(onBack)
            }
        }
    }
}

/**
 * Shape of the *painted* part of the band, before the status bar is added.
 *
 * Taller than the painting's own 5:1, which is the entire point: the window
 * shows about a third of the ribbon's width at roughly three times the
 * size, so the mosaic arch is a subject rather than a detail. See
 * [HeaderScene.focusFor] for which third.
 *
 * Clamped at both ends so a tablet does not get a billboard and a small
 * phone still has room for the chrome and the category block.
 */
private const val BandAspect = 3.2f
private val BandMinHeight = 118.dp
private val BandMaxHeight: Dp = 168.dp

private val ChromeInset = 14.dp
