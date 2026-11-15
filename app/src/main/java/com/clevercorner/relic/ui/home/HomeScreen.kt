package com.clevercorner.relic.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Home: a painted landing page. Ruins and wordmark at the top, the one
 * expedition that matters in the middle, two doors out at the bottom, and a
 * stone pathway underfoot.
 *
 * **It is one scene, not a picture on a page.** The banner dissolves into
 * its own sampled edge colour, that colour settles into a parchment (or
 * midnight-teal) body, and the body deepens again into the ground the
 * pathway stands on. Three bands, one gradient, no seams. Home is also the
 * only screen that paints past the system bars, so the sky runs behind the
 * clock and the stones behind the gesture bar; the controls inset
 * themselves instead.
 *
 * This file **orchestrates**: background, insets, scrolling, and where the
 * three sections sit. Component-specific constants live with their
 * components -- [HomeHeader], [CurrentExpeditionCard], [HomeShortcutsRow] --
 * which is the arrangement that stops a landing screen from becoming a long
 * pile of other people's padding.
 *
 * Deliberately not a `LazyColumn`: this is a dashboard of three fixed
 * things, not a feed. Everything that was not one of those things has been
 * taken off it -- the three-up shortcut row became two painted doors, the
 * "Recovered Relics" shelf went to the Museum where the shelf already is,
 * the About dialog went to Settings where the same paragraph already lives,
 * and the bottom tab bar went away entirely. Daily Dig and Museum *are* the
 * navigation now, which is why they are the size of doors rather than tabs.
 */
@Composable
fun HomeScreen(
    viewModel: CatalogViewModel,
    onOpenExpedition: (String) -> Unit,
    onViewInMuseum: (String) -> Unit,
    onDailyDig: () -> Unit,
    onMuseum: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val summary = state.current

    Box(modifier.fillMaxSize().background(homeGround())) {
        HomePathway()

        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Worked out once, here, because only this scope knows how wide
            // the content column is. Handing the number down beats letting
            // each card interrogate the screen for itself.
            val shortcutSide = (maxWidth - OuterMargin * 2 - ShortcutGap) / 2

            Column(
                Modifier
                    .fillMaxSize()
                    // Overflow scrolls instead of being cut off. At the
                    // reference viewport nothing moves; at a 2.0 font scale
                    // the page becomes scrollable and stays legible. The
                    // one-screen composition is worth a great deal, but not
                    // more than being able to read the screen.
                    .verticalScroll(rememberScrollState()),
            ) {
                HomeHeader(onSettings = onSettings)

                when {
                    state.isLoading -> HomeMessage { CircularProgressIndicator() }

                    summary == null -> HomeMessage {
                        Text(
                            text = stringResource(R.string.home_empty),
                            // textPrimary, not textSecondary: this is the
                            // one string that sits directly on the page
                            // body, where the muted colour misses 4.5:1.
                            color = RelicTheme.colors.textPrimary,
                            style = RelicTheme.type.body,
                        )
                    }

                    else -> HomeSections(
                        summary = summary,
                        cache = viewModel.artwork,
                        shortcutSide = shortcutSide,
                        onOpenExpedition = onOpenExpedition,
                        onViewInMuseum = onViewInMuseum,
                        onDailyDig = onDailyDig,
                        onMuseum = onMuseum,
                    )
                }
            }
        }
    }
}

/**
 * The hero card and the two doors, under the painted band.
 *
 * ### On the spacing
 *
 * The slack on a tall screen used to be absorbed by one weighted `Spacer`
 * between the card and the doors. That has been replaced by a fixed gap,
 * for two reasons. The honest one: a weighted child measures to **zero**
 * inside a scrolling column, because the column's height is unbounded and
 * there is no "remaining space" to take a share of -- so the old trick and
 * the new scrolling could not have coexisted anyway.
 *
 * The better one: a weighted gap means the distance between the two most
 * important objects on the screen is decided by the device, which is how a
 * 14dp gutter on one phone becomes a 90dp canyon on another. A fixed gap
 * puts the slack at the foot of the column instead, which is exactly where
 * the pathway art is waiting to fill it.
 */
