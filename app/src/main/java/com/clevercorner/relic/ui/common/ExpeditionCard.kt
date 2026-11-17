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
 * "Locked" here means *not yet installed* (`Expedition.isPlayable == false`),
 * not a progression gate -- every playable expedition is reachable from the
 * moment it is installed, per section 3's unlock policy. A future real lock
 * (e.g. "finish the previous one first") would be a different, explicit flag,
 * not an overload of this one.
 */
@Composable
fun ExpeditionCard(
    summary: ExpeditionSummary,
    cache: ArtImageCache,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
) {
    val colors = RelicTheme.colors
    val density = LocalDensity.current
    // Decode to roughly the width the card will actually occupy rather than
    // the thumbnail's full size.
    val targetPx = with(density) { 200.dp.roundToPx() }
    val image by rememberThumbnail(cache, summary.expedition.art, targetPx)

    val category = stringResource(summary.category.labelRes())
    val playable = summary.expedition.isPlayable
    val shape = RoundedCornerShape(14.dp)

    Card(
        onClick = onClick,
        enabled = playable,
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
                        .then(if (!playable) Modifier.blur(LockedArtBlurRadius) else Modifier),
                )
                if (!playable) {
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

                if (!playable) {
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
