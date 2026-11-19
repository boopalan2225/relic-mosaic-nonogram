package com.clevercorner.relic.ui.puzzle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.HeartGlyph
import com.clevercorner.relic.ui.common.RewardedAdState
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.common.rememberRewardedAdController
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Lives, as [LIFE_BUDGET] hearts on the plinth.
 *
 * This was a row of lamp-flame teardrops before a playtest flagged them as
 * unreadable at a glance -- a flame needed a caption to mean \"life\", and a
 * status row that needs a caption has already lost. A heart needs none:
 * every player has seen it mean exactly this in a dozen other games.
 *
 * Always draws the full budget: a spent heart is an empty outline in the
 * place it used to beat, not a gap. A row that shrinks as you lose makes
 * \"two left\" and \"two to begin with\" look identical, which is the one
 * thing this control exists to tell apart.
 *
 * ### Red, and moving
 *
 * The hearts were gold and 16dp, which put them in the same colour and
 * roughly the same weight as the progress bar beside them and the frame
 * around the board -- so the one piece of jeopardy on the screen was
 * camouflaged by the decoration. They are [RelicColors.mistake] now,
 * the colour the board already flashes when a mark goes wrong, so losing
 * a heart and the cell that cost it are plainly the same event.
 *
 * They move twice, and only for cause: a thump when one is actually lost
 * (see [rememberLossBeat]) and a slow double-beat on the final heart
 * (see [rememberLastLifePulse]). Idle decoration on a status row is
 * noise; a row that moves only when the news is bad is a signal.
 */
@Composable
fun LivesRow(livesRemaining: Int, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val description = pluralStringResource(
        R.plurals.puzzle_lives_remaining,
        livesRemaining,
        livesRemaining,
    )
    val loss = rememberLossBeat(livesRemaining)
    val pulse = rememberLastLifePulse(active = livesRemaining == 1)

    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(HeartGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(LIFE_BUDGET) { index ->
            val lit = index < livesRemaining
            // The newest casualty is the one worth looking at, so the
            // heart shrinks into its outline rather than cutting to it.
            val settle = animateFloatAsState(
                targetValue = if (lit) 1f else SpentScale,
                label = "life$index",
            )
            HeartGlyph(
                tint = if (lit) colors.mistake else colors.heroOnSurfaceMuted,
                lit = lit,
                size = HeartSize,
                // The lambda form of `graphicsLayer`, not `Modifier.scale`.
                // `scale` takes its factor eagerly, so all three of these
                // animations would have to be unwrapped in the composable
                // body -- and the last-life pulse never stops, so that is
                // this entire row recomposing at sixty frames a second for
                // as long as the player is on one heart. Read inside the
                // block, a frame costs a layer update.
                //
                // A spent heart takes no part in either animation. It is
                // a record of something that already happened, and a
                // hollow outline throbbing for attention is a lie.
                modifier = Modifier.graphicsLayer {
                    val factor =
                        if (lit) settle.value * loss.value * pulse.value else settle.value
                    scaleX = factor
                    scaleY = factor
                },
            )
        }
    }
}

/**
 * One thump, when a heart is actually lost.
 *
 * Keyed on the *direction* of the change rather than on the value, so
 * refilling from an ad and arriving on the screen are both silent -- a
 * row that jumps whenever the number changes would celebrate getting
 * lives back in the same language it uses to report losing them.
 *
 * Not gated on [rememberMotionEnabled]: this is a one-shot response to
 * something the player just did, which WCAG SC 2.2.2 is explicitly not
 * about. It is the same category as the board's red flash.
 */
@Composable
private fun rememberLossBeat(livesRemaining: Int): State<Float> {
    val beat = remember { Animatable(1f) }
    var previous by remember { mutableIntStateOf(livesRemaining) }

    LaunchedEffect(livesRemaining) {
        val lost = livesRemaining < previous
        previous = livesRemaining
        if (!lost) return@LaunchedEffect
        beat.animateTo(LossPunch, tween(durationMillis = 110))
        beat.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }
    // `asState()`, not `.value`: the caller unwraps it inside its
    // `graphicsLayer` block so the thump is a layer update rather than a
    // recomposition of the row.
    return beat.asState()
}

