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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.FrameInset
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.HeroCardCorner
import com.clevercorner.relic.ui.common.InnerRuleAlpha
import com.clevercorner.relic.ui.common.InnerRuleWidth
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.SquareCorner
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroAccentGradient
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.innerHighlight
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The one expedition that matters right now, and the only object on Home
 * that is allowed to look expensive.
 *
 * ### The artwork is the artwork now
 *
 * The left pane used to be [com.clevercorner.relic.ui.map.ExpeditionMapPreview]
 * -- the Map screen's real renderer, fed the cheap thumbnail, showing live
 * excavation state with every unrestored plot still buried. The argument
 * for it was a good one: printing the finished mosaic on Home hands the
 * player the picture they are spending thirty-six puzzles uncovering.
 *
 * The concept overrules it, and this is a genuine product trade-off rather
 * than a tidy-up. Home now shows the clean artwork: no plot grid, no
 * covers, no map nodes. If protecting the reveal later matters more than
 * matching the concept, the answer is a purpose-painted promotional crop
 * per expedition -- **not** a return to running a miniature map renderer on
 * the landing screen.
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
    val targetPx = with(LocalDensity.current) { ArtworkTargetWidth.roundToPx() }
    val image by rememberThumbnail(cache, expedition.art, targetPx)
    val shape = RoundedCornerShape(HeroCardCorner)
    val frame = goldFrame()

    // The ribbon overhangs the card, so the card is pushed down by half the
    // ribbon's height and the Box is free to draw outside those bounds.
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = RibbonHeight / 2)
                .clip(shape)
                .background(heroSurfaceGradient())
                // A layered frame, not a thick one: a lit gold rule, a small
                // inset, then an inner highlight. See [goldFrame].
                .border(FrameWidth, frame, shape)
                .padding(FrameInset)
                .border(InnerRuleWidth, innerHighlight(), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.height(RibbonHeight / 2))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExpeditionArtwork(
                    summary = summary,
                    image = image,
                    modifier = Modifier.weight(ArtworkShare),
                )

                ExpeditionDetails(
                    summary = summary,
                    modifier = Modifier.weight(1f - ArtworkShare),
                )
            }

            // One button with four labels rather than four buttons: Start,
            // Continue, View in Museum and Locked are the same affordance at
            // different moments in one expedition's life, and the navigation
            // branch is a single `if`.
            PrimaryActionPill(
                label = stringResource(
                    when {
                        !expedition.isPlayable -> R.string.expedition_locked
                        summary.isComplete -> R.string.home_view_in_museum
                        summary.restored == 0 -> R.string.home_start_expedition
                        else -> R.string.home_continue_expedition
                    }
                ),
                onClick = {
                    if (summary.isComplete) onViewInMuseum(expedition.id)
                    else onContinue(expedition.id)
                },
                enabled = expedition.isPlayable,
                // Only the *invitation* breathes. A finished expedition has
                // nothing left to invite you into.
                pulsing = !summary.isComplete,
            )
        }

        ExpeditionRibbon(stringResource(R.string.home_current_expedition))
    }
}

/** The expedition's painting, framed in gold with a highlight inside it. */
@Composable
private fun ExpeditionArtwork(
    summary: ExpeditionSummary,
    image: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(SquareCorner)

    ArtworkFitted(
        image = image,
        asset = summary.expedition.art,
        // Shown until the bitmap decodes. The wash rather than the card
        // surface, so the frame always encloses *something* and the card
        // does not visibly assemble itself on launch.
        placeholder = colors.shortcutArtWash,
        shape = shape,
        modifier = modifier
            .aspectRatio(1f)
            .border(FrameWidth, goldFrame(), shape)
            .padding(2.dp)
            .border(InnerRuleWidth, innerHighlight(), shape),
    )
}

