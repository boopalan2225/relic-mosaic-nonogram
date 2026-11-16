package com.clevercorner.relic.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.LaurelSprigGlyph
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The sheet of parchment the whole dig is laid out on, torn along its top
 * edge and tucked under the painted band.
 *
 * Drawn rather than painted. The sheet has to stretch to whatever height
 * its contents need on whatever screen it lands on, and a bitmap edge would
 * either stretch with it -- turning a torn edge into a smeared one -- or
 * need a nine-patch whose stretchable region is precisely the part that
 * must not stretch.
 *
 * It deliberately does **not** pad its content horizontally. The filmstrip
 * inside it has to run off both edges of the screen, and a sheet that pads
 * everything forces that one child to spend the rest of its life undoing
 * it. Children that want the gutter ask for [SheetGutter].
 *
 * @param overlap how far the sheet is tucked under whatever sits above it.
 *   Owned here rather than by the caller because the two halves of the
 *   trick have to agree: the sheet is *drawn* [overlap] higher and made
 *   [overlap] taller, so its foot lands exactly where an un-shifted sheet's
 *   would and the page does not end on a strip of bare background.
 */
@Composable
fun ParchmentSheet(
    modifier: Modifier = Modifier,
    overlap: Dp = SheetOverlap,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = -overlap)
            .clip(TornSheetShape)
            .background(heroSurfaceGradient())
            .padding(top = SheetTopPadding, bottom = SheetBottomPadding + overlap),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/**
 * Expedition name, its field note, and how much of it is out of the ground.
 *
 * The note used to live behind an info button on the band. It is one
 * sentence; a dialog to read one sentence is a tap charged for nothing, and
 * the sheet has room for it.
 */
@Composable
fun ExpeditionTitleBlock(
    title: String,
    note: String,
    restored: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LaurelSprigGlyph(colors.gold, mirrored = true, size = LaurelSize)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = RelicTheme.type.cardTitle,
                fontWeight = FontWeight.Bold,
                color = colors.heroOnSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = note,
                    style = RelicTheme.type.body,
                    color = colors.heroOnSurfaceMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PlotsPill(restored = restored, total = total)
            }
        }

        LaurelSprigGlyph(colors.gold, size = LaurelSize)
    }
}

/**
 * "11 / 36 plots", and the screen's only progress indicator.
 *
 * It replaced a labelled progress bar. The bar said the same thing twice --
 * a fraction in words above a fraction in pixels -- and the map itself is
 * already the most honest progress bar in the app: the picture is the
 * fraction.
 */
@Composable
private fun PlotsPill(restored: Int, total: Int) {
    val colors = RelicTheme.colors
    val announcement = stringResource(R.string.cd_progress, restored, total)

    Text(
        text = stringResource(R.string.map_count_plots, restored, total),
        style = RelicTheme.type.progressLabel,
        fontWeight = FontWeight.Bold,
        color = colors.action,
        maxLines = 1,
        modifier = Modifier
            .clip(PillShape)
            .background(colors.action.copy(alpha = PillFillAlpha))
            .padding(horizontal = 14.dp, vertical = 6.dp)
            // The number is the whole content; a screen reader should hear
            // the sentence, not "11 slash 36 plots".
            .clearAndSetSemantics { contentDescription = announcement },
    )
}

/**
 * A rectangle whose top edge has been torn off a larger sheet.
 *
 * Fractions of the sheet's own width, not dp: the lobes have to stay in
 * proportion when the sheet is 360dp wide and when it is 800dp, and a fixed
 * amplitude reads as a deckle on one and a crinkle on the other.
 */
private val TornSheetShape: Shape = GenericShape { size, _ ->
    val amplitude = size.width * TornAmplitudeShare
    val lobeWidth = size.width / TornLobes

    moveTo(0f, amplitude)
    for (lobe in 0 until TornLobes) {
        val startX = lobeWidth * lobe
        val endX = lobeWidth * (lobe + 1)
        // Alternating control points: the edge rises above the baseline and
        // dips below it, which is what a tear does and a wave does not.
        val controlY = if (lobe % 2 == 0) 0f else amplitude * 2f
        quadraticTo((startX + endX) / 2f, controlY, endX, amplitude)
    }
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

private const val TornLobes = 7
private const val TornAmplitudeShare = 0.016f

/**
 * The sheet's horizontal gutter, shared by everything on it that is not the
 * filmstrip -- including the filmstrip's own `contentPadding`, so the cards
 * start on the same line as the text above them.
 */
val SheetGutter = 16.dp

/** Clears the torn edge before any content starts. */
private val SheetTopPadding = 18.dp

/** How far the parchment is tucked under the painted band above it. */
val SheetOverlap = 12.dp

/** Keeps the last card clear of the ad banner's rail. */
private val SheetBottomPadding = 12.dp

private val LaurelSize = 26.dp

private val PillShape = RoundedCornerShape(percent = 50)

/** Enough tint to read as a chip, little enough to keep the label at 4.5:1. */
private const val PillFillAlpha = 0.18f
