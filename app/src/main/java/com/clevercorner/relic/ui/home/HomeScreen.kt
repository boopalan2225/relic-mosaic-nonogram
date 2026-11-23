package com.clevercorner.relic.ui.home

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.activity.compose.ReportDrawnWhen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.rememberChromePainter
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.common.FrameInset
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.update.LocalAppUpdates
import com.clevercorner.relic.update.banner
import com.clevercorner.relic.ui.common.InnerRuleWidth
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.innerHighlight
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.update.UpdateBannerSlot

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
    onOpenCoins: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Tells the system when Home is genuinely usable, not merely drawn:
    // logcat's "Fully drawn" line (time to full display) is the startup
    // metric that matters here, next to "Displayed" (time to first frame).
    ReportDrawnWhen { !state.isLoading }
    val summary = state.current
    // Only HomeSections draws the banner, so only then does Home make room for it.
    val updateShowing = summary != null && LocalAppUpdates.current.state.banner != null

    BoxWithConstraints(modifier.fillMaxSize()) {
        val scenery = if (RelicTheme.isDark) DarkScenery else LightScenery
        val pathway = if (RelicTheme.isDark) DarkPathway else LightPathway

        // Both pieces of art are drawn at the screen's full width, so their
        // heights follow from their own ratios. Nothing is cropped.
        val sceneryHeight = maxWidth / scenery.aspect
        val pathwayHeight = maxWidth / pathway.aspect

        // While an update banner is showing, the content rides up over the
        // empty road at the foot of the painting instead of starting below
        // all of it. The art is its own layer, sized to its full height, so
        // nothing is cropped or moved: the cards simply start sooner. A share
        // of the header, not a fixed number, so it covers the same patch of
        // road on a narrow phone as on a wide one. Without it a banner pushes
        // the Settings door off the bottom of the screen.
        val headerHeight = sceneryHeight * scenery.sceneFraction
        val updateLift by animateDpAsState(
            targetValue = if (updateShowing) headerHeight * UpdateLiftShare else 0.dp,
            animationSpec = if (rememberMotionEnabled()) tween(UpdateLiftMillis) else snap(),
            label = "updateLift",
        )
        val scroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    homeGround(
                        sceneryBottom = sceneryHeight / maxHeight,
                        pathwayTop = 1f - pathwayHeight / maxHeight,
                    )
                )
        ) {
            HomeScenery(scenery, scroll)
            HomePathway(pathway)

            // Worked out once, here, because only this scope knows how wide
            // the content column is. Handing the number down beats letting
            // each card interrogate the screen for itself. Qualified
            // receiver: the plain `maxWidth` in here belongs to the Box
            // above, which has no constraints to offer.
            val shortcutSide =
                (this@BoxWithConstraints.maxWidth - OuterMargin * 2 - ShortcutGap) / 2

            Column(
                Modifier
                    .fillMaxSize()
                    // Overflow scrolls instead of being cut off. At the
                    // reference viewport nothing moves; at a 2.0 font scale
                    // the page becomes scrollable and stays legible. The
                    // one-screen composition is worth a great deal, but not
                    // more than being able to read the screen.
                    .verticalScroll(scroll),
            ) {
                // Only the *painted* part of the scenery is reserved. In
                // dark mode the file carries on for another 190-odd dp of
                // flat colour behind the hero card, which is exactly what
                // it was painted to do.
                HomeHeader(
                    height = headerHeight - updateLift,
                    coins = state.coins,
                    onOpenCoins = onOpenCoins,
                )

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
                        onSettings = onSettings,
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
    onSettings: () -> Unit,
) {
    val colors = RelicTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OuterMargin)
            .padding(top = HeaderToCardGap),
    ) {
        // Nothing, not even a gap, until an update exists. The next thing down
        // is a card whose ribbon hangs over its top edge, so the gap is the
        // same "room before a ribbon" that sits above this banner, which keeps
        // the two cards evenly spaced from the header and from each other.
        UpdateBannerSlot(Modifier.padding(bottom = HeaderToCardGap))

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

        Spacer(Modifier.height(16.dp))

        // Settings option styled as a gold-framed pill button matching the expedition CTA aesthetic
        HomeSettingsButton(
            onClick = onSettings,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        // Room for the pathway's stones beneath the doors and settings, and the gesture
        // bar beneath those. Padding **outside** the height, so the two add
        // up -- the other order would have the inset eat into the clearance
        // and quietly leave the doors sitting on the stones.
        Spacer(Modifier.navigationBarsPadding().height(PathwayClearance))
    }
}

/**
 * A gold-framed pill for Settings, cut from the same material as the cards
 * above it -- [heroSurfaceGradient] rather than a flat fill, so it belongs
 * to the same set of objects rather than merely borrowing their colour.
 */
@Composable
private fun HomeSettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .clip(shape)
            .background(heroSurfaceGradient())
            .border(FrameWidth, goldFrame(), shape)
            .padding(FrameInset)
            .border(InnerRuleWidth, innerHighlight(), shape)
            // Clip again, now that the padding has shrunk the bounds: the
            // ripple fills the clickable's own (inset, rectangular) area and
            // is only shaped by a clip above it. The outer clip is too far
            // out to round it.
            .clip(shape)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GearGlyph(
            tint = colors.heroOnSurfaceMuted,
            size = 16.dp,
        )
        Text(
            text = stringResource(R.string.settings_title),
            style = RelicTheme.type.actionLabel,
            fontWeight = FontWeight.Bold,
            color = colors.heroOnSurface,
        )
    }
}

