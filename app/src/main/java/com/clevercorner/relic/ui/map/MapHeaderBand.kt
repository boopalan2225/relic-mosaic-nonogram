package com.clevercorner.relic.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.CategoryGlyph
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.HomeButton
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.common.descriptionRes
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.labelRes
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The painted band at the top of the map: where you are digging.
 *
 * It leads with the **category**, not the expedition. The expedition names
 * itself a few dp lower on the parchment, and repeating it here would waste
 * the one piece of chrome that can tell a player which of four very
 * different collections they have wandered into.
 *
 * Chrome is Back, and Home only when Home would do something Back does not.
 * Settings and the old info dialog are gone: Settings is one tap away
 * through Home's gear, and the "info" the dialog held -- the expedition's
 * field note -- is now permanently on the sheet below.
 */
@Composable
fun MapHeaderBand(
    category: ArtCategory,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // The band's height is decided here because this is the only scope
        // that knows how wide the screen is. It is the painted ratio *plus*
        // the status bar, not a single ratio of the whole thing: the band
        // bleeds behind the clock, and a plain ratio spends the first 40dp
        // of its height on a strip no content may use -- which is exactly
        // how the back button ended up sitting on top of the category
        // emblem on first run.
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val painted = (maxWidth / BandAspect).coerceIn(BandMinHeight, BandMaxHeight)
        val height = statusBar + painted

        SceneryHeader(
            scene = HeaderScene.EXPEDITION,
            height = height,
            // Mandatory wherever text sits on this painting. See [SceneryHeader].
            textScrim = true,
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
                if (onHome != null) HomeButton(onHome)
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(IdentityWidthShare)
                    .padding(start = ChromeInset, bottom = IdentityBottomInset),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryEmblem(category)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(category.labelRes()),
                        style = RelicTheme.type.displayTitle,
                        color = colors.onScenery,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(category.descriptionRes()),
                        style = RelicTheme.type.body,
                        color = colors.onScenery.copy(alpha = TaglineAlpha),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * The category's mark, in a gold-framed tile.
 *
 * The vector glyph rather than a painted emblem per category: four more
 * paintings to carry, each needing a light and a dark cut, to say something
 * the word beside it already says. The frame and the material are Home's,
 * so the tile reads as a piece of the same set of objects.
 */
@Composable
private fun CategoryEmblem(category: ArtCategory) {
    val shape = RoundedCornerShape(EmblemCorner)
    Box(
        modifier = Modifier
            .size(EmblemSize)
            .background(heroSurfaceGradient(), shape)
            .border(FrameWidth, goldFrame(), shape),
        contentAlignment = Alignment.Center,
    ) {
        CategoryGlyph(
            category = category,
            tint = RelicTheme.colors.heroOnSurface,
            size = EmblemGlyphSize,
        )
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

/** How much of the band's width the category block may use before the arch. */
private const val IdentityWidthShare = 0.58f

private val ChromeInset = 14.dp

/**
 * Clears the parchment sheet, which is pulled up over the band's foot, and
 * keeps the block off the back button stacked above it.
 */
private val IdentityBottomInset = 16.dp

private val EmblemSize = 44.dp
private val EmblemCorner = 13.dp
private val EmblemGlyphSize = 24.dp

/** The tagline sits a shade under the title without dropping below 4.5:1. */
private const val TaglineAlpha = 0.92f
