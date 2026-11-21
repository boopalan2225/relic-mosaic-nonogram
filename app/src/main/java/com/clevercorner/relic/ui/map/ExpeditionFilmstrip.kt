package com.clevercorner.relic.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * A few more digs, as a row of cards under the current one.
 *
 * This replaced a "reward card" teaser, and the trade is a good one: the
 * teaser described something the player could not act on, where the row
 * both shows where this expedition sits among its neighbours and lets them
 * move. It scrolls off the right edge deliberately -- a half-visible card
 * is the only honest way to say "there are more".
 *
 * Deliberately **not** the whole catalogue: [shelf] is already capped by
 * the viewmodel (see `ExpeditionMapViewModel.ShelfLimit`), because a row
 * that tried to list every expedition would just become a worse Museum.
 * When there is more beyond the cap, a trailing card says so and sends the
 * player there instead of pretending the row is the whole collection.
 *
 * Tapping a playable card *replaces* this map rather than stacking another
 * one; see `RelicNavHost`, which owns that rule. Tapping a *locked* one --
 * either no puzzle bank installed yet, or not yet unlocked by progress or
 * coins -- opens the Museum instead: there is nothing here to dig, and the
 * Museum is where both the lock and the price tag already live, rather
 * than dead-ending the tap on a card that visibly looks like a button.
 *
 * The row itself already scrolls (it is a [LazyRow]), so a longer shelf is
 * a content change, not a layout one.
 */
@Composable
fun ExpeditionFilmstrip(
    shelf: List<SiblingExpedition>,
    moreInMuseum: Int,
    cache: ArtImageCache,
    onOpen: (String) -> Unit,
    onOpenMuseum: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Nothing to show: no neighbours, and nothing else in the catalogue to
    // point at either.
    if (shelf.size < 2 && moreInMuseum == 0) return

    val label = stringResource(R.string.cd_more_expeditions)

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        contentPadding = PaddingValues(horizontal = SheetGutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(shelf, key = { it.id }) { entry ->
            FilmstripCard(
                sibling = entry,
                cache = cache,
                onOpen = onOpen,
                onOpenMuseum = onOpenMuseum,
            )
        }
        if (moreInMuseum > 0) {
            item(key = "more-in-museum") {
                MoreInMuseumCard(count = moreInMuseum, onOpenMuseum = onOpenMuseum)
            }
        }
    }
}

/**
 * One card: thumbnail, name, and a lock when there is nothing to open.
 *
 * The three states differ in frame and material rather than in shape or
 * size. A current card that also grew would shove the row's rhythm around
 * every time the player moved sideways.
 */
