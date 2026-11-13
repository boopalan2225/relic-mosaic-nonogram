package com.clevercorner.relic.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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

/**
 * One artwork as a card: thumbnail, category, title and real progress.
 *
 * Shared by Collection and Museum. The supplied mockup bakes labels and counts
 * into the image; these are native and reflect the actual save, which is the
 * difference between a screenshot and a product.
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
    val progressText = stringResource(R.string.map_count, summary.restored, summary.total)

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
    ) {
        Column {
            ArtworkFitted(
                image = image,
                asset = summary.expedition.art,
                placeholder = colors.plotCover,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f),
            )

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Text(
                    text = summary.expedition.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )

                if (showProgress) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                        if (summary.isComplete) {
                            Text(
                                text = "Restored",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.action,
                            )
                        }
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
