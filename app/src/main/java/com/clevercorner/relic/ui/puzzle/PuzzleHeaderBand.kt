package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.CenteredHeaderRow
import com.clevercorner.relic.ui.common.HeaderInset
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.Nameplate
import com.clevercorner.relic.ui.common.SettingsButton
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.paintedBandHeight
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The plot's nameplate: who you are digging, how far in, and the way out.
 *
 * ### The band
 *
 * The same [SceneryHeader] the map and Settings wear, full bleed. Back sits
 * on the left and Settings on the right, exactly where every other screen
 * keeps them, with the plot's name on a [Nameplate] between them and the
 * plot's number as its subtitle.
 *
 * The gear used to live in the toolbar, on the argument that a gear is
 * chrome and the painting is the subject. B decided consistency matters more:
 * a player who learned where Settings is on Daily Dig and the Museum should
 * find it in the same corner here. The trade-off is real and accepted -- this
 * band leans right onto the mosaic arch and the face (see
 * [HeaderScene.focusFor]), so the gear's corner is on the subject.
 *
 * ### The nameplate
 *
 * The title used to be cream type laid straight onto the painting, held
 * up by a scrim. That was legible only some of the time -- measured, it is
 * about 2.6:1 against the brighter pixels in dark theme and 1.3:1 in light,
 * where AA wants 4.5:1 -- and it was the softest mark in the band. It sits
 * on [Nameplate]: the same hero material and gold rule as the toolbar at the
 * other end of the screen, so it reads as a museum label screwed onto the
 * scene. The token pair carries the contrast outright instead of the scrim
 * negotiating it against whatever the painting is doing. (A translucent fill
 * was tried so the painting would show through, and B preferred it solid.)
 *
 * ### The plinth
 *
 * Progress and lives do not go on the painting either. They run along a
 * strip of plaque material under it, where gold reads clearly instead of
 * competing with a gold mosaic. See [ProgressSparkleBar] and [LivesRow].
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
 * way [com.clevercorner.relic.ui.common.PaintedScreenHeader] does, and the chrome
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
    onSettings: () -> Unit,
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
                PlotIdentity(title, plotLabel, onBack, onSettings)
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
 * Back, the plot's name, and Settings. The rest of the painting is painting.
 */
@Composable
private fun PlotIdentity(
    title: String,
    plotLabel: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    CenteredHeaderRow(
        modifier = Modifier
            .fillMaxSize()
            // The band paints behind the status bar; its controls must not.
            .statusBarsPadding()
            .padding(HeaderInset),
        leading = { BackButton(onBack) },
        trailing = { SettingsButton(onSettings) },
    ) {
        // As wide as its title and no wider: it is a label, and a label
        // stretched across the band would cover the face the painting is
        // *of*. Centred, like every other header title.
        Nameplate(title, subtitle = plotLabel)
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

private val ChromeInset = 12.dp

/** Breathing room above and below the course of tesserae. */
private val PlinthPadding = 6.dp

/** How far the plinth takes to run out into the page below it. */
private val PlinthFade = 22.dp
