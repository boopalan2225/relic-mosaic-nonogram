package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.paintedBandHeight
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The plot's nameplate: who you are digging, how far in, and the way out.
 *
 * ### Why the medallion is gone
 *
 * This used to be a flat panel with the expedition's painting squeezed into
 * a 104dp arched medallion at the right -- and the settings button parked
 * directly on top of that medallion, covering most of the only picture in
 * the band. Shrinking the button would not have fixed it: a 44dp control
 * over a 104dp picture is always going to be *on the picture*.
 *
 * So the picture got bigger instead. The band is now the same
 * [SceneryHeader] the map wears, full bleed, and the one control left on
 * it is Back. Settings went down to the toolbar with the other controls,
 * for the same reason the medallion went: a gear is chrome, the painting
 * is the subject, and chrome does not get to sit on the subject when
 * there is a perfectly good row of hardware at the bottom of the screen.
 *
 * ### The plinth
 *
 * Progress and lives do not go on the painting either. They run along a
 * strip of plaque material under it, where gold reads clearly instead of
 * competing with a gold mosaic. See [ProgressSparkleBar] and [LivesRow].
 *
 * ### The nameplate
 *
 * The title used to be cream type laid straight onto the painting, held
 * up by a scrim. That is legible and entirely forgettable: the one thing
 * on the screen that says *which dig this is* was the softest mark in the
 * band. It now sits on [Nameplate] -- the same hero material and gold
 * rule as the toolbar at the other end of the screen -- so it reads as a
 * museum label screwed onto the scene rather than a caption floating over
 * it. The token pair carries the contrast outright, instead of the scrim
 * negotiating it against whatever the painting happens to be doing.
 *
 * ### No rule, no corners: the band *ends*, it does not stop
 *
 * The bottom of the plinth used to be clipped to rounded corners with a
 * gold rule stroked along them. Two things were wrong with that. The
 * path was built with both corner arcs sweeping the wrong way, so what
 * actually shipped was a gold hairline swooping diagonally across the
 * progress bar -- a plaque cannot have a cable through it. And even
 * drawn correctly it was the wrong idea: a hard gold edge is a seam
 * across the full width of the *page*, and this band and the page below
 * it are the same space seen at two depths, not two objects.
 *
 * So the band dissolves twice instead. The painting fades into the
 * plinth at its foot ([SceneryHeader]'s `bottomFade`), and the plinth
 * fades into the page below it ([PlinthFade]). Nothing draws a line
 * where the header ends, because nothing *should*: the eye should not be
 * able to find the join.
 *
 * The band bleeds behind the status bar -- see `bleedsPastSystemBars` in
 * `RelicNavHost` -- so its own height absorbs the status bar's the same
 * way [com.clevercorner.relic.ui.map.MapHeaderBand] does, and the chrome
 * row insets around it rather than the whole band.
 */
@Composable
fun PuzzleHeaderBand(
    title: String,
    plotLabel: String,
    progress: Float,
    found: Int,
    target: Int,
    livesRemaining: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Decided here because this is the only scope that knows how wide
        // the screen is. Shorter than the map's band on purpose: the map is
        // a place you look at, and this is a header over a puzzle that
        // wants every dp it can get.
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bandHeight = statusBar +
            paintedBandHeight(maxWidth, BandAspect, BandMinHeight, BandMaxHeight)

        Column(Modifier.fillMaxWidth()) {
            SceneryHeader(
                scene = HeaderScene.EXPEDITION,
                height = bandHeight,
                // Mandatory wherever text sits on this painting -- the
                // nameplate carries its own contrast, but the status bar
                // clock sitting in the top-left of the same painting does
                // not, and this is what keeps it readable.
                textScrim = true,
                // The painting ends in the plinth's own top colour, so the
                // two meet as one object rather than at a seam.
                bottomFade = colors.heroSurfaceHighlight,
            ) {
                PlotIdentity(title, plotLabel, onBack)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroSurfaceGradient())
                    .padding(horizontal = ChromeInset, vertical = PlinthPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LivesRow(livesRemaining)
                ProgressSparkleBar(
                    progress = progress,
                    found = found,
                    target = target,
                    modifier = Modifier.weight(1f),
                )
            }

            // The other end of the dissolve: the plinth's last colour
            // running out into whatever the page is painting at this
            // height. Transparent rather than a page token, so the page's
            // own gradient stays the single source of truth for it.
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(PlinthFade)
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.heroSurfaceDeep, Color.Transparent),
                        )
                    )
            )
        }
    }
}

/**
 * Back and the nameplate. The rest of the painting is painting.
 */
@Composable
private fun PlotIdentity(
    title: String,
    plotLabel: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxHeight()
            // The band paints behind the status bar; its controls must not.
            .statusBarsPadding()
            .padding(horizontal = ChromeInset, vertical = ChromeInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BackButton(onBack)
        // `fill = false` so the plate is as wide as its title and no
        // wider: it is a label, and a label stretched to the far edge of
        // the band would cover the face the painting is *of*.
        Nameplate(title, plotLabel, Modifier.weight(1f, fill = false))
    }
}

/**
 * The museum label: which dig this is, and how far through it you are.
 *
 * Cut from [heroSurfaceGradient] and ruled in [goldFrame], which is the
 * same hardware the toolbar is made of -- so the two ends of the screen
 * are visibly the same workshop. Opaque on purpose: the brief was that
 * the title was not highlighted enough, and a translucent plate over a
 * busy mosaic is exactly the half-measure that produced that complaint.
 *
 * Ink comes from [RelicColors.heroOnSurface] rather than `onScenery`,
 * because the type no longer sits on scenery. That pairing is the one
 * the hero material guarantees contrast against in both themes.
 */
@Composable
private fun Nameplate(
    title: String,
    plotLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(NameplateCorner)

    Column(
        modifier = modifier
            .clip(shape)
            .background(heroSurfaceGradient(), shape)
            .border(NameplateRule, goldFrame(), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.heroOnSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = plotLabel,
            style = MaterialTheme.typography.labelMedium,
            // Gold, not muted ink: it is the one number in the band that
            // says where you are in the expedition, and the plate has
            // room for exactly one accent.
            color = colors.gold,
            maxLines = 1,
        )
    }
}
/**
 * Shape of the painted part of the band, before the plinth is added.
 *
 * Flatter than the map's 3.2 because this band is working, not scene
 * setting -- and because the plinth below it costs height that the map's
 * band does not have to find. Clamped at both ends for the usual reason:
 * no billboards on tablets, no squeezed chrome on small phones.
 */
private const val BandAspect = 3.9f
private val BandMinHeight = 92.dp
private val BandMaxHeight: Dp = 124.dp

private val NameplateCorner = 14.dp
private val NameplateRule = 1.5.dp
private val ChromeInset = 12.dp

/** Breathing room above and below the course of tesserae. */
private val PlinthPadding = 9.dp

/** How far the plinth takes to run out into the page below it. */
private val PlinthFade = 22.dp
