package com.clevercorner.relic.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.common.LaurelSprigGlyph
import com.clevercorner.relic.ui.common.PlayGlyph
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.map.ExpeditionMapPreview
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The one expedition that matters right now.
 *
 * A parchment card with a double gold rule and a banner badge straddling its
 * top edge. This used to be a dark "jewel box" in a fixed palette that
 * ignored the theme; the design is plainly a sheet of parchment, so the card
 * now takes ordinary themed tokens and works out as a midnight sheet in dark
 * mode. (The hero palette is not dead -- [RecoveredShelf] still wears it.)
 *
 * The preview on the left is [ExpeditionMapPreview]: the same artwork and
 * plot-cover renderer the Map screen uses, fed the cheap thumbnail. It is
 * real excavation state, not a decorative stand-in -- a plot restored here is
 * a plot restored on the map. **It is deliberately not the finished artwork
 * the mockup shows.** Printing the completed mosaic on Home would hand the
 * player the picture they are spending thirty-six puzzles uncovering.
 */
@Composable
fun CurrentExpeditionCard(
    summary: ExpeditionSummary,
    cache: ArtImageCache,
    onContinue: (String) -> Unit,
    onViewInMuseum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val expedition = summary.expedition
    val targetPx = with(LocalDensity.current) { 160.dp.roundToPx() }
    val image by rememberThumbnail(cache, expedition.art, targetPx)
    val shape = RoundedCornerShape(22.dp)

    // The badge overhangs the card, so the card is pushed down by half its
    // height and the Box is allowed to draw outside those bounds.
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = RibbonHeight / 2)
                .clip(shape)
                .background(colors.surface)
                .border(2.dp, colors.gold, shape)
                // The inner hairline is what makes the frame read as tooled
                // rather than merely outlined. Inset by its own width.
                .padding(5.dp)
                .border(1.dp, colors.gold.copy(alpha = 0.45f), shape)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(RibbonHeight / 2))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpeditionMapPreview(
                    expedition = expedition,
                    progress = summary.progress,
                    artwork = image,
                    modifier = Modifier
                        .weight(0.42f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, colors.gold, RoundedCornerShape(14.dp)),
                )

                Column(
                    modifier = Modifier.weight(0.58f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = expedition.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                    )

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.gold.copy(alpha = 0.35f)),
                    )

                    if (expedition.isPlayable) {
                        Text(
                            text = stringResource(
                                R.string.home_plots_progress, summary.restored, summary.total
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textSecondary,
                        )
                        LinearProgressIndicator(
                            progress = { summary.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(50)),
                            color = colors.action,
                            trackColor = colors.gold.copy(alpha = 0.22f),
                            // The indicator draws its own gap between track
                            // and bar, which on a 12dp pill reads as a crack.
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }
            }

            ContinueButton(
                summary = summary,
                onContinue = onContinue,
                onViewInMuseum = onViewInMuseum,
            )
        }

        ExpeditionRibbon(stringResource(R.string.home_current_expedition))
    }
}

/** The CTA, flanked by laurels, as the design stages it inside the card. */
@Composable
private fun ContinueButton(
    summary: ExpeditionSummary,
    onContinue: (String) -> Unit,
    onViewInMuseum: (String) -> Unit,
) {
    val colors = RelicTheme.colors
    val expedition = summary.expedition
    val shape = RoundedCornerShape(50)

    val label = when {
        !expedition.isPlayable -> stringResource(R.string.expedition_locked)
        summary.isComplete -> stringResource(R.string.home_view_in_museum)
        summary.restored == 0 -> stringResource(R.string.home_start_expedition)
        else -> stringResource(R.string.home_continue_expedition)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LaurelSprigGlyph(colors.gold, mirrored = true, size = 34.dp)

        Button(
            onClick = {
                if (summary.isComplete) onViewInMuseum(expedition.id) else onContinue(expedition.id)
            },
            enabled = expedition.isPlayable,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .border(2.dp, colors.gold, shape),
            colors = ButtonDefaults.buttonColors(containerColor = colors.action),
            shape = shape,
        ) {
            // `onPrimary`, not white: white clears 5:1 on the light teal but
            // only 2.9:1 on the brighter dark-theme one. Same trap as the
            // puzzle screen's hint badge.
            val onAction = MaterialTheme.colorScheme.onPrimary
            Text(label, fontWeight = FontWeight.Bold, color = onAction)
            Spacer(Modifier.width(10.dp))
            PlayGlyph(onAction, size = 18.dp)
        }

        LaurelSprigGlyph(colors.gold, size = 34.dp)
    }
}

/** "CURRENT EXPEDITION", on a pennant straddling the card's top edge. */
@Composable
private fun ExpeditionRibbon(label: String) {
    val colors = RelicTheme.colors
    Box(
        modifier = Modifier
            .height(RibbonHeight)
            .clip(RibbonShape)
            .background(colors.ribbon)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp,
            color = colors.onRibbon,
        )
    }
}

private val RibbonHeight = 34.dp

/** A banner with pointed ends: flat top and bottom, a tip at each side. */
private val RibbonShape: Shape = GenericShape { size, _ ->
    val tip = size.height * 0.42f
    moveTo(tip, 0f)
    lineTo(size.width - tip, 0f)
    lineTo(size.width, size.height / 2f)
    lineTo(size.width - tip, size.height)
    lineTo(tip, size.height)
    lineTo(0f, size.height / 2f)
    close()
}