@Composable
private fun HomeSections(
    summary: ExpeditionSummary,
    cache: ArtImageCache,
    shortcutSide: Dp,
    onOpenExpedition: (String) -> Unit,
    onViewInMuseum: (String) -> Unit,
    onDailyDig: () -> Unit,
    onMuseum: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OuterMargin)
            .padding(top = HeaderToCardGap),
    ) {
        CurrentExpeditionCard(
            summary = summary,
            cache = cache,
            onContinue = onOpenExpedition,
            onViewInMuseum = onViewInMuseum,
        )

        Spacer(Modifier.height(SectionGap))

        HomeShortcutsRow(
            minSide = shortcutSide,
            onDailyDig = onDailyDig,
            onMuseum = onMuseum,
        )

        // Room for the pathway's stones beneath the doors, and the gesture
        // bar beneath those. Padding **outside** the height, so the two add
        // up -- the other order would have the inset eat into the clearance
        // and quietly leave the doors sitting on the stones.
        Spacer(Modifier.navigationBarsPadding().height(PathwayClearance))
    }
}

/**
 * The stone path at the foot of the scene.
 *
 * Behind the content, anchored to the bottom, drawn at its own aspect
 * ratio, and allowed to run under the gesture bar -- it is scenery, and
 * scenery that stops politely above a system inset looks like a bug. Its
 * upper edge is transparent, so it blends into the footer ground rather
 * than requiring the whole page to be painted its colour.
 *
 * It does **not** scroll with the content. It is the ground the scene
 * stands on, not an item in it.
 */
@Composable
private fun HomePathway() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Image(
            painter = painterResource(
                if (RelicTheme.isDark) R.drawable.pathway_dark else R.drawable.pathway_light
            ),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Loading and empty states: one centred thing where the cards would be.
 *
 * A minimum height rather than a weight, for the same reason the gutter is
 * not weighted -- there is no remaining space to claim a share of inside a
 * scrolling column.
 */
@Composable
private fun HomeMessage(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MessageMinHeight)
            .padding(bottom = PathwayClearance),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Home's background: the header's fade colour at the top, the body through
 * the middle, the footer ground at the foot.
 *
 * One colour used to do all three jobs, and filling an entire screen with a
 * value sampled from a sunset-lit horizon is what made light mode read as
 * peach rather than parchment. The stops are deliberately unhurried: the
 * transition's whole purpose is that no band ever announces where it
 * begins.
 */
@Composable
private fun homeGround(): Brush {
    val colors = RelicTheme.colors
    return Brush.verticalGradient(
        0f to colors.homeHeaderFade,
        0.30f to colors.homeBodySurface,
        0.80f to colors.homeBodySurface,
        1f to colors.homeFooterGround,
    )
}

/**
 * Outer margin either side of the content column.
 *
 * The concept leaves 20-26px on a 644px panel, so the hero card spans about
 * 94% of the screen. Fixed dp rather than a percentage: a margin's job is
 * keeping content off the glass, and that distance does not become more
 * generous on a wider phone -- the content does.
 */
private val OuterMargin: Dp = 16.dp

/** Gap between the painted band and the hero card's ribbon. */
private val HeaderToCardGap = 10.dp

/** Gutter between the hero card and the two doors. */
private val SectionGap = 18.dp

/** Vertical room the loading and empty states stand in. */
private val MessageMinHeight = 240.dp

/**
 * Room the doors leave for the pathway below them, before the gesture inset.
 *
 * Tuned against the art, not guessed: the pathway's stones begin around 40%
 * down a frame that renders about 140dp tall on a phone, so this keeps the
 * cards clear of the stone while letting their lower corners sit among its
 * foliage.
 */
private val PathwayClearance = 40.dp
