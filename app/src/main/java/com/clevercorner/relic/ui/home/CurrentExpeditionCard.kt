package com.clevercorner.relic.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.PlayGlyph
import com.clevercorner.relic.ui.common.rememberMotionEnabled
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

            ContinueButton(
                summary = summary,
                onContinue = onContinue,
                onViewInMuseum = onViewInMuseum,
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

/**
 * The CTA, flanked by laurels, as the concept stages it.
 *
 * One button with four labels rather than four buttons: Start, Continue,
 * View in Museum and Locked are the same affordance at different moments in
 * one expedition's life, and the navigation branch is a single `if`.
 */
@Composable
private fun ContinueButton(
    summary: ExpeditionSummary,
    onContinue: (String) -> Unit,
    onViewInMuseum: (String) -> Unit,
) {
    val colors = RelicTheme.colors
    val expedition = summary.expedition
    val shape = RoundedCornerShape(50)

    // Keyboard and D-pad focus thickens the outer rule. Material's ripple
    // answers *touch* and says nothing to someone arriving by keyboard or
    // remote, which on a 56dp pill with no neighbours means no visible
    // focus at all. The gold is already the button's boundary; focus just
    // makes more of it, so nothing shifts position when it lands.
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val outerRule = if (focused) FrameWidth * 2 else FrameWidth

    val label = when {
        !expedition.isPlayable -> stringResource(R.string.expedition_locked)
        summary.isComplete -> stringResource(R.string.home_view_in_museum)
        summary.restored == 0 -> stringResource(R.string.home_start_expedition)
        else -> stringResource(R.string.home_continue_expedition)
    }

    // Only the *invitation* pulses. A completed expedition has nothing
    // left to invite you into and a locked one cannot be entered, so in
    // both cases a beckoning button would be telling a small lie.
    val pulse = ctaPulse(active = expedition.isPlayable && !summary.isComplete)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LaurelSprig(R.drawable.laurel_sprig_left)

        Button(
            onClick = {
                if (summary.isComplete) onViewInMuseum(expedition.id) else onContinue(expedition.id)
            },
            enabled = expedition.isPlayable,
            interactionSource = interactions,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = CtaMinHeight)
                // Before the clip, so the rule and the fill swell together
                // and the whole pill scales as one object. The lambda form
                // of `graphicsLayer`, so a frame of the pulse costs a layer
                // update and nothing else -- no recomposition, and no
                // re-measure to shove the laurels around.
                //
                // Scaling does not re-layout, which is the point and also
                // the hazard: the pill grows into the 6dp gap beside it
                // rather than pushing the sprigs aside. At
                // [CtaPulseGrowth] each edge travels ~3dp, so the gap
                // absorbs it on a 360dp screen as well as a 412dp one.
                .graphicsLayer {
                    val scale = 1f + pulse * CtaPulseGrowth
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                // The doors' material and the doors' rule, at pill size:
                // one gold outline over [heroSurfaceGradient], not the
                // card's double frame. The button is a sibling of the two
                // shortcuts, so it is built the same way.
                .background(heroSurfaceGradient(enabled = expedition.isPlayable))
                .border(outerRule, goldFrame(), shape),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                // [heroOnSurface], not `heroCtaOnColor`. The button is cut
                // from the card material now, and in light mode that is
                // parchment -- the cream a teal pill used to carry would
                // be ~1.05:1 on it, i.e. invisible. This is brown ink by
                // day and cream by night, 11.5:1 at worst either way.
                contentColor = colors.heroOnSurface,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = colors.heroOnSurfaceMuted,
            ),
            shape = shape,
            // The default content padding is sized for a compact Material
            // button; this one is a 50dp pill and needs its own.
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        ) {
            // The label centres itself in the pill while the chevron keeps
            // the trailing edge -- a plain Row would glue the two together
            // and float the pair in the middle. The end padding reserves
            // the chevron's lane so a long or translated label is pushed to
            // wrap rather than slid underneath it.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    style = RelicTheme.type.actionLabel,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = ChevronSize + 8.dp),
                )
                PlayGlyph(
                    tint = colors.heroOnSurface,
                    size = ChevronSize,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }

        LaurelSprig(R.drawable.laurel_sprig_right)
    }
}

/**
 * The CTA's idle pulse, as a 0..1 phase to be scaled by [CtaPulseGrowth].
 *
 * Unit-free on purpose: the caller turns the phase into whatever transform
 * it wants inside its own `graphicsLayer`, so nothing here has to know it
 * is driving a zoom rather than a slide.
 *
 * Returns a flat `0f` -- and starts no transition at all -- when the motion
 * is unwanted, so a device with animations switched off is not quietly
 * driving an invisible animation at sixty frames a second.
 *
 * @param active whether the button is currently an invitation worth making.
 */
@Composable
private fun ctaPulse(active: Boolean): Float {
    // Read unconditionally, before any early exit: short-circuiting it
    // behind `active` would make a plain settings read appear and vanish
    // from the composition depending on the expedition's state, which is a
    // lot of subtlety to buy nothing.
    val motionEnabled = rememberMotionEnabled()
    if (!active || !motionEnabled) return 0f

    val transition = rememberInfiniteTransition(label = "ctaPulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            // Sine in *and* out: the pill eases away from both ends of the
            // swell, which is what makes it read as breathing rather than
            // as something being inflated and let go. An asymmetric curve,
            // or a linear one, both look mechanical here.
            animation = tween(CtaPulsePeriodMillis, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ctaPulsePhase",
    )
    return phase
}

/**
 * One of the two painted sprigs flanking the CTA.
 *
 * The painted asset rather than `LaurelSprigGlyph`: at [LaurelSize] there
 * is room for the highlights and shading the vector cannot carry, and these
 * are pure decoration, so the fixed gold of the painting is free to ignore
 * the theme. The glyph is still the right answer at the 16dp the map draws
 * it.
 */
@Composable
private fun LaurelSprig(@DrawableRes art: Int) {
    Image(
        painter = painterResource(art),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(LaurelSize),
    )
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
private val CtaMinHeight = 50.dp

/**
 * How much bigger the CTA gets at the peak of its pulse, as a fraction.
 *
 * Bounded by its neighbours rather than by taste. The pill is ~204dp wide
 * with a 6dp gap to each laurel sprig, and a scale transform grows into
 * that gap instead of pushing the sprigs aside, so each edge may travel at
 * most 6dp. 3% spends about half of that (~3dp, and ~2.3dp on a 360dp
 * screen) -- clearly visible, with the collision still a long way off.
 *
 * It is also the ceiling on how soft the label is allowed to go: the
 * layer is rasterised once and scaled, so the text blurs in proportion.
 * At 3% that is imperceptible; by 6% it is not, quite apart from the
 * sprigs being hit by then.
 */
private const val CtaPulseGrowth = 0.03f

/**
 * Time for one leg of the pulse -- swelling out, then the same again
 * coming back.
 *
 * Near a resting breath, nudged slightly quicker than a lull because this
 * one is meant to catch the eye. Appreciably faster and it starts to nag,
 * which on the element the screen most wants you to press is exactly the
 * wrong feeling.
 */
private const val CtaPulsePeriodMillis = 1200
private val ChevronSize = 16.dp
/**
 * The painted sprigs flanking the CTA.
 *
 * Grown from 38dp, where they read as a pair of commas. The concept draws
 * them as a real flourish either side of the button -- close to the pill's
 * own height -- and at the smaller size the detail the painting carries was
 * simply thrown away.
 */
private val LaurelSize = 62.dp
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
