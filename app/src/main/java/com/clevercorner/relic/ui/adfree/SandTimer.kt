package com.clevercorner.relic.ui.adfree

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.rememberAmbientPulse
import com.clevercorner.relic.ui.theme.RelicTheme

/** Seconds one full glass holds. An hourglass is an hour; beyond that it just reads full. */
private const val GlassSeconds = 3600

/** Dashes the falling thread moves through in one pour. Whole periods, so the burst ends where it began. */
private const val PourPeriods = 3

/**
 * A little gold sand clock: the sand left up top, the sand spent in a mound
 * below, and a thread of grains falling between them.
 *
 * Drawn rather than shown as a bar because the app is about digging up
 * ancient things, and sand is the one clock that belongs in a dig. Capped at
 * both ends and filled with a soft glass wash in the same gold as every other
 * frame in the app, so it sits on a card or in a header pill like part of the
 * furniture, not like an icon from somewhere else.
 *
 * The thread moves in short pours on the app's shared ambient beat (see
 * [rememberAmbientPulse]) rather than forever -- an idle screen should not
 * redraw sixty times a second for a 12dp decoration -- and holds still when
 * the system's animations are off. The level itself eases when the time
 * changes, because that carries information.
 *
 * Both animated values are handed to the draw block as [androidx.compose.runtime.State]
 * and read there, so a frame redraws this one canvas and recomposes nothing.
 *
 * Purely decorative: whatever shows it also says the time in words.
 *
 * @param secondsLeft ad-free seconds banked. A full glass is [GlassSeconds];
 *   more than that draws full.
 * @param width the glass is 1.5x as tall as it is wide.
 */
@Composable
fun SandTimer(secondsLeft: Int, modifier: Modifier = Modifier, width: Dp = 18.dp) {
    val colors = RelicTheme.colors
    val remaining = animateFloatAsState(
        targetValue = (secondsLeft.toFloat() / GlassSeconds).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "sandLeft",
    )
    val pour = rememberAmbientPulse(
        periodMillis = 1600,
        label = "sandPour",
        repeatMode = RepeatMode.Restart,
        rest = 0f,
        burstCycles = 1,
    )
    val frame = colors.gold
    val glassWash = colors.gold.copy(alpha = 0.14f)
    val sand = colors.gold.copy(alpha = 0.92f)

    Canvas(modifier = modifier.size(width = width, height = width * 1.5f)) {
        val left = size.width * 0.14f
        val right = size.width - left
        val capHeight = size.width * 0.16f
        val top = capHeight
        val bottom = size.height - capHeight
        val middle = size.height / 2
        val centre = size.width / 2
        val neck = size.width * 0.05f
        val line = maxOf(1.dp.toPx(), size.width * 0.07f)

        val upper = Path().apply {
            moveTo(left, top)
            lineTo(right, top)
            lineTo(centre + neck, middle)
            lineTo(centre - neck, middle)
            close()
        }
        val lower = Path().apply {
            moveTo(centre - neck, middle)
            lineTo(centre + neck, middle)
            lineTo(right, bottom)
            lineTo(left, bottom)
            close()
        }
        drawPath(upper, glassWash)
        drawPath(lower, glassWash)

        val level = remaining.value
        val bulb = middle - top
        val surface = top + bulb * (1f - level)
        clipPath(upper) {
            drawRect(sand, topLeft = Offset(0f, surface), size = Size(size.width, middle - surface))
        }

        // A mound, not a flat level: the bulb narrows towards its top, and a
        // cone with its apex at the pile's height meets the glass exactly when
        // the pile is full.
        val pile = (bottom - middle) * (1f - level)
        val apex = bottom - pile
        if (pile > 0f) {
            clipPath(lower) {
                drawPath(
                    Path().apply {
                        moveTo(left, bottom)
                        lineTo(centre, apex)
                        lineTo(right, bottom)
                        close()
                    },
                    sand,
                )
            }
        }

        // The thread, only while there is sand above and room below. Its dashes
        // slide down during a pour; they stay put between pours.
        if (level > 0.02f && level < 0.999f) {
            val dash = size.width * 0.07f
            val gap = size.width * 0.09f
            drawLine(
                color = sand,
                start = Offset(centre, middle),
                end = Offset(centre, apex),
                strokeWidth = line * 0.9f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(
                    intervals = floatArrayOf(dash, gap),
                    phase = -pour.value * PourPeriods * (dash + gap),
                ),
            )
        }

        val outline = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(upper, frame, style = outline)
        drawPath(lower, frame, style = outline)

        val cap = CornerRadius(capHeight / 2)
        drawRoundRect(frame, Offset(0f, 0f), Size(size.width, capHeight), cap)
        drawRoundRect(frame, Offset(0f, size.height - capHeight), Size(size.width, capHeight), cap)
    }
}
