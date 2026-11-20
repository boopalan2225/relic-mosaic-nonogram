package com.clevercorner.relic.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The sheet of parchment the whole dig is laid out on, continuous with the
 * painted band above it.
 *
 * Its top edge used to be torn -- a generic shape of alternating lobes,
 * drawn rather than painted so it could stretch to any height without
 * smearing. The drawing was faithful and the idea was wrong: at phone size
 * a row of lobes across a 360dp sheet does not read as a tear, it reads as
 * a wave, and it put a hard cut between the painting and the expedition's
 * own name. A cut shape is the wrong tool for joining two surfaces.
 *
 * The join is now a *fade*: the band dissolves into this sheet's opening
 * colour (see `PaintedScreenHeader`'s `bottomFade`), and the sheet simply begins where the band
 * stops. Nothing is clipped, nothing is tucked under anything, and the two
 * read as one surface because they end and begin on the same colour.
 *
 * It deliberately does **not** pad its content horizontally. The filmstrip
 * inside it has to run off both edges of the screen, and a sheet that pads
 * everything forces that one child to spend the rest of its life undoing
 * it. Children that want the gutter ask for [SheetGutter].
 */
@Composable
fun ParchmentSheet(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(heroSurfaceGradient())
            .padding(top = SheetTopPadding, bottom = SheetBottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/**
 * Expedition name and its field note.
 *
 * The note used to live behind an info button on the band. It is one
 * sentence; a dialog to read one sentence is a tap charged for nothing, and
 * the sheet has room for it.
 *
 * How far along the dig is used to be a chip in this block, squeezed in
 * beside the note. It is now [DigProgressRail], under the excavation and
 * next to what finishing it pays -- a fraction belongs beside the thing it
 * is a fraction *of*, not beside the title.
 *
 * Settings is not here: the gear sits in the header band's right corner,
 * where every screen keeps it (see `PaintedScreenHeader`).
 */
@Composable
fun ExpeditionTitleBlock(
    title: String,
    note: String,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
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
        Text(
            text = note,
            style = RelicTheme.type.body,
            color = colors.heroOnSurfaceMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The sheet's horizontal gutter, shared by everything on it that is not the
 * filmstrip -- including the filmstrip's own `contentPadding`, so the cards
 * start on the same line as the text above them.
 */
val SheetGutter = 16.dp

/** Breathing room between the band's last pixel and the first line of text. */
private val SheetTopPadding = 14.dp

/** Keeps the last card clear of the ad banner's rail. */
private val SheetBottomPadding = 12.dp
