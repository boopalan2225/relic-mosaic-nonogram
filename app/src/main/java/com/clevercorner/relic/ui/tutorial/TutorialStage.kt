package com.clevercorner.relic.ui.tutorial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CrossGlyph
import com.clevercorner.relic.ui.common.HeartGlyph
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.puzzle.LIFE_BUDGET
import com.clevercorner.relic.ui.puzzle.rememberBoardPalette
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * One lesson's animation: a toolbar showing what the player would be
 * pressing, the board doing it, and a caption saying what just happened.
 *
 * Only the page on screen plays. The others wait at beat zero, so swiping
 * in always starts a lesson from its beginning and nothing off-screen burns
 * a frame.
 */
@Composable
internal fun LessonStage(lesson: Lesson, playing: Boolean, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val scene = lesson.scene
    val clock = rememberSceneClock(scene, playing)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(1.dp, colors.gold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StageControls(scene, clock)
        TutorialBoard(scene, clock, description = stringResource(lesson.description))
        StageCaption(scene, clock)
    }
}

/**
 * The beat the lesson is on, looping with a pause at the end to read the result.
 *
 * "Remove animations" gets a still frame of the finished board instead --
 * the caption and the page's own words carry the lesson. Decoration is
 * what stops; the information stays (see [rememberMotionEnabled]).
 */
@Composable
private fun rememberSceneClock(scene: TutorialScene, playing: Boolean): State<Float> {
    val motion = rememberMotionEnabled()
    val clock = remember(scene) { Animatable(0f) }
    LaunchedEffect(scene, playing, motion) {
        when {
            !motion -> clock.snapTo(scene.marksEnd)
            !playing -> clock.snapTo(0f)
            else -> while (true) {
                clock.snapTo(0f)
                clock.animateTo(
                    targetValue = scene.totalBeats,
                    animationSpec = tween((scene.totalBeats * BeatMillis).toInt(), easing = LinearEasing),
                )
            }
        }
    }
    return clock.asState()
}

/**
 * The control the lesson is about, reacting as the finger works.
 *
 * Always reserves its height, even when empty, so lessons with and without
 * a toolbar put their board in the same place and the page does not jump
 * when swiping between them.
 */
@Composable
private fun StageControls(scene: TutorialScene, clock: State<Float>) {
    val colors = RelicTheme.colors
    Box(Modifier.fillMaxWidth().heightIn(min = ControlsHeight), contentAlignment = Alignment.Center) {
        when (scene.chrome) {
            StageChrome.NONE -> Unit

            StageChrome.TOOLS -> {
                val tool by remember(scene, clock) { derivedStateOf { scene.toolAt(clock.value) } }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StageChip(stringResource(R.string.puzzle_fill), active = tool == Tool.FILL) {
                        Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(rememberBoardPalette().solidFill))
                    }
                    StageChip(stringResource(R.string.puzzle_cross), active = tool == Tool.CROSS) {
                        CrossGlyph(colors.textPrimary, size = 16.dp)
                    }
                }
            }

            StageChrome.HEARTS -> {
                val lit by remember(scene, clock) { derivedStateOf { scene.heartsLit(clock.value) } }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(LIFE_BUDGET) { HeartGlyph(colors.mistake, lit = it < lit, size = 30.dp) }
                }
            }

            StageChrome.HINT -> {
                val pulsing by remember(scene, clock) { derivedStateOf { scene.hintPulsing(clock.value) } }
                StageChip(stringResource(R.string.puzzle_hint), active = pulsing) {
                    LampGlyph(colors.gold, size = 18.dp)
                }
            }
        }
    }
}

/** A pill that lights in gold while it is the thing being used. */
@Composable
private fun StageChip(label: String, active: Boolean, icon: @Composable () -> Unit) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val rim = if (active) colors.gold else colors.textSecondary.copy(alpha = 0.35f)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (active) colors.gold.copy(alpha = 0.22f) else colors.surfaceVariant)
            .border(if (active) 2.dp else 1.dp, rim, shape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
    }
}

/**
 * What just happened, in a breath. Two lines tall so the board never shifts.
 *
 * Fades *through* rather than cross-fading: the old line is gone before the
 * new one appears. Two different sentences half-visible on top of each other
 * are unreadable for the third of a second a crossfade takes.
 */
@Composable
private fun StageCaption(scene: TutorialScene, clock: State<Float>) {
    val index by remember(scene, clock) { derivedStateOf { scene.captionAt(clock.value) } }
    Box(Modifier.fillMaxWidth().heightIn(min = CaptionHeight), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                fadeIn(tween(CaptionFadeInMillis, delayMillis = CaptionFadeOutMillis)) togetherWith
                    fadeOut(tween(CaptionFadeOutMillis))
            },
            contentAlignment = Alignment.Center,
            label = "caption",
        ) { shown ->
            Text(
                text = stringResource(scene.captions[shown].text),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = RelicTheme.colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
        }
    }
}

private val ControlsHeight = 36.dp
private val CaptionHeight = 48.dp
private const val CaptionFadeOutMillis = 90
private const val CaptionFadeInMillis = 180
