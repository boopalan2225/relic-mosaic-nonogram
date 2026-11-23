package com.clevercorner.relic.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Coins, written down: a struck coin and a number.
 *
 * The atom every money-shaped thing in the app is built from -- the purse
 * in a header, the price on a locked card, the reward on a finished plot.
 * One composable so a coin is always the same object at the same weight
 * beside its figure, rather than three Rows that agree today and drift by
 * two dp each the next time one of them is touched.
 *
 * The glyph is marked decorative by folding both parts into a single
 * spoken label: "12 coins" is one fact, and a screen reader announcing an
 * unlabelled image followed by a bare numeral is two-thirds of one.
 *
 * The figure itself rolls to a new value rather than snapping to it --
 * every coin display in the app is built from this one composable, so
 * that is one change that makes every purse, price and reward in Relic
 * feel like coins landing rather than a label updating. Not gated on
 * reduced motion: a brief, one-shot roll to a new value is the same
 * category [com.clevercorner.relic.ui.puzzle.PuzzleLives]' loss beat is,
 * not the ambient, never-ending kind WCAG 2.2.2 is actually about. A
 * caller whose [amount] never changes across its own lifetime (a locked
 * card's price tag, say) never sees it animate at all.
 */
@Composable
fun CoinAmount(
    amount: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    glyphSize: Dp = 16.dp,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val spoken = pluralStringResource(R.plurals.coins_amount, amount, amount)
    val displayedAmount by animateIntAsState(
        targetValue = amount,
        animationSpec = tween(durationMillis = CoinRollMillis),
        label = "coin-amount-roll",
    )
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinGlyph(tint, size = glyphSize)
        Text(
            text = displayedAmount.toString(),
            style = style,
            fontWeight = FontWeight.Bold,
            color = tint,
        )
    }
}

/** How long [CoinAmount] takes to roll from one value to the next. */
private const val CoinRollMillis = 500

/**
 * The purse, as a gold-framed chip.
 *
 * Cut from [heroSurfaceGradient] and ruled with [goldFrame], the same
 * material as Home's doors and the Settings pill, so the balance reads as
 * another object on the table rather than a HUD element bolted over the
 * painting.
 *
 * @param onClick optional, and the one thing that makes this a button
 *   rather than a readout: every screen that shows the purse also wants it
 *   to be the door into the wallet (recent activity, the earning methods,
 *   the referral code). Null where it is purely informational -- today,
 *   nowhere; kept for a screen that wants the number without the door.
 * @param shimmer a slow diagonal glint that sweeps the chip, as if light
 *   were catching a struck coin. Off by default -- a chip that sits in
 *   every header (Museum, the category browser) does not need to twinkle
 *   everywhere it appears, and a constant shimmer on a small, frequently-
 *   visible control would stop reading as treasure and start reading as a
 *   loading spinner. [HomeHeader] turns it on for the one purse a player
 *   actually lands on. Gated on [rememberMotionEnabled]: this is ambient,
 *   looping decoration, the same category as [com.clevercorner.relic.ui.coins.GoldGlow].
 */
@Composable
fun CoinPurse(
    coins: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shimmer: Boolean = false,
) {
    val colors = RelicTheme.colors
    // heroOnSurface rather than gold: the chip's own fill is already
    // warm, and gold-on-gold is the one pairing in this palette that
    // cannot be made to clear 4.5:1 in both themes.
    GoldPill(
        modifier = modifier,
        onClick = onClick,
        onClickLabel = stringResource(R.string.cd_open_wallet),
        shimmer = shimmer,
    ) {
        CoinAmount(amount = coins, tint = colors.heroOnSurface)
    }
}

/**
 * The gold-ruled pill every small header readout wears: a warm fill, a gold
 * frame, and -- when [onClick] is given -- the one shape of button that goes
 * with them.
 *
 * Pulled out of [CoinPurse] so the purse and the ad-free timer beside it are
 * the same object, not two things that look nearly alike. A change to the
 * pill's look is one edit.
 *
 * @param onClickLabel what a screen reader says the tap does. Only used with [onClick].
 */
@Composable
fun GoldPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    shimmer: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            .clip(shape)
            .background(heroSurfaceGradient())
            .then(if (shimmer) Modifier.purseShimmer() else Modifier)
            .border(FrameWidth, goldFrame(), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                } else Modifier,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * A soft diagonal highlight sweeping left to right across whatever it is
 * attached to, on an endless loop -- the light-catching-metal read
 * [CoinPurse]'s `shimmer` parameter asks for.
 *
 * Drawn as an extra pass in [drawWithContent] rather than a sibling
 * overlay `Box`: the sweep must land *inside* the chip's own clip and
 * *under* its gold border (added to the modifier chain after this one), or
 * it either bleeds past the pill's rounded corners or washes out the rule
 * that is supposed to stay crisp.
 */
@Composable
private fun Modifier.purseShimmer(): Modifier {
    val sweep = rememberAmbientPulse(
        periodMillis = ShimmerCycleMillis,
        label = "purse-shimmer",
        from = -0.6f,
        to = 1.6f,
        easing = LinearEasing,
        repeatMode = RepeatMode.Restart,
        rest = Float.NEGATIVE_INFINITY,
        // One sweep per ambient beat: light catching metal now and then,
        // rather than the whole window re-rendering forever.
        burstCycles = 1,
    )
    // `drawWithCache` rather than `drawWithContent`: the colour stops never
    // change, so the gradient's shader is built once per size instead of
    // once per frame. Only the band's position moves, and `sweep.value` is
    // read inside the draw block, so a frame of the glint costs a redraw of
    // this one node -- not a recomposition of the chip and everything in it.
    return this.drawWithCache {
        val bandHalfWidth = size.width * 0.18f
        onDrawWithContent {
            drawContent()
            val centerX = size.width * sweep.value
            if (!centerX.isFinite()) return@onDrawWithContent
            drawRect(
                brush = Brush.linearGradient(
                    colorStops = ShimmerStops,
                    start = Offset(centerX - bandHalfWidth, 0f),
                    end = Offset(centerX + bandHalfWidth, size.height),
                ),
            )
        }
    }
}

/**
 * The glint's colour ramp. Hoisted to a constant because it never varies:
 * rebuilding the array per frame was allocating a fresh `ShaderBrush`, and
 * a fresh `ShaderBrush` has an empty shader cache, so it was also building
 * a new `android.graphics.LinearGradient` every single frame.
 */
private val ShimmerStops = arrayOf(
    0f to Color.Transparent,
    0.5f to Color.White.copy(alpha = ShimmerAlpha),
    1f to Color.Transparent,
)

/** How long one shimmer sweep takes to cross the purse. */
private const val ShimmerCycleMillis = 2800

/** Brightest point of the shimmer band. Low -- a glint, not a flashbulb. */
private const val ShimmerAlpha = 0.32f