/**
 * One of the two home backdrops, and the facts about it the layout needs
 * but cannot see.
 *
 * The two masters are not the same kind of picture, which is the thing
 * three previous attempts kept trying to paper over:
 *
 * - Light is a conventional landscape, 1.54:1, painted edge to edge.
 * - Dark is a **portrait**, 0.91:1, whose top 57.5% is the painting and
 *   whose bottom 42.5% is flat colour. It was authored as a whole-screen
 *   backdrop: the scene at the top, then ground for content to sit on.
 *
 * Forcing that second image into a landscape band could only ever be done
 * by throwing most of it away. So neither is cropped; each is drawn at its
 * own full height, and [sceneFraction] tells the layout how much of it the
 * eye reads as a header.
 *
 * @param aspect width:height of the file.
 * @param sceneFraction the share of the file that is painted scene rather
 *   than flat ground. Measured by scanning each row for colour variation,
 *   not estimated.
 */
private data class HomeSceneryArt(
    @param:DrawableRes val res: Int,
    val aspect: Float,
    val sceneFraction: Float,
)

private val LightScenery = HomeSceneryArt(R.drawable.header_home_light, 1419f / 921f, 1f)
private val DarkScenery = HomeSceneryArt(R.drawable.header_home_dark, 1199f / 1312f, 0.575f)

/**
 * The painted scene at the top, uncropped.
 *
 * Full width, top-aligned, natural height -- 267dp in light and 451dp in
 * dark on a 412dp phone. It is a layer rather than a row in the column
 * precisely so those two numbers are allowed to differ while the content
 * below them starts in the same place.
 *
 * It travels with the scroll, so the wordmark never slides off its own
 * backdrop. Note that this is a `graphicsLayer` on an `Image` -- the exact
 * combination that broke the previous three attempts. It is safe *here*
 * only because nothing is cropped: the layer is the painting's full size,
 * so `Image`'s internal `clipToBounds()` has nothing to cut, and moving
 * the node moves the whole picture. It was never safe when the node was a
 * window onto a larger painting.
 *
 * Nothing is drawn over it. The old fade overlay is gone: the page
 * continues underneath in the exact colour the file ends on, so there is
 * nothing left to dissolve.
 */
@Composable
private fun BoxScope.HomeScenery(art: HomeSceneryArt, scroll: ScrollState) {
    Image(
        painter = rememberChromePainter(art.res),
        // Decorative. It sits behind the wordmark, and "painting of some
        // ruins" helps nobody.
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .graphicsLayer { translationY = -scroll.value.toFloat() },
    )
}

/**
 * One of the two pathway files and the one fact about it that the layout
 * needs but cannot see.
 *
 * The files are **trimmed to their painted area**. The originals shipped as
 * rounded rectangles with 9-13px of transparent margin on the left, right
 * and bottom, so the page showed through as a strip down each side with
 * rounded corners and the stones never reached the screen edges. They are
 * now cropped inside those corners (14px left, 11px right, 30px bottom of
 * the 737x283 / 760x288 originals), so full width really is full width. If
 * the art is repainted, trim it the same way rather than compensating in
 * code.
 *
 * @param aspect width:height of the file, so its rendered height can be
 *   known before it is measured.
 */
private data class PathwayArt(
    @param:DrawableRes val res: Int,
    val aspect: Float,
)

private val LightPathway = PathwayArt(R.drawable.pathway_light, 712f / 253f)
private val DarkPathway = PathwayArt(R.drawable.pathway_dark, 735f / 258f)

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
private fun HomePathway(art: PathwayArt) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Image(
            painter = rememberChromePainter(art.res),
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
 * Home's background: the colour the scenery ends on, carried down the page
 * and handed over to the pathway.
 *
 * ### The stops are geometry, not taste
 *
 * Both ends of this gradient have a *job*: meet the painting above and the
 * painting below on exactly their own colour, so neither has a visible
 * edge. That only works if the colour changes where the paintings actually
 * end -- which depends on the screen, because both are sized from its
 * width. So the two fractions are passed in rather than guessed, and the
 * hand-tuned constants are only the blend distances.
 *
 * In dark mode the first two stops are the *same colour*, because the dark
 * master already ends in a flat navy wash and the page simply continues
 * it. There is no transition to hide; the page and the painting are one
 * surface from the status bar down to the pathway's blend. That is the
 * whole point of an asset authored as a full-screen backdrop, and it is
 * why the dark body is no longer a separate teal.
 *
 * @param sceneryBottom where the scenery's lower edge falls, 0..1.
 * @param pathwayTop where the pathway art's upper edge falls, 0..1.
 */
@Composable
private fun homeGround(sceneryBottom: Float, pathwayTop: Float): Brush {
    val colors = RelicTheme.colors

    val sceneryEnd = sceneryBottom.coerceIn(0f, 1f)
    val bodyStart = (sceneryEnd + SceneryBlend).coerceAtMost(1f)
    val bodyEnd = (pathwayTop - FooterBlend).coerceIn(bodyStart, 1f)

    return Brush.verticalGradient(
        0f to colors.pageCrown,
        sceneryEnd to colors.pageCrown,
        bodyStart to colors.pageSurface,
        bodyEnd to colors.pageSurface,
        1f to colors.pageGround,
    )
}

/** How far below the scenery its closing colour takes to become the body. */
private const val SceneryBlend = 0.10f

/** How far above the pathway the body starts becoming the footer ground. */
private const val FooterBlend = 0.08f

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

/**
 * How much of the header the content rides up over while an update banner
 * shows: the empty road at the foot of the painting, below the wordmark and
 * the arches. A fifth keeps the banner's ribbon on sand on both masters; any
 * more starts to cover the lake.
 */
private const val UpdateLiftShare = 0.2f
private const val UpdateLiftMillis = 300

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
