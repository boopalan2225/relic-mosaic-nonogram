package com.clevercorner.relic.ui.catalog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.CrossGlyph
import com.clevercorner.relic.ui.common.rememberFullArtwork
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlin.math.abs

/** Tilt of a page at the far edge of the carousel, in degrees. */
private const val MAX_TILT_DEGREES = 14f
private const val SIDE_PAGE_SCALE = 0.86f
private const val SIDE_PAGE_ALPHA = 0.55f

/** Dark enough that the museum's own header never competes with the gallery's controls. */
private const val SCRIM_ALPHA = 0.9f

/** Room either side of the focused card, where its neighbours peek in. */
private val CARD_MARGIN = 28.dp
private val CARD_PADDING = 16.dp

/** The artwork never takes more than this share of the window's height. */
private const val ART_MAX_HEIGHT_SHARE = 0.36f

/** Never smaller than this, however large the text or short the window. */
private val MIN_ART_SIDE = 96.dp

/** Keeps the card a card on a tablet instead of a billboard. */
private val MAX_CARD_WIDTH = 520.dp

/** Room the card always leaves above and below for the top bar and the dots. */
private val GALLERY_CHROME_HEIGHT = 96.dp

/** A card is never squeezed below this, even in a very short landscape window. */
private val MIN_CARD_HEIGHT = 160.dp

/** How tall the "there is more below" fade is. */
private val SCROLL_FADE_HEIGHT = 44.dp

/**
 * Everything about the card that depends on the window it is shown in.
 *
 * Measured from the dialog's own constraints, not from the screen's size:
 * the dialog window is shorter than the screen by the system bars, and
 * sizing from the screen let a tall card ride up into the counter.
 */
private class CardMetrics(val sidePadding: Dp, val artSide: Dp, val maxHeight: Dp)

private fun cardMetrics(width: Dp, height: Dp, fontScale: Float): CardMetrics {
    val sidePadding = maxOf(CARD_MARGIN, (width - MAX_CARD_WIDTH) / 2)
    val cardInner = width - sidePadding * 2 - CARD_PADDING * 2
    // Bigger text needs more of the card, so the picture gives way first.
    val artCap = height * ART_MAX_HEIGHT_SHARE / fontScale.coerceIn(1f, 2f)
    return CardMetrics(
        sidePadding = sidePadding,
        artSide = minOf(cardInner, artCap).coerceAtLeast(MIN_ART_SIDE),
        maxHeight = (height - GALLERY_CHROME_HEIGHT * 2).coerceAtLeast(MIN_CARD_HEIGHT),
    )
}

/**
 * The museum's gallery: every recovered artwork in one swipeable carousel.
 *
 * A dialog rather than a page because an exhibit is a moment, not a place:
 * the artwork, its caption and one true fact fill the card, and there is
 * nothing underneath to leave empty. The neighbours peek in from both sides,
 * tilt and fade as they come to the centre, and the whole thing rises in
 * when it opens (unless the player has asked for less motion).
 *
 * **Memory.** [ArtImageCache] keeps exactly one full-resolution artwork
 * resident, deliberately. A carousel shows two pages mid-swipe, so only the
 * page the pager has *settled* on asks for the full image; every other page
 * draws its small thumbnail. Two full images never fight over the one slot.
 */
@Composable
fun ExhibitGalleryDialog(
    exhibits: List<ExpeditionSummary>,
    startId: String?,
    cache: ArtImageCache,
    onDismiss: () -> Unit,
) {
    if (exhibits.isEmpty()) return
    val pagerState = rememberPagerState(
        initialPage = exhibits.indexOfFirst { it.expedition.id == startId }.coerceAtLeast(0),
        pageCount = { exhibits.size },
    )
    val motion = rememberMotionEnabled()
    var shown by remember { mutableStateOf(!motion) }
    LaunchedEffect(Unit) { shown = true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA))
                // Tapping the dark margin closes, like any dialog. No ripple:
                // the whole screen flashing on a stray tap would be rude.
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        ) {
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn() + scaleIn(initialScale = 0.92f) + slideInVertically { it / 14 },
            ) {
                GalleryBody(exhibits, pagerState, cache, onDismiss)
            }
        }
    }
}

