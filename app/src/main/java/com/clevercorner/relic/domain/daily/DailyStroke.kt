package com.clevercorner.relic.domain.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.StrokeAxis
import com.clevercorner.relic.domain.puzzle.projectedOnto
import com.clevercorner.relic.domain.puzzle.strokeAxisBetween

/**
 * One drag across a Daily Dig board.
 *
 * Shares the expedition stroke's axis lock and projection (the same helpers,
 * not a copy) and its "continue what the first touch started" rule, and it
 * halts at the first mark the answer disagrees with, exactly like
 * `BoardStroke`. It also:
 *
 * - **Interpolates.** Every cell between two pointer samples is visited in
 *   order, so a fast swipe leaves no gaps.
 * - **Respects covers.** Reaching an inaccessible cell ends the paintable
 *   segment for the rest of the gesture; a stroke never jumps a seal.
 *
 * A cell changes at most once per stroke, so dragging back does not toggle.
 */
data class DailyStroke(
    val origin: CellCoord,
    val originMark: CellMark,
    val target: CellMark,
    val axis: StrokeAxis? = null,
    val changes: List<MarkChange> = emptyList(),
    val lastPainted: CellCoord = origin,
    val blocked: Boolean = false,
) {
    /** [base] is the committed session, without this stroke applied. */
    fun extendedTo(base: DailySession, cell: CellCoord): DailyStroke {
        if (blocked) return this
        val lockedAxis = axis ?: strokeAxisBetween(origin, cell)
        val goal = cell.projectedOnto(origin, lockedAxis)
        var stroke = copy(axis = lockedAxis)
        var at = lastPainted
        while (at != goal) {
            at = at.stepTowards(goal)
            if (!base.isAccessible(at)) return stroke.copy(blocked = true)
            stroke = stroke.painting(base, at).copy(lastPainted = at)
            // A wrong mark ends the drag. One sweep across a row the player
            // guessed wrong must cost one correction, not correct the row.
            if (stroke.blocked) return stroke
        }
        return stroke
    }

    private fun painting(base: DailySession, cell: CellCoord): DailyStroke {
        if (changes.any { it.cell == cell }) return this
        val from = base.marks[cell]
        if (from == target || from != originMark) return this
        return copy(changes = changes + MarkChange(cell, from, target), blocked = base.disagrees(cell, target))
    }

    companion object {
        /** `null` for an inaccessible or off-board cell: a touch there marks nothing. */
        fun begin(base: DailySession, cell: CellCoord, target: CellMark): DailyStroke? {
            if (!base.marks.contains(cell) || !base.isAccessible(cell)) return null
            val from = base.marks[cell]
            return DailyStroke(
                origin = cell,
                originMark = from,
                target = target,
                changes = if (from == target) emptyList() else listOf(MarkChange(cell, from, target)),
                blocked = from != target && base.disagrees(cell, target),
            )
        }
    }
}

/** One cell along the shared row or column towards [goal]. */
private fun CellCoord.stepTowards(goal: CellCoord): CellCoord =
    CellCoord(x + (goal.x - x).coerceIn(-1, 1), y + (goal.y - y).coerceIn(-1, 1))
