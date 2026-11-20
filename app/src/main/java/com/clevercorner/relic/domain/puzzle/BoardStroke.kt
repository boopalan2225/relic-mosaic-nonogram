package com.clevercorner.relic.domain.puzzle

import com.clevercorner.relic.domain.art.CellCoord
import kotlin.math.abs

/** Which way a stroke is locked once the finger has committed to a direction. */
enum class StrokeAxis { ROW, COLUMN }

/**
 * One drag across the board, accumulating marks.
 *
 * Pure domain logic with no Compose, no coroutines and no ViewModel: a
 * stroke is a *rule about what a finger means*, and that rule is identical
 * on an expedition plot and in the Daily Dig. It used to live inline in
 * `PuzzleViewModel` as six mutable fields; the second board would have had
 * to either duplicate ninety lines of it or inherit a ViewModel it has no
 * other use for, and both of those are worse than a value type.
 *
 * Immutable. Each extension returns a new stroke, which is what lets the
 * caller keep the committed session and the in-progress one apart without
 * defensive copying -- see [PuzzleSession], which is immutable for the same
 * reason.
 *
 * ### The three rules a stroke obeys
 *
 * **1. It locks to one axis.** A board is drawn at a size where a finger
 * covers several cells, so a swipe meant for one row drifts into the next.
 * The first cell the drag leaves its origin for picks the axis, by whichever
 * delta is larger, and every later cell is *projected* onto that line rather
 * than dropped. Projecting, not ignoring: a swipe that sags a row downward
 * still paints the row it started on, with no gaps where the finger wandered.
 *
 * **2. It continues what the first touch started.** Past the origin, a
 * stroke only writes over cells that look like the one the finger went down
 * on. The origin itself may overwrite anything -- it was aimed at -- but the
 * cells swept up afterwards were not, and crossing off the empty remainder
 * of a row by feel is the single most common gesture in the game. Without
 * this guard that sweep converts any correct fill it clips into a cross,
 * deleting work the player had already earned.
 *
 * It leaks nothing: the test is against the player's own marks, never
 * against the answer. And it leaves erasing intact -- an erase stroke starts
 * on a marked cell, so "cells like the origin" is exactly the run it is
 * there to rub out.
 *
 * **3. It stops at the first wrong mark.** See [halted].
 */
data class BoardStroke(
    /** Where the finger went down. */
    val origin: CellCoord,
    /** What [origin] held before the stroke. Rule 2 compares against this. */
    val originMark: CellMark,
    /** What this stroke writes. */
    val target: CellMark,
    val axis: StrokeAxis? = null,
    val changes: List<MarkChange> = emptyList(),
    /**
     * Whether a mark the answer disagreed with has ended this gesture.
     *
     * A drag is one misread of one clue, so it costs one correction -- but
     * only if it *stops*. Letting it run means a single sweep across a row
     * the player guessed wrong gets every cell corrected for them, which
     * turns a mistake into a reveal. Once halted, the rest of the drag is
     * ignored until the finger lifts.
     */
    val halted: Boolean = false,
    /**
     * The last cell the finger addressed, projected onto [axis].
     *
     * "Where you are", not "what you painted": it keeps moving across cells
     * the stroke leaves unchanged, which is what the board's cursor ring
     * follows.
     */
    val lastPainted: CellCoord = origin,
) {

    /**
     * This stroke continued to [cell], against the board it started from.
     *
     * [base] must be the *committed* session -- the one without this
     * stroke's changes applied -- because rule 2 and the halt test both
     * ask about the board as it was before the finger landed.
     */
    fun extendedTo(base: PuzzleSession, cell: CellCoord): BoardStroke {
        if (halted) return this

        val lockedAxis = axis ?: strokeAxisBetween(origin, cell)
        val painted = cell.projectedOnto(origin, lockedAxis)

        // Before the no-op guards below, deliberately: dragging across a
        // cell that already holds the target mark still moves the cursor.
        val moved = copy(axis = lockedAxis, lastPainted = painted)

        if (changes.any { it.cell == painted }) return moved

        val from = base.marks.with(changes)[painted]
        if (from == target) return moved
        if (painted != origin && from != originMark) return moved

        return moved.copy(
            changes = changes + MarkChange(painted, from, target),
            halted = base.disagrees(painted, target),
        )
    }

    /** The cells this stroke got wrong, for the board's blunder flash. */
    fun blundersAgainst(base: PuzzleSession): Set<CellCoord> =
        changes.filterTo(mutableSetOf()) { base.disagrees(it.cell, it.to) }
            .mapTo(mutableSetOf()) { it.cell }

    companion object {
        /**
         * Starts a stroke at [cell], writing [target].
         *
         * Returns `null` when the cell is off the board, so a caller that
         * fumbles a coordinate gets nothing rather than an exception --
         * a stray touch at the edge of a frame is not a programming error.
         */
        fun begin(session: PuzzleSession, cell: CellCoord, target: CellMark): BoardStroke? {
            if (!session.marks.contains(cell)) return null
            return BoardStroke(
                origin = cell,
                originMark = session.marks[cell],
                target = target,
            )
        }
    }
}

/**
 * Which axis a drag from [origin] has committed to once it reaches [cell]:
 * the larger delta wins, horizontal on a tie, `null` while it has not left
 * the origin. Shared by every board's stroke so they cannot disagree about
 * what a finger means.
 */
internal fun strokeAxisBetween(origin: CellCoord, cell: CellCoord): StrokeAxis? {
    if (cell == origin) return null
    val dx = abs(cell.x - origin.x)
    val dy = abs(cell.y - origin.y)
    return if (dx >= dy) StrokeAxis.ROW else StrokeAxis.COLUMN
}

/** This cell projected onto [origin]'s line along [axis]; unchanged before a lock. */
internal fun CellCoord.projectedOnto(origin: CellCoord, axis: StrokeAxis?): CellCoord =
    when (axis) {
        StrokeAxis.ROW -> CellCoord(x, origin.y)
        StrokeAxis.COLUMN -> CellCoord(origin.x, y)
        null -> this
    }