@Composable
private fun FilmstripCard(
    sibling: SiblingExpedition,
    cache: ArtImageCache,
    onOpen: (String) -> Unit,
    onOpenMuseum: () -> Unit,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(CardCorner)
    val targetPx = with(LocalDensity.current) { ThumbnailWidth.roundToPx() }
    val image by rememberThumbnail(cache, sibling.art, targetPx)
    // Resolved here, not inside the semantics block: that block is not a
    // composable scope, and the alternative is an English string welded
    // into the source.
    val lockedLabel = stringResource(R.string.cd_locked_expedition, sibling.title)

    val cardModifier = Modifier
        .width(CardWidth)
        .clip(shape)
        .then(
            if (sibling.isCurrent) Modifier.background(heroSurfaceGradient())
            else Modifier.background(colors.heroSurface)
        )
        .then(
            if (sibling.isCurrent) Modifier.border(FrameWidth, goldFrame(), shape)
            else Modifier.border(1.dp, colors.heroFrame.copy(alpha = QuietFrameAlpha), shape)
        )
        // The current card is not clickable -- it is already open. Every
        // other card is, playable or not: a playable one opens its own map,
        // a locked one opens the Museum, where its "Locked" state already
        // lives. Nothing here is a dead end.
        .then(
            when {
                sibling.isCurrent -> Modifier
                sibling.isOpen -> Modifier.clickable { onOpen(sibling.id) }
                else -> Modifier.clickable(onClickLabel = lockedLabel) { onOpenMuseum() }
            }
        )
        .padding(CardPadding)

    Column(
        modifier = cardModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ArtworkFitted(
                image = image,
                asset = sibling.art,
                placeholder = colors.plotCover,
                // Locked ones keep their blur; open ones are as dug as they are.
                revealed = { if (sibling.isOpen) sibling.progress else 1f },
                shape = RoundedCornerShape(ThumbnailCorner),
                modifier = Modifier
                    .width(ThumbnailWidth)
                    .height(ThumbnailHeight)
                    // Blurred, not just dimmed: a flat-alpha fade reads as
                    // "disabled", which is the wrong message for something
                    // the player has not unlocked yet rather than something
                    // they cannot have. A blur says "not revealed" instead,
                    // which is the whole point once a coin/unlock economy
                    // exists and a locked card is there to be wanted. A
                    // no-op below API 31 (RenderEffect's floor) -- the veil
                    // below is what actually obscures on older devices.
                    .then(if (!sibling.isOpen) Modifier.blur(LockedArtBlurRadius) else Modifier),
            )
            if (!sibling.isOpen) {
                // The veil: a warm, parchment-toned haze over the art,
                // doing on every Android version what the blur above only
                // does from API 31 -- and, blur aside, still the thing that
                // actually reads as "dust not yet brushed away" rather than
                // a UI state.
                Box(
                    modifier = Modifier
                        .width(ThumbnailWidth)
                        .height(ThumbnailHeight)
                        .clip(RoundedCornerShape(ThumbnailCorner))
                        .background(colors.heroSurface.copy(alpha = LockedVeilAlpha)),
                )
                // A gold-ringed medallion, not a plain grey disc: the same
                // heroSurfaceGradient + goldFrame material as the CTA, the
                // category emblem and the header chrome, stamped over the
                // obscured art like a wax seal over something not yet
                // unearthed -- rather than a flat Material lock icon that
                // read as leftover default chrome next to everything else.
                Box(
                    modifier = Modifier
                        .size(LockDiscSize)
                        .background(heroSurfaceGradient(), CircleShape)
                        .border(FrameWidth, goldFrame(), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    LockGlyph(colors.heroOnSurface, size = LockGlyphSize)
                }
            }
        }

        Text(
            text = sibling.title,
            style = RelicTheme.type.eyebrow,
            fontWeight = if (sibling.isCurrent) FontWeight.Bold else FontWeight.Normal,
            color = if (sibling.isCurrent) colors.heroOnSurface else colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    if (!sibling.isOpen) contentDescription = lockedLabel
                },
        )
    }
}

/**
 * The shelf's last card: how many more are waiting in the Museum, and a tap
 * that takes you there.
 *
 * Same width and shape as [FilmstripCard] so it reads as one more card in
 * the row rather than a banner interrupting it -- the count takes the
 * thumbnail's place instead of a picture, since there is no single artwork
 * that could stand for "the rest of the collection".
 */
@Composable
private fun MoreInMuseumCard(count: Int, onOpenMuseum: () -> Unit) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(CardCorner)
    val label = stringResource(R.string.cd_more_in_museum, count)

    Column(
        modifier = Modifier
            .width(CardWidth)
            .clip(shape)
            .background(colors.heroSurface)
            .border(1.dp, colors.heroFrame.copy(alpha = QuietFrameAlpha), shape)
            .clickable(onClickLabel = label) { onOpenMuseum() }
            .padding(CardPadding)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .width(ThumbnailWidth)
                .height(ThumbnailHeight)
                .clip(RoundedCornerShape(ThumbnailCorner))
                .background(heroSurfaceGradient()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+$count",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.heroOnSurface,
            )
        }

        Text(
            text = stringResource(R.string.museum_more_expeditions),
            style = RelicTheme.type.eyebrow,
            color = colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val CardWidth = 116.dp
private val CardPadding = 7.dp
private val CardCorner = 18.dp

private val ThumbnailWidth = 96.dp
private val ThumbnailHeight = 66.dp
private val ThumbnailCorner = 12.dp

private val LockDiscSize = 38.dp
private val LockGlyphSize = 21.dp

/** Enough blur to lose detail, not enough to lose the painting's palette. */
private val LockedArtBlurRadius = 9.dp

/** Enough of the painting to tempt, not enough to spend the reveal. */
private const val LockedVeilAlpha = 0.5f

private const val QuietFrameAlpha = 0.35f
