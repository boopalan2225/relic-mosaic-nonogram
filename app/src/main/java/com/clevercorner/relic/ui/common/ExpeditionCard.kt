package com.clevercorner.relic.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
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
        colors = CardDefaults.cardColors(containerColor = colors.surface),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.action)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryGlyph(summary.category, Color.White, size = 16.dp)
                Text(
                    text = category,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }

            ArtworkFitted(
                image = image,
                asset = summary.expedition.art,
                placeholder = colors.plotCover,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f),
            )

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
                    // Not yet installed. Said plainly with a lock, rather
                    // than a 0/36 bar that would misread as "not started"
                    // about something that does not exist yet.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LockGlyph(colors.textSecondary, size = 14.dp)
                        Text(
                            text = stringResource(R.string.expedition_locked),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                    }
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
