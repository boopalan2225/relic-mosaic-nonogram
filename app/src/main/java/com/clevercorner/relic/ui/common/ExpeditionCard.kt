package com.clevercorner.relic.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.theme.RelicTheme

/** Display name for a category. Translated, so it lives in resources. */
@StringRes
fun ArtCategory.labelRes(): Int = when (this) {
    ArtCategory.ROMAN_MOSAICS -> R.string.category_roman_mosaics
    ArtCategory.EGYPTIAN_MURALS -> R.string.category_egyptian_murals
    ArtCategory.ANCIENT_VESSELS -> R.string.category_ancient_vessels
    ArtCategory.SHIPS_AND_HARBORS -> R.string.category_ships_and_harbors
}

/** One-line description for a category, shown under its name in the list. */
@StringRes
fun ArtCategory.descriptionRes(): Int = when (this) {
    ArtCategory.ROMAN_MOSAICS -> R.string.category_roman_mosaics_desc
    ArtCategory.EGYPTIAN_MURALS -> R.string.category_egyptian_murals_desc
    ArtCategory.ANCIENT_VESSELS -> R.string.category_ancient_vessels_desc
    ArtCategory.SHIPS_AND_HARBORS -> R.string.category_ships_and_harbors_desc
}

/**
 * One artwork as a card: a category ribbon, the art, the title, and either
 * real progress or a plain "Locked" state.
 *
 * Shared by Museum and the category browser. The supplied mockup bakes labels
 * and counts into the image; these are native and reflect the actual save,
 * which is the difference between a screenshot and a product.
 *
 * "Locked" here means one of two different things, and the card draws them
 * identically on purpose: either the expedition is *not yet installed*
 * (`Expedition.isPlayable == false`), or it is installed but progression
 * has not opened it yet (see [ExpeditionSummary.isUnlocked]). Players do
 * not need to know which kind of "not yet" they are looking at -- blurred
 * art and a gold medallion say it either way.
 *
 * The one place the two part company is the foot of the card. A locked
 * expedition with a [unlockCost] shows its price and stays tappable, since
 * there is something to do about it; one without shows a plain "Locked"
 * and does not, since there is not. That is also why the price is passed
 * in rather than read off the summary: a caller that has not thought about
 * the coin economy gets the old, inert lock rather than a buy button it
 * never meant to offer.
 *
 * @param unlocked whether progression or a purchase has opened this one.
 * @param unlockCost what opening it early costs, or null to offer no such
 *   road at all.
 */
@Composable
fun ExpeditionCard(
    summary: ExpeditionSummary,
    cache: ArtImageCache,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    unlocked: Boolean = true,
    unlockCost: Int? = null,
) {
    val colors = RelicTheme.colors
    val density = LocalDensity.current
    // Decode to roughly the width the card will actually occupy rather than
    // the thumbnail's full size.
    val targetPx = with(density) { 200.dp.roundToPx() }
    val image by rememberThumbnail(cache, summary.expedition.art, targetPx)

    val category = stringResource(summary.category.labelRes())
    // Either reason -- not installed, or installed but not yet reached --
    // renders identically: the art is blurred, the medallion is shown, and
    // the card does not open. Players do not need to know which kind of
    // "not yet" they are looking at.
    val locked = !summary.expedition.isPlayable || !unlocked
    // A price turns the lock from a wall into a door. The content gate
    // still has the final say: nothing can be bought that is not installed.
    val forSale = locked && summary.expedition.isPlayable && unlockCost != null
    val shape = RoundedCornerShape(14.dp)

    Card(
        onClick = onClick,
        enabled = !locked || forSale,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.heroSurface),
        border = BorderStroke(FrameWidth, goldFrame()),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroSurfaceGradient())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryGlyph(summary.category, colors.heroOnSurface, size = 16.dp)
                Text(
                    text = category,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                    maxLines = 1,
                )
            }

            Box {
                ArtworkFitted(
                    image = image,
                    asset = summary.expedition.art,
                    placeholder = colors.plotCover,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        // Blurred, not just unreachable: this is the same
                        // "not yet installed" state the map's filmstrip
                        // shows with a blur rather than a flat disable, so
                        // a not-yet-unlocked exhibit reads as something to
                        // want rather than something broken.
                        .then(if (locked) Modifier.blur(LockedArtBlurRadius) else Modifier),
                )
                if (locked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.heroSurface.copy(alpha = LockedVeilAlpha)),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(LockDiscSize)
                            .background(heroSurfaceGradient(), CircleShape)
                            .border(FrameWidth, goldFrame(), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        LockGlyph(colors.heroOnSurface, size = LockGlyphSize)
                    }
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = summary.expedition.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 2,
                )

                if (forSale) {
                    // A price, not a padlock repeated in words: this is the
                    // one locked state the player can do something about,
                    // so the foot of the card says what and for how much.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoinGlyph(colors.gold, size = 14.dp)
                        Text(
                            text = stringResource(R.string.expedition_price_tag, unlockCost ?: 0),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                    }
                } else if (locked) {
                    // The medallion over the art already says "locked" --
                    // this is the plain-language version for anyone who
                    // cannot see it, not a second visual cue.
                    Text(
                        text = stringResource(R.string.expedition_locked),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                } else if (showProgress) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlotsGlyph(colors.textSecondary, size = 14.dp)
                        Text(
                            text = stringResource(R.string.map_count_plots, summary.restored, summary.total),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { summary.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            // The count above already says this.
                            .clearAndSetSemantics { },
                        color = colors.action,
                        trackColor = colors.gridLine,
                    )
                }
            }
        }
    }
}

/** Enough blur to lose detail, not enough to lose the painting's palette. */
private val LockedArtBlurRadius = 9.dp

/** Enough of the painting to tempt, not enough to spend the reveal. */
private const val LockedVeilAlpha = 0.5f

private val LockDiscSize = 48.dp
private val LockGlyphSize = 26.dp
