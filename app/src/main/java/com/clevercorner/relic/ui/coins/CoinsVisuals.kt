package com.clevercorner.relic.ui.coins

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.FrameInset
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.InnerRuleWidth
import com.clevercorner.relic.ui.common.StarGlyph
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.innerHighlight
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Shared material for the wallet: the same framed-object recipe Home's hero
 * card and [com.clevercorner.relic.ui.catalog.ExpeditionUnlockDialog] are
 * built from -- gold outer rule, a sliver of inset, a faint inner
 * highlight -- so "the wallet" reads as one more object cut from the same
 * sheet of gold rather than a settings page wearing a coin icon.
 *
 * Every card on this screen is cut from this, the Treasury hero included:
 * the user asked for this screen to look like Home, and Home's own answer
 * to "how fancy" is that its hero card, its two doors and its CTA pill are
 * all the *same material at different sizes*. One shell, reused, is how
 * that stays true here instead of becoming four hand-tuned cards that
 * agree today and drift the next time one of them is touched.
 */
@Composable
fun WalletCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(heroSurfaceGradient())
            .border(FrameWidth, goldFrame(), shape)
            .padding(FrameInset)
            .border(InnerRuleWidth, innerHighlight(), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/**
 * A glyph set in a small gold-ringed medallion.
 *
 * Deliberately not a colour-washed [com.clevercorner.relic.ui.settings.IconChip]:
 * that component's tint wash is calibrated against flat `surface`, and nothing
 * checks whether a third accent colour still clears 4.5:1 once it is sitting
 * on [heroSurfaceGradient] instead. A ring in the same gold the card is
 * already framed in, and the glyph itself drawn in `heroOnSurface`, both
 * already carry a contrast guarantee on this material -- see
 * [com.clevercorner.relic.ui.common.CoinPurse]'s own reasoning for why
 * `heroOnSurface` and not a brand colour is what goes on this card.
 */
@Composable
fun WalletIconBadge(size: Dp = 40.dp, glyph: @Composable (Color) -> Unit) {
    val colors = RelicTheme.colors
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.heroSurfaceDeep)
            .border(1.dp, goldFrame(), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        glyph(colors.heroOnSurface)
    }
}

/** An uppercase, gold-dotted section label -- the same device Settings uses for its section headers. */
@Composable
fun WalletSectionLabel(text: String, color: Color = RelicTheme.colors.textSecondary, dot: Color = RelicTheme.colors.gold) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dot),
        )
        Text(text = text.uppercase(), style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/**
 * A soft, slow bloom of gold light behind a medallion.
 *
 * Purely decorative -- it carries no information a static glow wouldn't --
 * so it is the one thing on this screen gated by [rememberMotionEnabled]
 * rather than drawn unconditionally. A player with "remove animations" on
 * gets the same medallion, just not breathing.
 */
@Composable
fun GoldGlow(size: Dp, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val motionEnabled = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "wallet-glow")
    // Not `by`. Both readers below are draw-phase blocks, so unwrapping it
    // here would recompose this whole composable every frame of a glow that
    // changes nothing but pixels. See `rememberAmbientPulse`.
    val pulse = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionEnabled) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wallet-glow-pulse",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val scale = 1f + pulse.value * 0.08f
                scaleX = scale
                scaleY = scale
            }
            // `drawBehind` rather than `Modifier.background(brush)`: the
            // gradient's inner alpha rides the pulse, and `background` wants
            // its brush eagerly -- which would drag the read back up into
            // composition and undo the point of the layer block above.
            .drawBehind {
                // `size` here would resolve to this composable's `size: Dp`
                // parameter, not the DrawScope's, so the radius is taken
                // from the scope explicitly.
                val radius = this@drawBehind.size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.gold.copy(alpha = 0.35f + pulse.value * 0.1f),
                            colors.gold.copy(alpha = 0f),
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                )
            },
    )
}

/**
 * Three small stars, twinkling in and out around a medallion on their own
 * staggered clocks -- the difference between "a coin" and "treasure".
 *
 * Purely decorative and looping, so unlike [GoldGlow]'s always-on pulse
 * this one returns nothing at all when motion is reduced, rather than
 * freezing mid-twinkle: a star frozen at half-brightness reads as a
 * rendering bug, where simply not being there reads as intentional.
 *
 * Sized off the medallion it decorates, so the same call works for the
 * wallet's 84dp Treasury coin and Settings' smaller 44dp wallet badge --
 * one effect, not two hand-tuned copies.
 */
@Composable
fun CoinSparkles(size: Dp, modifier: Modifier = Modifier) {
    if (!rememberMotionEnabled()) return
    val colors = RelicTheme.colors
    val transition = rememberInfiniteTransition(label = "wallet-sparkle")
    // State, not value: each `Sparkle` reads its own inside a `graphicsLayer`.
    val twinkleA = sparkleAlpha(transition, delayMillis = 0)
    val twinkleB = sparkleAlpha(transition, delayMillis = 700)
    val twinkleC = sparkleAlpha(transition, delayMillis = 1400)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Sparkle(twinkleA, size, xFraction = -0.40f, yFraction = -0.36f, tint = colors.gold)
        Sparkle(twinkleB, size, xFraction = 0.38f, yFraction = -0.06f, tint = colors.gold)
        Sparkle(twinkleC, size, xFraction = -0.08f, yFraction = 0.40f, tint = colors.gold)
    }
}

@Composable
private fun sparkleAlpha(transition: InfiniteTransition, delayMillis: Int) = transition.animateFloat(
    initialValue = 0f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
        animation = keyframes {
            durationMillis = SparkleCycleMillis
            0f at 0
            1f at SparkleCycleMillis / 3
            0f at (SparkleCycleMillis * 2) / 3
        },
        initialStartOffset = StartOffset(delayMillis),
    ),
    label = "sparkle",
)

@Composable
private fun Sparkle(
    alpha: State<Float>,
    parentSize: Dp,
    xFraction: Float,
    yFraction: Float,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .offset(x = parentSize * xFraction, y = parentSize * yFraction)
            .graphicsLayer {
                val value = alpha.value
                this.alpha = value
                val scale = 0.5f + value * 0.5f
                scaleX = scale
                scaleY = scale
            },
    ) {
        StarGlyph(tint = tint, size = parentSize * 0.16f)
    }
}

private const val SparkleCycleMillis = 2200
