package com.clevercorner.relic.ui.common

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.annotation.DrawableRes
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Which material the pill is cut from.
 *
 * One knob rather than a `fill` plus a `contentColor`, because those two are
 * not independent: every pairing has a contrast guarantee behind it, and a
 * caller free to combine them is a caller free to put cream lettering on
 * parchment. The enum makes the illegal combinations unspellable.
 */
enum class PillFill {
    /** Home's doors and hero CTA: the card material, gold rule, ink lettering. */
    CARD,

    /** The map's "Continue Digging": the action teal, cream lettering. */
    ACTION,
}

/**
 * The app's one primary action: a gold-rimmed pill, flanked by laurels,
 * breathing gently while it waits to be pressed.
 *
 * Lifted out of Home's expedition card so the map screen could stop drawing
 * its own. Two screens with two hand-built "important button"s is how one of
 * them ends up with a different focus treatment, a different disabled state
 * and a pulse that runs at a different speed.
 *
 * @param pulsing whether this is an invitation worth making. A locked or
 *   finished action should sit still; a beckoning button that leads nowhere
 *   is a small lie told sixty times a second.
 * @param laurels the painted sprigs either side. Off for pills that sit in a
 *   row with other controls, where two flourishes become clutter.
 */
@Composable
fun PrimaryActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pulsing: Boolean = true,
    laurels: Boolean = true,
    fill: PillFill = PillFill.CARD,
    minHeight: Dp = PillMinHeight,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(percent = 50)

    // Keyboard and D-pad focus thickens the outer rule. Material's ripple
    // answers *touch* and says nothing to someone arriving by keyboard or
    // remote, which on a pill with no neighbours means no visible focus at
    // all. The gold is already the button's boundary; focus just makes more
    // of it, so nothing shifts position when it lands.
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val outerRule = if (focused) FrameWidth * 2 else FrameWidth

    // A disabled pill always recedes to the card material, whichever fill it
    // wears when alive: "unavailable" is one look in this app, not two.
    val background = when {
        !enabled -> heroSurfaceGradient(enabled = false)
        fill == PillFill.ACTION -> heroAccentGradient()
        else -> heroSurfaceGradient()
    }
    val contentColor =
        if (fill == PillFill.ACTION) colors.heroCtaOnColor else colors.heroOnSurface

    val pulse = ctaPulse(active = enabled && pulsing)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (laurels) LaurelSprig(R.drawable.laurel_sprig_left)

        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactions,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = minHeight)
                // Before the clip, so the rule and the fill swell together
                // and the whole pill scales as one object. The lambda form
                // of `graphicsLayer`, so a frame of the pulse costs a layer
                // update and nothing else -- no recomposition, and no
                // re-measure to shove the laurels around.
                //
                // Scaling does not re-layout, which is the point and also
                // the hazard: the pill grows into the 6dp gap beside it
                // rather than pushing the sprigs aside. At [CtaPulseGrowth]
                // each edge travels ~3dp, so the gap absorbs it on a 360dp
                // screen as well as a 412dp one.
                .graphicsLayer {
                    val scale = 1f + pulse * CtaPulseGrowth
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(background)
                .border(outerRule, goldFrame(), shape),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = contentColor,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = colors.heroOnSurfaceMuted,
            ),
            shape = shape,
            // The default content padding is sized for a compact Material
            // button; this one is a 50dp-plus pill and needs its own.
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
                    tint = if (enabled) contentColor else colors.heroOnSurfaceMuted,
                    size = ChevronSize,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }

        if (laurels) LaurelSprig(R.drawable.laurel_sprig_right)
    }
}

/**
 * The CTA's idle pulse, as a 0..1 phase to be scaled by [CtaPulseGrowth].
 *
 * Unit-free on purpose: the caller turns the phase into whatever transform
 * it wants inside its own `graphicsLayer`, so nothing here has to know it is
 * driving a zoom rather than a slide.
 *
 * Returns a flat `0f` -- and starts no transition at all -- when the motion
 * is unwanted, so a device with animations switched off is not quietly
 * driving an invisible animation at sixty frames a second.
 */
@Composable
private fun ctaPulse(active: Boolean): Float {
    // Read unconditionally, before any early exit: short-circuiting it behind
    // `active` would make a plain settings read appear and vanish from the
    // composition depending on the button's state, which is a lot of subtlety
    // to buy nothing.
    val motionEnabled = rememberMotionEnabled()
    if (!active || !motionEnabled) return 0f

    val transition = rememberInfiniteTransition(label = "ctaPulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            // Sine in *and* out: the pill eases away from both ends of the
            // swell, which is what makes it read as breathing rather than as
            // something being inflated and let go.
            animation = tween(CtaPulsePeriodMillis, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ctaPulsePhase",
    )
    return phase
}

/**
 * One of the two painted sprigs flanking the pill.
 *
 * The painted asset rather than `LaurelSprigGlyph`: at [LaurelSize] there is
 * room for the highlights and shading the vector cannot carry, and these are
 * pure decoration, so the fixed gold of the painting is free to ignore the
 * theme. The glyph is still the right answer at 16-20dp.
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

/** Default pill height. Comfortably past the 48dp minimum for controls. */
val PillMinHeight = 50.dp

/**
 * How much bigger the pill gets at the peak of its pulse, as a fraction.
 *
 * Bounded by its neighbours rather than by taste. A scale transform grows
 * into the 6dp gap beside the laurels instead of pushing them aside, so each
 * edge may travel at most 6dp. 3% spends about half of that -- clearly
 * visible, with the collision a long way off. It is also the ceiling on how
 * soft the label may go: the layer is rasterised once and scaled, so the
 * text blurs in proportion.
 */
private const val CtaPulseGrowth = 0.03f

/** Time for one leg of the pulse. Near a resting breath, nudged quicker. */
private const val CtaPulsePeriodMillis = 1200

private val ChevronSize = 16.dp

/** Close to the pill's own height, as the concept draws the flourish. */
private val LaurelSize = 62.dp
