package com.clevercorner.relic.ui.daily

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.ui.common.drawInfoGlyph
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.puzzle.LivesRow
import com.clevercorner.relic.ui.puzzle.toolbarSurface
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.delay

/** The shared card material: the toolbar's hero surface and gold rule, rounded for content. */
@Composable
internal fun Modifier.dailyCard(): Modifier = toolbarSurface(RoundedCornerShape(CardCorner))

/**
 * The day, at a glance: what kind of dig it is, how many hearts are left,
 * its name, its story, the painting being uncovered and how much of the
 * clue total is down.
 *
 * Story first (section 18): the mechanic is a chip, not a headline -- and
 * that chip is also the way to the field guide ([onHelp]).
 */
@Composable
internal fun DailyHeroCard(
    state: DailyDigUiState,
    challenge: DailyChallenge,
    session: DailySession,
    artwork: ArtImageCache,
    onHelp: () -> Unit,
) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().dailyCard().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KindChip(challenge.kind, onClick = onHelp)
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

/**
 * A pill naming the day's kind, with a tiny emblem of its twist.
 *
 * Given an [onClick] it becomes the Daily Dig's "i" button: the chip that
 * already says what today's twist is is the natural thing to tap to learn
 * how it works. It then wears an [InfoBadge] so it reads as tappable; with
 * no [onClick] (inside the help card itself) it is a plain label.
 */
@Composable
internal fun KindChip(kind: ChallengeKind, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colors = RelicTheme.colors
    val helpLabel = stringResource(R.string.daily_help)
    Row(
        modifier = modifier
            .clip(CircleShape)
            .then(
                if (onClick != null) Modifier.clickable(onClickLabel = helpLabel, role = Role.Button, onClick = onClick)
                else Modifier,
            )
            .background(colors.gold.copy(alpha = 0.16f))
            .border(1.dp, colors.gold.copy(alpha = 0.6f), CircleShape)
            .padding(start = 10.dp, end = if (onClick != null) 8.dp else 10.dp, top = 5.dp, bottom = 5.dp),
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
        if (onClick != null) InfoBadge()
    }
}

/**
 * The "i" on the chip, with a soft gold halo that breathes out twice when
 * the screen opens and then rests: enough to say "tap me" the first time
 * you look, not a beacon nagging for the whole dig. Skipped entirely under
 * reduced motion. The halo stays inside the chip's own bounds, which clip it.
 */
@Composable
private fun InfoBadge() {
    val gold = RelicTheme.colors.gold
    val motion = rememberMotionEnabled()
    // 1f is "finished": the halo is invisible at rest.
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(motion) {
        if (!motion) return@LaunchedEffect
        delay(HaloDelayMs)
        repeat(HaloPulses) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(HaloMs, easing = FastOutSlowInEasing))
        }
    }
    Canvas(Modifier.size(BadgeSize)) {
        val centre = center
        val base = size.minDimension / 2f
        drawCircle(
            color = gold.copy(alpha = HaloAlpha * (1f - pulse.value)),
            radius = base * (1f + HaloGrowth * pulse.value),
            center = centre,
            style = Stroke(1.5.dp.toPx()),
        )
        drawInfoGlyph(centre, base, gold)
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

/**
 * **Debug builds only.** The developer's strip above the hero card: replay
 * this dig from a clean board, step to the next challenge, and -- while
 * previewing -- the way back to the real dig.
 *
 * Lives here rather than in the header on purpose: three extra buttons beside
 * a centred title leave it too little width and it wraps onto two lines.
 * Every action is a preview, so none of them touch the saved records, the
 * calendar or the streak. Once a dig is finished the celebration covers the
 * screen, so the screen draws this strip a second time *over* it
 * (see `DailyDigScreen`) -- otherwise Replay would be unreachable in exactly
 * the state it exists for.
 */
@Composable
internal fun DevStrip(
    preview: DevPreview?,
    challengeId: String,
    onReset: () -> Unit,
    onShuffle: () -> Unit,
    onBackToToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.DEBUG) return
    val tone = RelicTheme.colors.mistake
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(tone.copy(alpha = 0.14f))
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (preview != null) {
                stringResource(R.string.daily_dev_banner, preview.position, preview.total, challengeId)
            } else {
                stringResource(R.string.daily_dev_idle, challengeId)
            },
            style = MaterialTheme.typography.labelSmall,
            color = tone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onReset) { Text(stringResource(R.string.daily_dev_reset)) }
        TextButton(onClick = onShuffle) { Text(stringResource(R.string.daily_dev_shuffle)) }
        if (preview != null) {
            TextButton(onClick = onBackToToday) { Text(stringResource(R.string.daily_dev_back_to_today)) }
        }
    }
}

private val CardCorner = 16.dp
private val ThumbnailSize = 68.dp
private val EmblemSize = 14.dp
private val BadgeSize = 16.dp
private const val ProgressMs = 350
private const val HaloPulses = 2
private const val HaloMs = 1100
private const val HaloDelayMs = 600L
private const val HaloAlpha = 0.7f
private const val HaloGrowth = 0.45f
