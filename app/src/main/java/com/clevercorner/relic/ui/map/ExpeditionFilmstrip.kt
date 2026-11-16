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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
 * The rest of this category, as a row of cards under the dig.
 *
 * This replaced a "reward card" teaser, and the trade is a good one: the
 * teaser described something the player could not act on, where the row
 * both shows where this expedition sits among its siblings and lets them
 * move. It scrolls off the right edge deliberately -- a half-visible card
 * is the only honest way to say "there are more".
 *
 * Tapping a sibling *replaces* this map rather than stacking another one;
 * see `RelicNavHost`, which owns that rule.
 */
@Composable
fun ExpeditionFilmstrip(
    siblings: List<SiblingExpedition>,
    cache: ArtImageCache,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (siblings.size < 2) return

    val label = stringResource(R.string.cd_more_expeditions)

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        contentPadding = PaddingValues(horizontal = SheetGutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(siblings, key = { it.id }) { sibling ->
            FilmstripCard(sibling = sibling, cache = cache, onOpen = onOpen)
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
        // Locked means locked: no ripple, no navigation, nothing to learn
        // the hard way. The current card is not clickable either -- it is
        // already open.
        .then(
            if (sibling.isPlayable && !sibling.isCurrent) {
                Modifier.clickable { onOpen(sibling.id) }
            } else {
                Modifier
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
                shape = RoundedCornerShape(ThumbnailCorner),
                modifier = Modifier
                    .width(ThumbnailWidth)
                    .height(ThumbnailHeight)
                    .alpha(if (sibling.isPlayable) 1f else LockedArtAlpha),
            )
            if (!sibling.isPlayable) {
                Box(
                    modifier = Modifier
                        .size(LockDiscSize)
                        .background(colors.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    LockGlyph(colors.textSecondary, size = LockGlyphSize)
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
                    if (!sibling.isPlayable) contentDescription = lockedLabel
                },
        )
    }
}

private val CardWidth = 116.dp
private val CardPadding = 7.dp
private val CardCorner = 18.dp

private val ThumbnailWidth = 96.dp
private val ThumbnailHeight = 66.dp
private val ThumbnailCorner = 12.dp

private val LockDiscSize = 34.dp
private val LockGlyphSize = 18.dp

/** Enough of the painting to tempt, not enough to spend the reveal. */
private const val LockedArtAlpha = 0.45f

private const val QuietFrameAlpha = 0.35f
