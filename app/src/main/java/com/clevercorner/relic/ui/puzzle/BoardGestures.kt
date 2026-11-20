package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope

/**
 * One gesture detector for a board that must both paint and zoom.
 *
 * The two needs genuinely conflict: painting wants a single finger to drag,
 * and panning a zoomed board wants exactly the same thing. Compose's stock
 * `detectDragGestures` and `detectTransformGestures` cannot be stacked
 * without one eating the other's events, so the arbitration happens here, in
 * one place, by pointer count:
 *
 * - one finger, moved      -> paint a stroke
 * - one finger, tapped     -> paint a single cell
 * - two fingers            -> pinch to zoom, drag to pan
 *
 * The single tap paints on *up* rather than on *down*. That is the deliberate
 * cost of pinch support: committing a mark the instant a finger lands would
 * leave a stray cell painted every time a second finger arrives a few
 * milliseconds later.
 *
 * [onPaintCancel] is what a second finger does to a stroke in progress. It
 * defaults to [onPaintFinish] -- the expedition's long-standing behaviour --
 * while the Daily Dig passes a real cancel, because a stroke its player was
 * abandoning for a pinch must not be committed (section 19).
 */
suspend fun PointerInputScope.detectBoardGestures(
    onPaintStart: (Offset) -> Unit,
    onPaintContinue: (Offset) -> Unit,
    onPaintFinish: () -> Unit,
    onTap: (Offset) -> Unit,
    onTransform: (pan: Offset, zoom: Float) -> Unit,
    onPaintCancel: () -> Unit = onPaintFinish,
) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false)
        var painting = false
        var transforming = false
        var travelled = 0f

        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) break

            if (pressed.size > 1) {
                // A second finger arrived. Abandon any stroke in progress --
                // the player is reaching for zoom, not drawing.
                if (painting) {
                    onPaintCancel()
                    painting = false
                }
                transforming = true

                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                if (zoom != 1f || pan != Offset.Zero) {
                    onTransform(pan, zoom)
                    event.changes.forEach { it.consume() }
                }
                continue
            }

            if (transforming) continue

            val change = pressed.first()
            travelled += (change.position - change.previousPosition).getDistance()

            when {
                painting -> {
                    onPaintContinue(change.position)
                    change.consume()
                }

                travelled > viewConfiguration.touchSlop -> {
                    painting = true
                    // The stroke begins where the finger **landed**, not where
                    // it happened to cross the slop threshold. Starting at the
                    // current position skipped the first cell on quick swipes
                    // and, worse, let the stroke's locked axis be decided by a
                    // cell the player never pressed.
                    onPaintStart(first.position)
                    onPaintContinue(change.position)
                    change.consume()
                }
            }
        }

        when {
            painting -> onPaintFinish()
            // Never moved far and never pinched: it was a tap on one cell.
            !transforming && travelled <= viewConfiguration.touchSlop -> onTap(first.position)
        }
    }
}
