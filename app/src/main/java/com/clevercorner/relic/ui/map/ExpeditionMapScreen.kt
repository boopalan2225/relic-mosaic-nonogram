package com.clevercorner.relic.ui.map

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.adfree.AdFreeTimerPill
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.ui.common.PaintedScreenHeader
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The expedition map: a painted band, a sheet of parchment, the dig, one
 * action, and a shelf of where to dig next.
 *
 * ### What this screen is not any more
 *
 * It used to be a chrome row of four circular buttons over a labelled
 * progress bar, a canvas, a Material button and a reward teaser. Everything
 * on it was a separate object with its own opinion about spacing. The
 * concept stages it as a single scene instead, and the composition here is
 * that scene in four parts, in reading order:
 *
 * 1. [PaintedScreenHeader] -- which collection this dig belongs to. Pinned:
 *    only the parchment below it scrolls, exactly as on Settings.
 * 2. [ExpeditionTitleBlock] -- which dig this is, and what it is of.
 * 3. [ExpeditionMap] -- the dig itself, and the only thing that matters.
 * 4. [DigProgressRail] -- how far out of the ground it is, and the bonus
 *    waiting at the end of it.
 * 5. One [PrimaryActionPill], then [ExpeditionFilmstrip] for where to go
 *    next -- skipped while the ad banner is showing, see below.
 *
 * * There is no ad slot here: `RelicNavHost` owns the app's single banner, so
 * the dashed rectangle at the foot of the concept already exists and adding
 * a second one would break the "one slot" rule the nav host enforces.
 *
 * That banner *does* reach down into this screen's say, though: when it is
 * showing, the filmstrip hides. The two are both "more to see" shelves
 * competing for the same cramped strip below the fold, and the ad is the
 * one `RelicNavHost` already committed to rendering -- stacking the
 * filmstrip under it would turn "one slot" into two clutter rows.
 */
@Composable
fun ExpeditionMapScreen(
    viewModel: ExpeditionMapViewModel,
    onDig: (PlotCoord) -> Unit,
    onOpenExpedition: (String) -> Unit,
    onOpenMuseum: () -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit,
    /** Whether `RelicNavHost`'s ad banner is showing under this screen. */
    adsVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    // The parchment's own foot, continued -- *not* the app's page colour.
    //
    // Whatever is left below the sheet (a tall phone, a small font scale,
    // or the ad banner failing to fill and handing this screen its height
    // back) used to be flat `background`, which in dark is navy against a
    // teal sheet: a hard line across the screen with nothing on either
    // side of it to justify the change. A page *ramp* was tried here first
    // and has the same flaw for the same reason -- the problem was never
    // that the fill was flat, it was that it was a different colour from
    // the thing it met. Ending on the sheet's own last stop means the
    // sheet simply runs to the bottom of the screen, at any height.
    Box(modifier.fillMaxSize().background(colors.heroSurfaceDeep)) {
        // Hoisted to a local rather than re-read as `state.error!!` inside
        // the branch. `state` is a `by`-delegated property, so every
        // mention of it is a fresh read of the State; the `!!` was safe
        // only because snapshot isolation happens to freeze the value for
        // the duration of one composition. That is a guarantee about the
        // runtime, not about this code, and it is not one worth leaning on.
        val error = state.error
        when {
            error != null -> MapMessage { Text(
                text = error,
                style = RelicTheme.type.body,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            ) }

            state.isLoading -> MapMessage { CircularProgressIndicator() }

            else -> MapContent(
                state = state,
                cache = viewModel.artwork,
                onPlotTap = viewModel::selectPlot,
                onDig = onDig,
                onOpenExpedition = onOpenExpedition,
                onOpenMuseum = onOpenMuseum,
                onSettings = onSettings,
                onBack = onBack,
                adsVisible = adsVisible,
            )
        }
    }
}