/** Title, rule, progress label, progress track. The right-hand column. */
@Composable
private fun ExpeditionDetails(summary: ExpeditionSummary, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = summary.expedition.title,
            style = RelicTheme.type.displayTitle,
            color = colors.heroOnSurface,
            // Three, not the two the direction asked for. The catalogue
            // overruled it: "Black-Figure Amphora of the Olive Harvest" and
            // "Merchant Galley at the Marble Harbor" both need a third line
            // in this column at any size that keeps the type legible, and
            // two lines meant silently chopping half the expeditions.
            //
            // Three lines still fit beside the square artwork, so the card
            // does not grow. The ellipsis is the backstop for a title
            // longer than anything currently shipped -- losing the tail of
            // a name is survivable, a clipped glyph looks broken.
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        Box(
            Modifier
                .fillMaxWidth(DividerShare)
                .height(1.dp)
                .background(colors.heroFrame.copy(alpha = InnerRuleAlpha)),
        )

        if (summary.expedition.isPlayable) {
            Text(
                text = stringResource(
                    R.string.home_plots_progress, summary.restored, summary.total
                ),
                // `heroOnSurface`, not the muted token: "11 / 36 plots" is
                // the single most load-bearing fact on this screen, and
                // greying it out was the design treating a statement as a
                // caption.
                style = RelicTheme.type.progressLabel,
                color = colors.heroOnSurface,
            )
            ProgressTrack(summary.fraction)
        }
    }
}

/**
 * The progress bar.
 *
 * Drawn by hand rather than with `LinearProgressIndicator`, which spent
 * three overrides being argued out of its own opinions (a stop indicator, a
 * gap that reads as a crack on a 12dp pill, its own rounding) before it
 * drew what the concept shows. Two boxes and an outline is less code than
 * the configuration was.
 *
 * The outline is the point of it: an unfilled track with no border
 * disappears into a parchment card, and the bar then has no visible extent
 * to be a fraction *of*.
 */
@Composable
private fun ProgressTrack(fraction: Float) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(50)

    Box(
        Modifier
            .fillMaxWidth()
            .height(ProgressHeight)
            .clip(shape)
            .background(colors.heroFrame.copy(alpha = TrackFillAlpha))
            .border(1.dp, colors.heroFrame, shape)
            // The bar is decoration; the label above it already states the
            // same fact in words, so a screen reader is spared "progress
            // bar, thirty-one percent" immediately after "11 of 36 plots".
            .clearAndSetSemantics { },
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(ProgressHeight)
                .clip(shape)
                // The accent teal, so the bar reporting progress keeps the
                // one affirmative colour on the card now that the button
                // beside it is cut from the card's own material.
                .background(heroAccentGradient()),
        )
    }
}



/** "CURRENT EXPEDITION", on a banner straddling the card's top edge. */
@Composable
private fun ExpeditionRibbon(label: String) {
    val colors = RelicTheme.colors
    Box(
        modifier = Modifier
            .height(RibbonHeight)
            // `background(shape)` rather than `clip().background()`: a clip
            // would trim the outer half of the gold outline that follows it
            // and leave a hairline where a 1dp rule was asked for.
            .background(colors.ribbon, RibbonShape)
            .border(1.dp, colors.heroFrame, RibbonShape)
            // Wider than its lettering: a banner is a piece of cloth, and
            // text-plus-6dp reads as a sticker instead.
            .padding(horizontal = RibbonTextInset),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = RelicTheme.type.eyebrow,
            fontWeight = FontWeight.Bold,
            color = colors.onRibbon,
        )
    }
}

/**
 * Width the artwork is decoded at.
 *
 * Generous relative to the ~120dp it renders at, because this is the one
 * image on Home a player actually looks at, and the cache hands out one
 * bitmap per size.
 */
private val ArtworkTargetWidth = 180.dp

/** Share of the card's content width given to the painting. */
private const val ArtworkShare = 0.35f

/** How far the rule under the title runs. Most of the column, not all of it. */
private const val DividerShare = 0.92f

private const val TrackFillAlpha = 0.22f
private val ProgressHeight = 11.dp

private val RibbonHeight = 28.dp
private val RibbonTextInset = 20.dp

/**
 * A banner with slightly pointed ends.
 *
 * The tips were 42% of the ribbon's height and read as a pennant from a
 * medieval joust. The concept's is a flatter, more Roman thing; 22% keeps
 * the shape without the costume drama.
 */
private val RibbonShape: Shape = GenericShape { size, _ ->
    val tip = size.height * 0.22f
    moveTo(tip, 0f)
    lineTo(size.width - tip, 0f)
    lineTo(size.width, size.height / 2f)
    lineTo(size.width - tip, size.height)
    lineTo(tip, size.height)
    lineTo(0f, size.height / 2f)
    close()
}
