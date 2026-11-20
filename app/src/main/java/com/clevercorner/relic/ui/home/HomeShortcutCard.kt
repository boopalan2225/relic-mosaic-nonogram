package com.clevercorner.relic.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.data.art.rememberChromePainter
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.SquareCorner
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * How one shortcut illustration is staged inside its card.
 *
 * The two assets are 1.37:1 and 1.73:1 with very different transparent
 * margins, so handing both the same `ContentScale.Fit` and the same padding
 * -- which is what Home did -- guarantees they render at different
 * *apparent* sizes even though the code treats them identically. Equal
 * treatment of unequal things is not fairness; it is a bug with good
 * intentions.
 *
 * The fix is not to re-crop the masters -- that throws pixels away and
 * hides the decision inside a binary -- but to state each asset's staging
 * in code, next to the asset it belongs to.
 *
 * @param maxWidthFraction share of the illustration area the art may span.
 * @param maxHeightFraction the same, vertically. The art fits inside both.
 * @param offsetY positive moves the art **down** within its area.
 */
@Immutable
internal data class ShortcutArtPlacement(
    val maxWidthFraction: Float,
    val maxHeightFraction: Float,
    val offsetY: Dp = 0.dp,
)

/**
 * The two doors off Home. Everything else is reached through one of them.
 *
 * ### Why `IntrinsicSize.Max` rather than two square cards
 *
 * The concept's cards are square, and the obvious expression of that --
 * `Modifier.aspectRatio(1f)` on each -- ties card height to card width and
 * therefore to the *screen*. At a 2.0 font scale the two lines of
 * description no longer fit in that box and are clipped, and no amount of
 * page scrolling helps, because the card itself is the thing that is too
 * short.
 *
 * So the row takes its height from whichever card's content is taller, with
 * a square floor ([minSide]) underneath. At ordinary font scales the floor
 * wins and both cards are square, as drawn. At large ones they grow
 * together, stay equal, and the page scrolls. Square is the target here,
 * not a promise kept at the cost of legibility.
 *
 * @param minSide the square floor: the width one card will occupy.
 */
@Composable
internal fun HomeShortcutsRow(
    minSide: Dp,
    onDailyDig: () -> Unit,
    onMuseum: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A fixed height for the illustration rather than a share of whatever
    // the card turns out to be. Both alternatives were worse: `weight`
    // reports nothing during the intrinsic pass, and letting the Image size
    // itself hands the row the *painting's* dimensions -- 523x381 px of
    // `nodpi` asset, which is a different number of dp on every density.
    // The card's height would then have quietly depended on the screen it
    // was drawn on.
    val artHeight = minSide * ShortcutArtShare

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ShortcutGap),
    ) {
        HomeShortcutCard(
            title = stringResource(R.string.nav_daily_dig),
            tagline = stringResource(R.string.home_daily_dig_tagline),
            art = R.drawable.shortcut_daily_dig,
            placement = DailyDigArt,
            artHeight = artHeight,
            onClick = onDailyDig,
            modifier = Modifier.weight(1f),
        )

        HomeShortcutCard(
            title = stringResource(R.string.nav_museum),
            tagline = stringResource(R.string.home_museum_tagline),
            art = R.drawable.shortcut_museum,
            placement = MuseumArt,
            artHeight = artHeight,
            onClick = onMuseum,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * One door: a framed painting with its name and its promise under it.
 *
 * The tagline is a promise about what is behind the door, not a counter.
 * Live counts ("4 of 60 Artifacts") used to sit here and were dropped with
 * the concept's blessing: they made the two doors look like status rows, and
 * both numbers are stated plainly on the screens they describe anyway.
 *
 * The whole card is one target: the click lands on the outer column rather
 * than on the image or the title, so there is no dead strip between them
 * and a screen reader hears a single button instead of three things.
 */
@Composable
private fun HomeShortcutCard(
    title: String,
    tagline: String,
    @DrawableRes art: Int,
    placement: ShortcutArtPlacement,
    artHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(SquareCorner)

    Column(
        modifier = modifier
            .clip(shape)
            .background(heroSurfaceGradient())
            // The same lit gold rule the hero card wears, from the same
            // source, so all three framed squares are lit from one
            // direction. See [goldFrame].
            .border(FrameWidth, goldFrame(), shape)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(FrameWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShortcutArt(
            art = art,
            placement = placement,
            modifier = Modifier.fillMaxWidth().height(artHeight),
        )

        Text(
            text = title,
            style = RelicTheme.type.cardTitle,
            color = colors.heroOnSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = tagline,
            style = RelicTheme.type.body,
            color = colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp).padding(bottom = 12.dp),
        )
    }
}

/**
 * The illustration and the ground it stands on.
 *
 * The art is transparent, so it needs a ground of its own -- the same wash
 * in both cards, which is what lets a trowel and a temple painted at
 * different scales read as a matched pair. It is a *backdrop*, never a tint
 * laid over the picture: the palette keeps artwork in its true colours in
 * both themes, and a blanket scrim over the dark-theme assets would be the
 * exact thing that rule forbids.
 */
@Composable
private fun ShortcutArt(
    @DrawableRes art: Int,
    placement: ShortcutArtPlacement,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Box(
        modifier = modifier.background(
            // Fades to transparent rather than to a colour of its own, so
            // the card's gradient carries on underneath and the wash can
            // never drift out of step with it. It used to end on a flat
            // `heroSurface`, which meant two places had to agree about what
            // colour the card was at this exact height.
            Brush.verticalGradient(listOf(colors.shortcutArtWash, Color.Transparent))
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = rememberChromePainter(art),
            // Decorative: the title underneath already names the
            // destination, and "painting of a trowel" would make a screen
            // reader say the same thing twice.
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .padding(top = 10.dp)
                .fillMaxWidth(placement.maxWidthFraction)
                .fillMaxHeight(placement.maxHeightFraction)
                .graphicsLayer { translationY = placement.offsetY.toPx() },
        )
    }
}

/**
 * Daily Dig: the narrower asset, carried a little high.
 *
 * Its mound of soil has deep transparent margin beneath it, so filling the
 * area leaves the trowel hovering above a gap. Lifting it puts the handle
 * near the top of the illustration area, where the concept has it, and
 * closes the hole underneath.
 */
private val DailyDigArt = ShortcutArtPlacement(
    maxWidthFraction = 0.88f,
    maxHeightFraction = 0.96f,
    offsetY = (-4).dp,
)

/**
 * Museum: the wider asset, sat a little low.
 *
 * The temple's steps are its visual baseline, and they want to sit level
 * with the soil mound opposite rather than level with the *frame*. Wider
 * and lower by a few dp is what makes the two illustrations weigh the same
 * -- and is why these numbers differ instead of being factored into one
 * shared padding. The shared padding was the original mistake.
 */
private val MuseumArt = ShortcutArtPlacement(
    maxWidthFraction = 0.96f,
    maxHeightFraction = 0.88f,
    offsetY = 4.dp,
)

/**
 * Share of the square card given to the illustration.
 *
 * The concept spends a little over half the card on the picture and the
 * rest on two lines of type. At the top of the 52-57% range because the
 * English descriptions wrap to two lines and want the room.
 *
 * The art keeps this height when type grows; the card gets taller instead
 * of the picture getting smaller. Any slack left over lands below the
 * description, which is the breathing room the concept draws there.
 */
private const val ShortcutArtShare = 0.50f

/** Gap between the two doors. About 3% of the reference width. */
internal val ShortcutGap = 14.dp
