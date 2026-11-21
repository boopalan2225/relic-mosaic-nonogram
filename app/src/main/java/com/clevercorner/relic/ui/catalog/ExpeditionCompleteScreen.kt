package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.rememberFullArtwork
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.delay

/**
 * Expedition complete: the artwork, unobscured, and where to go next.
 *
 * **The one screen with no back control, and it is not an oversight.**
 * Back from here is the Map, and the Map navigates straight to this screen
 * again the moment it sees a completed expedition -- so a back arrow would
 * be a button whose only effect is to redraw the screen you are already
 * on. The ways out are the three buttons in the body: Museum, the next
 * expedition, or Home.
 */
@Composable
fun ExpeditionCompleteScreen(
    viewModel: CatalogViewModel,
    expeditionId: String,
    onMuseum: () -> Unit,
    onNextExpedition: (String) -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val summary = state.summaries.firstOrNull { it.expedition.id == expeditionId }
    // Never suggest an expedition the player cannot actually walk into:
    // not one whose puzzles are not installed (§3: the catalogue may
    // announce more than is generated), and not one still behind the
    // unlock gate either -- "Next Expedition" taking you to a locked map
    // would be the app picking your pocket's argument for you. The cards
    // that open those are already gated the same way; this is the second
    // gate, for the path that skips the card entirely.
    val next = state.summaries.firstOrNull {
        it.expedition.isPlayable && it.isUnlocked && !it.isComplete &&
            it.expedition.id != expeditionId
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) })
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.complete_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
        )

        if (summary != null) {
            val image by rememberFullArtwork(viewModel.artwork, summary.expedition.art)
            val unwrapping = rememberUnwrapping(ready = image != null)
            ArtworkFitted(
                image = image,
                asset = summary.expedition.art,
                placeholder = colors.plotCover,
                // Read at draw time, so the screen does not recompose on
                // every frame of the unwrapping.
                revealed = { unwrapping.value },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatioSafe(summary.expedition.art.size.aspect),
            )
            Text(
                text = stringResource(R.string.complete_body, summary.expedition.title),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.map_count, summary.restored, summary.total),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
        }

        Button(
            onClick = onMuseum,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.action),
        ) {
            Text(stringResource(R.string.complete_to_museum))
        }

        if (next != null) {
            Button(
                onClick = { onNextExpedition(next.expedition.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface),
            ) {
                Text(stringResource(R.string.complete_next), color = colors.textPrimary)
            }
        } else {
            // Deliberately Home, not "back". Back from here is the Map, and
            // the Map re-navigates to this very screen the moment it sees a
            // completed expedition -- popping would have bounced the player
            // straight into a loop with no way out but the gesture.
            Button(
                onClick = onHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface),
            ) {
                Text(stringResource(R.string.complete_to_home), color = colors.textPrimary)
            }
        }
    }
}

/**
 * The finale: the painting, bound in linen and lost in the dark, unwinds into
 * the light.
 *
 * It is the same "how dug up is it" number the Museum cards are drawn from,
 * run from 0 to 1 -- so the whole unwrapping is one animated float, not a
 * second renderer.
 *
 * Waits for [ready] (the full-size artwork) before starting, so the show does
 * not play out behind an empty frame. With animations switched off in the
 * system settings it skips the show and simply starts revealed: this is
 * decoration, and the screen's words already say what happened.
 */
@Composable
private fun rememberUnwrapping(ready: Boolean): Animatable<Float, *> {
    val motion = rememberMotionEnabled()
    val unwrapping = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(ready) {
        if (!ready || !motion) return@LaunchedEffect
        delay(UnwrapDelayMillis)
        unwrapping.animateTo(1f, tween(UnwrapMillis, easing = FastOutSlowInEasing))
    }
    return unwrapping
}

/** A beat to see the bundle before it starts to come apart. */
private const val UnwrapDelayMillis = 600L
private const val UnwrapMillis = 3200

/**
 * Applies the artwork's true aspect ratio, guarding against a zero or
 * non-finite value reaching the layout system.
 */
private fun Modifier.aspectRatioSafe(ratio: Float): Modifier =
    if (ratio.isFinite() && ratio > 0f) this.aspectRatio(ratio) else this
