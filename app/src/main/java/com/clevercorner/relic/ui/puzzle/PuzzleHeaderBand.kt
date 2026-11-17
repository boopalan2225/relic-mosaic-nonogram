package com.clevercorner.relic.ui.puzzle

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.SettingsButton
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlin.math.roundToInt

/**
 * The plot's nameplate: who you are digging, how far in, and the way out.
 *
 * A **plaque**, not a painted band. The map's header shows the expedition's
 * painting edge to edge because the map is where you choose one; by the
 * time you are on a plot you have chosen, and a full-bleed painting behind
 * a title is just a tall thing between you and the puzzle. So the art is
 * demoted to a medallion in an arch at the right -- enough to say which
 * expedition this is, in a quarter of the height -- and the rest is flat
 * panel the type can sit on without a scrim.
 *
 * Same bitmap as the map band ([HeaderScene.EXPEDITION]), cropped harder.
 * No new asset ships for this.
 */
@Composable
fun PuzzleHeaderBand(
    title: String,
    plotLabel: String,
    progress: Float,
    found: Int,
    target: Int,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(bottomStart = PlaqueCorner, bottomEnd = PlaqueCorner)

    Box(
        modifier
            .fillMaxWidth()
            .height(PlaqueHeight)
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(colors.jewelPanel, colors.jewelPanelDeep)),
            )
            .border(PlaqueRule, goldFrame(), shape),
    ) {
        ArchMedallion(Modifier.align(Alignment.CenterEnd))

        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = ChromeInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BackButton(onBack)

            Column(
                // Stops at the medallion rather than running under it: a
                // long expedition title ellipsised against a mosaic face
                // is unreadable in a way no contrast token can fix.
                modifier = Modifier.width(TitleWidth),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.jewelOnPanel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = plotLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.jewelOnPanelMuted,
                    maxLines = 1,
                )
                ProgressRail(progress = progress, found = found, target = target)
            }

            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                SettingsButton(onSettings)
            }
        }
    }
}

/**
 * The expedition's painting, seen through an arch.
 *
 * The shape is the same one the mosaics themselves sit in all over this
 * app's artwork, which is why a crop this aggressive still reads as
 * deliberate rather than as a picture that did not fit.
 */
@Composable
private fun ArchMedallion(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(topStartPercent = 52, bottomStartPercent = 14)

    Box(
        modifier
            .width(MedallionWidth)
            .fillMaxHeight()
            .padding(vertical = MedallionInset)
            .clip(shape)
            .border(PlaqueRule, goldFrame(), shape),
    ) {
        Image(
            painter = painterResource(HeaderScene.EXPEDITION.drawableFor(RelicTheme.isDark)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // The subject -- the mosaic face -- lives at the far right of a
            // very wide painting. Same bias the map band uses, for the same
            // reason, read from the same place.
            alignment = androidx.compose.ui.BiasAlignment(
                horizontalBias = HeaderScene.EXPEDITION.focusFor(RelicTheme.isDark),
                verticalBias = 0f,
            ),
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        )
    }
}

/**
 * The capsule bar: how much of the picture is out of the ground.
 *
 * Quarter notches are cut into the track, so "nearly halfway" is a thing
 * the player can see rather than compute, and the tesserae count rides at
 * the end of the bar where it labels the thing it describes.
 */
@Composable
private fun ProgressRail(progress: Float, found: Int, target: Int) {
    val colors = RelicTheme.colors
    val fraction = progress.coerceIn(0f, 1f)
    // Animated: a stroke that fills twelve cells should read as the bar
    // *moving*, not as a different bar appearing.
    val shown by animateFloatAsState(targetValue = fraction, label = "puzzleProgress")
    val description = stringResource(R.string.puzzle_progress, (fraction * 100).roundToInt())
    val fill = Brush.verticalGradient(listOf(colors.goldSoft, colors.gold))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 3.dp),
    ) {
        Canvas(
            Modifier
                .weight(1f)
                .height(RailHeight)
                .clip(RoundedCornerShape(percent = 50))
                .semantics { contentDescription = description },
        ) {
            drawRect(color = colors.jewelFieldDeep)
            if (shown > 0f) {
                drawRect(brush = fill, size = Size(size.width * shown, size.height))
            }
            val notch = NotchWidth.toPx()
            for (mark in Milestones) {
                drawRect(
                    color = colors.jewelField,
                    topLeft = androidx.compose.ui.geometry.Offset(
                        x = size.width * mark - notch / 2f,
                        y = 0f,
                    ),
                    size = Size(notch, size.height),
                )
            }
        }

        Text(
            text = stringResource(R.string.puzzle_tiles, found, target),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.jewelOnPanelMuted,
            maxLines = 1,
        )
    }
}

/**
 * Tall enough for a two-line title and the bar, and not one dp more --
 * every dp here is a dp the board does not get.
 */
private val PlaqueHeight = 132.dp
private val PlaqueCorner = 26.dp
private val PlaqueRule = 1.5.dp
private val ChromeInset = 12.dp

private val TitleWidth = 200.dp
private val MedallionWidth = 104.dp
private val MedallionInset = 10.dp

private val RailHeight = 9.dp
private val NotchWidth = 2.dp
private val Milestones = listOf(0.25f, 0.5f, 0.75f)