/**
 * The last heart beats, like a heart.
 *
 * Two thumps and a long rest rather than a sine wave in and out: the
 * second, smaller thump is the whole difference between \"this is a
 * heart\" and \"this is a button someone animated\". It runs only on the
 * final life, which is the only moment the information is urgent -- a
 * full row pulsing from the start would be ambience, and ambience is
 * what the eye learns to stop seeing.
 *
 * Gated on [rememberMotionEnabled] because this one *is* decoration by
 * WCAG's definition -- it starts on its own and never stops -- and the
 * number it decorates is already in the row, the colour and the content
 * description.
 */
@Composable
private fun rememberLastLifePulse(active: Boolean): State<Float> {
    val motion = rememberMotionEnabled()
    if (!active || !motion) return remember { mutableFloatStateOf(1f) }

    val transition = rememberInfiniteTransition(label = "lastLife")
    // Returned unwrapped, for the caller's `graphicsLayer` block to read at
    // draw time. Not `by`: see [rememberAmbientPulse]. This one keeps its
    // own `keyframes` spec rather than using that helper, because a
    // heartbeat is two beats and a rest, which a tween cannot express.
    return transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1700
                1f at 0
                1.22f at 130
                1f at 300
                1.13f at 430
                1f at 640
            },
        ),
        label = "lastLifeBeat",
    )
}

/**
 * The dig has stalled: every heart is spent.
 *
 * Two ways on, and the one that costs nothing is the one in the default
 * position. Restarting clears the plot; an ad refills the hearts and
 * leaves the board alone -- so the paid option is "keep your work", which
 * is a thing worth watching an ad for, rather than "continue at all",
 * which would make lives a toll gate.
 *
 * Dismissal is deliberately not wired to tap-outside or Back: there is no
 * sensible third state where the board is live with no hearts left.
 * Leaving the plot entirely is still one tap away behind the dialog.
 */
@Composable
fun OutOfLivesDialog(
    onRestart: () -> Unit,
    onLivesRefilled: () -> Unit,
) {
    val colors = RelicTheme.colors
    val controller = rememberRewardedAdController()

    AlertDialog(
        onDismissRequest = {},
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        icon = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(LIFE_BUDGET) {
                    HeartGlyph(colors.heroOnSurfaceMuted, lit = false, size = HeartSize)
                }
            }
        },
        title = {
            Text(
                text = stringResource(R.string.puzzle_lives_out_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.puzzle_lives_out_body),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (controller.state == RewardedAdState.UNAVAILABLE) {
                    Text(
                        text = stringResource(R.string.coins_ad_unavailable),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { controller.show(onLivesRefilled) },
                enabled = controller.state == RewardedAdState.READY,
            ) {
                Text(
                    text = stringResource(R.string.puzzle_lives_out_watch),
                    color = colors.gold,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onRestart) {
                Text(
                    text = stringResource(R.string.puzzle_lives_out_restart),
                    color = colors.textSecondary,
                )
            }
        },
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

/**
 * Big enough to be the thing you look at when it changes.
 *
 * It was 16dp, chosen as \"a status light on a 30dp plinth strip\", which
 * is the right size for something nobody needs to notice. Lives are the
 * only jeopardy in a game with no timer and no fail state, so they get
 * the width: three of these and their gaps cost about 74dp of a row they
 * share with the progress bar, which has the rest.
 */
private val HeartSize = 22.dp

private val HeartGap = 4.dp

/** How far a spent heart draws back from the row. */
private const val SpentScale = 0.82f

/** The thump on losing one. Big, because it is the news. */
private const val LossPunch = 1.38f