@Composable
private fun MapContent(
    state: MapUiState,
    cache: ArtImageCache,
    onPlotTap: (PlotCoord) -> Unit,
    onDig: (PlotCoord) -> Unit,
    onOpenExpedition: (String) -> Unit,
    onOpenMuseum: () -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit,
    adsVisible: Boolean,
) {
    val expedition = state.expedition ?: return
    val progress = state.progress ?: return

    Column(Modifier.fillMaxSize()) {
        // Pinned, like Settings: the way back never scrolls out of reach,
        // and the painting stays put as the dig moves under it. The foot
        // fades into the sheet's own opening colour, so the band and the
        // parchment read as one surface rather than a band and an object.
        PaintedScreenHeader(
            title = expedition.category.title,
            onBack = onBack,
            bottomFade = RelicTheme.colors.heroSurfaceHighlight,
            onSettings = onSettings,
        )

        // Only this part scrolls. Overflow scrolls rather than being cut
        // off: at the reference viewport nothing moves; at a 2.0 font scale
        // the sheet grows and the page becomes scrollable, which is worth
        // more than keeping the composition on one screen.
        //
        // The box is here for its height: the map is sized as a share of what
        // is *visible*, and inside a scrolling column the only height on offer
        // is infinite.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val maxMapHeight = maxHeight * MapHeightShare
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }),
            ) {
                ParchmentSheet {
                    // One gutter, declared once. The filmstrip is the single child
                    // that does not take it, because it has to reach both edges.
                    val gutter = Modifier.padding(horizontal = SheetGutter)
                    val artworkRatio = expedition.grid.columns.toFloat() / expedition.grid.rows

                    // The ad-free timer sits beside the title, where the eye lands
                    // first. It draws nothing unless time is banked.
                    Row(
                        modifier = gutter.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        ExpeditionTitleBlock(
                            title = expedition.title,
                            note = expedition.note,
                            modifier = Modifier.weight(1f),
                        )
                        AdFreeTimerPill()
                    }

                    // The slab gets the artwork's own shape rather than a share
                    // of the screen -- expeditions range from 2:3 to 6:5, and a
                    // fixed box would letterbox most of them -- but never more
                    // than [MapHeightShare] of the visible height. Full width
                    // made a 4x6 map one and a half screens' widths tall: the
                    // painting alone ate over half the screen and pushed the
                    // progress and the dig button to the fold. Capping the
                    // *width* by the height keeps the ratio exact, so an odd
                    // shape costs margin, never a crop.
                    Box(modifier = gutter.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        ExpeditionMap(
                            expedition = expedition,
                            progress = progress,
                            artwork = state.artwork,
                            onPlotTap = onPlotTap,
                            modifier = Modifier
                                .widthIn(max = maxMapHeight * artworkRatio)
                                .fillMaxWidth()
                                .aspectRatio(artworkRatio),
                        )
                    }

                    DigProgressRail(
                        restored = state.restoredCount,
                        total = state.plotCount,
                        bonus = CoinEconomy.ExpeditionBonus,
                        modifier = gutter,
                    )

                    PrimaryActionPill(
                        label = stringResource(
                            when {
                                state.isExpeditionComplete -> R.string.map_expedition_complete
                                state.restoredCount == 0 -> R.string.map_start_digging
                                else -> R.string.map_continue_digging
                            }
                        ),
                        onClick = { state.selectedPlot?.let(onDig) },
                        enabled = state.canDig,
                        modifier = gutter,
                        // The action teal, not the card material: on Home this pill
                        // sits on the page and borrows the doors' parchment, but
                        // here it sits *on* that parchment and needs to be the one
                        // thing on the sheet that is obviously a control.
                        fill = PillFill.ACTION,
                    )

                    // Hidden, not just skipped visually: with the ad banner already
                    // claiming this same real estate below the fold, a composed-but-
                    // invisible filmstrip would still eat the scroll and talkback
                    // order for a shelf nobody can see.
                    if (!adsVisible) {
                        ExpeditionFilmstrip(
                            shelf = state.shelf,
                            moreInMuseum = state.moreInMuseum,
                            cache = cache,
                            onOpen = onOpenExpedition,
                            onOpenMuseum = onOpenMuseum,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The most of the visible height the excavation may take.
 *
 * Chosen so the title above and the progress rail and dig button below stay
 * on screen with it at the tallest ratio (4x6): the map is the star, but a
 * map that pushes the one button that matters off the page is not helping it.
 */
private const val MapHeightShare = 0.52f

@Composable
private fun MapMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