@Composable
private fun GalleryBody(
    exhibits: List<ExpeditionSummary>,
    pagerState: PagerState,
    cache: ArtImageCache,
    onClose: () -> Unit,
) {
    // The chrome is pinned to the top and bottom and the pager floats in the
    // middle, so cards of different heights never nudge the close button or
    // the dots as you swipe. Each card wraps its own content.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val metrics = cardMetrics(maxWidth, maxHeight, LocalDensity.current.fontScale)
        GalleryTopBar(
            page = pagerState.currentPage,
            count = exhibits.size,
            onClose = onClose,
            startPadding = metrics.sidePadding,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp),
        )

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = metrics.sidePadding),
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
        ) { page ->
            val summary = exhibits[page]
            ExhibitCard(
                summary = summary,
                cache = cache,
                settled = pagerState.settledPage == page,
                metrics = metrics,
                modifier = Modifier
                    .carouselTransition(pagerState, page)
                    .semantics(mergeDescendants = true) {
                        contentDescription = summary.expedition.title
                    },
            )
        }

        if (exhibits.size > 1) {
            PageDots(
                current = pagerState.currentPage,
                count = exhibits.size,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun GalleryTopBar(
    page: Int,
    count: Int,
    onClose: () -> Unit,
    startPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.museum_exhibit_position, page + 1, count),
            style = MaterialTheme.typography.labelLarge,
            color = colors.gold,
            modifier = Modifier.weight(1f),
        )
        val closeLabel = stringResource(R.string.museum_exhibit_close)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .semantics { contentDescription = closeLabel },
            contentAlignment = Alignment.Center,
        ) {
            CrossGlyph(tint = Color.White, size = 20.dp)
        }
    }
}

/**
 * Pages shrink, fade and tilt as they leave the centre, so a swipe reads as
 * turning a card on a rail rather than sliding a strip.
 */
private fun Modifier.carouselTransition(pagerState: PagerState, page: Int): Modifier =
    graphicsLayer {
        val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
        val distance = abs(offset).coerceIn(0f, 1f)
        val scale = lerp(1f, SIDE_PAGE_SCALE, distance)
        scaleX = scale
        scaleY = scale
        alpha = lerp(1f, SIDE_PAGE_ALPHA, distance)
        rotationY = offset.coerceIn(-1f, 1f) * MAX_TILT_DEGREES
        cameraDistance = 12f * density
    }

@Composable
private fun ExhibitCard(
    summary: ExpeditionSummary,
    cache: ArtImageCache,
    settled: Boolean,
    metrics: CardMetrics,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val expedition = summary.expedition
    val shape = RoundedCornerShape(24.dp)
    val image = rememberExhibitImage(cache, expedition.art, settled)
    val scroll = rememberScrollState()

    // Wraps its content, up to what the window can spare. Past that the body
    // scrolls, and a fade at the foot says so (see [ScrollFade]).
    Box(
        modifier = modifier
            .heightIn(max = metrics.maxHeight)
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.gold.copy(alpha = 0.6f)), shape)
            // Swallow taps so touching a card never reaches the dismiss
            // layer behind it.
            .clickable(interactionSource = null, indication = null) {},
    ) {
        ExhibitCardBody(summary, image, metrics.artSide, scroll)
        ScrollFade(scroll, colors.surface, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ExhibitCardBody(
    summary: ExpeditionSummary,
    image: ImageBitmap?,
    artSide: Dp,
    scroll: ScrollState,
) {
    val colors = RelicTheme.colors
    val expedition = summary.expedition

    Column(
        modifier = Modifier
            .verticalScroll(scroll)
            .padding(CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(artSide),
            contentAlignment = Alignment.Center,
        ) {
            ArtworkFitted(
                image = image,
                asset = expedition.art,
                placeholder = colors.plotCover,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .aspectRatio(expedition.art.size.aspect.takeIf { it.isFinite() && it > 0f } ?: 1f)
                    .clearAndSetSemantics {},
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = summary.category.title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.gold,
            )
            Text(
                text = expedition.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Text(
                text = expedition.note,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }

        LoreCallout(expedition.lore)
    }
}

/**
 * A soft fade at the card's foot while there is more to scroll to.
 *
 * Without it a card taller than the window just looks cut off mid-sentence,
 * and nobody tries to scroll a thing that looks finished. Drawn over the
 * content but takes no touches, so the scroll underneath still works.
 */
@Composable
private fun ScrollFade(scroll: ScrollState, color: Color, modifier: Modifier = Modifier) {
    val visibility by animateFloatAsState(if (scroll.canScrollForward) 1f else 0f, label = "fade")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SCROLL_FADE_HEIGHT)
            .graphicsLayer { alpha = visibility }
            .background(Brush.verticalGradient(listOf(Color.Transparent, color))),
    )
}

@Composable
private fun LoreCallout(lore: String) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.museum_lore).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = colors.gold,
        )
        Text(
            text = lore,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
        )
    }
}

@Composable
private fun PageDots(current: Int, count: Int, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(if (active) 20.dp else 8.dp, label = "dot")
            Spacer(
                Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(if (active) colors.gold else Color.White.copy(alpha = 0.35f)),
            )
        }
    }
}

/**
 * A thumbnail straight away, upgraded to the full image once this is the
 * page the pager has settled on. See the memory note on [ExhibitGalleryDialog].
 */
@Composable
private fun rememberExhibitImage(cache: ArtImageCache, asset: ArtAsset, settled: Boolean): ImageBitmap? {
    // Window size in px, straight from the window: screenWidthDp is rounded and
    // its insets behaviour varies with target SDK.
    val targetPx = LocalWindowInfo.current.containerSize.width
    val thumbnail by rememberThumbnail(cache, asset, targetPx)
    val full = if (settled) rememberFullArtwork(cache, asset).value else null
    return full ?: thumbnail
}
