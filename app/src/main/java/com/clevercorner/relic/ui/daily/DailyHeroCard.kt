package com.clevercorner.relic.ui.daily

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.puzzle.LivesRow
import com.clevercorner.relic.ui.puzzle.toolbarSurface
import com.clevercorner.relic.ui.theme.RelicTheme

/** The shared card material: the toolbar's hero surface and gold rule, rounded for content. */
@Composable
internal fun Modifier.dailyCard(): Modifier = toolbarSurface(RoundedCornerShape(CardCorner))

/**
 * The day, at a glance: what kind of dig it is, how many hearts are left,
 * its name, its story, the painting being uncovered and how much of the
 * clue total is down.
 *
 * Story first (section 18): the mechanic is a chip, not a headline.
 */
@Composable
internal fun DailyHeroCard(
    state: DailyDigUiState,
    challenge: DailyChallenge,
    session: DailySession,
    artwork: ArtImageCache,
) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().dailyCard().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KindChip(challenge.kind)
            Spacer(Modifier.weight(1f))
            LivesRow(state.livesRemaining)
        }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = challenge.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = challenge.narrative,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.heroOnSurfaceMuted,
                )
            }
            CompositionThumbnail(
                cache = artwork,
                art = challenge.composition.art,
                crop = challenge.composition.crop,
                subject = stringResource(R.string.daily_composition, challenge.composition.subject),
                size = ThumbnailSize,
            )
        }
        FillProgress(session)
    }
}

/** A pill naming the day's kind, with a tiny emblem of its twist. */
@Composable
internal fun KindChip(kind: ChallengeKind, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.gold.copy(alpha = 0.16f))
            .border(1.dp, colors.gold.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        KindEmblem(kind)
        Text(
            text = kind.label(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.gold,
        )
    }
}

/** The twist in miniature, drawn with the board's own pencil and sediment. */
@Composable
private fun KindEmblem(kind: ChallengeKind) {
    val colors = RelicTheme.colors
    val materials = DailyMaterials(colors.digSoil, colors.digStone, colors.gold)
    Canvas(Modifier.size(EmblemSize)) {
        val rect = Rect(0f, 0f, size.width, size.height)
        when (kind) {
            ChallengeKind.RESTORATION -> drawPencil(rect, colors.gold)
            ChallengeKind.SEALED_DISCOVERY -> drawSediment(rect, materials, 1f)
            ChallengeKind.LOST_RECORDS -> drawLostMark(rect, colors.gold)
        }
        // A gold keyline so the dark sediment emblem still reads on the chip.
        if (kind != ChallengeKind.LOST_RECORDS) {
            drawRect(colors.gold.copy(alpha = 0.7f), rect.topLeft, rect.size, style = Stroke(1.dp.toPx()))
        }
    }
}

/**
 * How much is down against the visible clue total: a bar, not a number,
 * because a count of squares is detail the player does not need while
 * solving. Counts marks, never correctness.
 */
@Composable
private fun FillProgress(session: DailySession) {
    val colors = RelicTheme.colors
    val motion = rememberMotionEnabled()
    val progress by animateFloatAsState(
        targetValue = session.fillProgress,
        animationSpec = tween(if (motion) ProgressMs else 0),
        label = "fillProgress",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(colors.heroOnSurfaceMuted.copy(alpha = 0.25f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(colors.goldSoft, colors.gold))),
        )
    }
}

/** Developer preview banner plus the way back to the real dig. */
@Composable
internal fun DevPreviewBanner(preview: DevPreview, challengeId: String, onBackToToday: () -> Unit) {
    if (!BuildConfig.DEBUG) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RelicTheme.colors.mistake.copy(alpha = 0.14f))
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.daily_dev_banner, preview.position, preview.total, challengeId),
            style = MaterialTheme.typography.labelSmall,
            color = RelicTheme.colors.mistake,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onBackToToday) { Text(stringResource(R.string.daily_dev_back_to_today)) }
    }
}

private val CardCorner = 16.dp
private val ThumbnailSize = 68.dp
private val EmblemSize = 14.dp
private const val ProgressMs = 350
