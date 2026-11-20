package com.clevercorner.relic.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * A small cloth banner with pointed ends, lettered in the eyebrow style.
 *
 * Lifted out of Home's expedition card ("CURRENT EXPEDITION") when Settings
 * and the Wallet wanted the same device. One ribbon, three screens -- two
 * hand-cut copies is how one ends up with fatter tips than the other.
 *
 * Callers that straddle a card's top edge pad the card by half of
 * [RibbonHeight], the way Home does.
 */
@Composable
fun RelicRibbon(label: String, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    Box(
        modifier = modifier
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
 * A ribbon with a gold rule running out of each side of it: a heading for a
 * *run* of cards, where [RelicRibbon] straddling one card's edge would be
 * labelling only the first of them.
 */
@Composable
fun RibbonHeading(label: String, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RibbonRule(fadeToStart = true, color = colors.heroFrame, modifier = Modifier.weight(1f))
        RelicRibbon(label)
        RibbonRule(fadeToStart = false, color = colors.heroFrame, modifier = Modifier.weight(1f))
    }
}

/** A hairline that dissolves at its outer end, so the heading does not look ruled-off. */
@Composable
private fun RibbonRule(fadeToStart: Boolean, color: Color, modifier: Modifier = Modifier) {
    val ends = listOf(Color.Transparent, color)
    Box(
        modifier
            .height(RuleHeight)
            .background(Brush.horizontalGradient(if (fadeToStart) ends else ends.reversed())),
    )
}

internal val RibbonHeight = 28.dp
private val RibbonTextInset = 20.dp
private val RuleHeight = 1.5.dp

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
