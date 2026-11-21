package com.clevercorner.relic.domain.daily

import androidx.compose.runtime.Immutable
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.columnRuns
import com.clevercorner.relic.domain.puzzle.crossesForCompletedLines
import com.clevercorner.relic.domain.puzzle.disagrees
import com.clevercorner.relic.domain.puzzle.rowRuns
import com.clevercorner.relic.domain.puzzle.withdrawn

/**
 * The outcome of the player laying marks: the board afterwards (wrong marks
 * already corrected) and the cells that were wrong, for the heart and flash.
 */
data class Placement(val session: DailySession, val mistakes: Set<CellCoord>)

/**
 * A Daily Dig in progress.
 *
 * Plays by the same rule as an expedition board: a mark the answer
 * disagrees with costs a heart (charged by the caller, once per action) and
 * is corrected on the spot -- a wrong fill becomes a cross, a wrong cross is
 * cleared. See [placing]. The answer is therefore read in three places only:
 * [isSolved], [disagrees] and the correction it drives.
 *
 * Immutable: every action returns a new session.
 */
@Immutable
data class DailySession(
    val challenge: DailyChallenge,
    val marks: PuzzleMarks,
    /** Cells still holding an authored provisional mark (Restoration only). */
    val sketch: Set<CellCoord>,
    /** Opened Sealed Discovery regions. Monotonic until an explicit restart. */
    val openRegions: Set<String>,
    /** Neutral record of assistance. Never a penalty, never a broken badge. */
    val hintsUsed: Int = 0,
    /**
     * Hints earned beyond [HintBudget] (by watching an ad). Part of the
     * session, and saved with it, so a hint a player earned is still theirs
     * after leaving the dig -- unlike hearts, which are per visit.
     */
    val hintsGranted: Int = 0,
    /** The line a Corrupted Tablet player correctly flagged: its true clue is printed from now on. */
    val flaggedLine: LineRef? = null,
    /** Whether the Corrupted Tablet's "the totals disagree" hint has been spent. */
    val totalsRevealed: Boolean = false,
) {
    val size: Int get() = challenge.size

    val hintsRemaining: Int get() = (HintBudget + hintsGranted - hintsUsed).coerceAtLeast(0)

    fun withExtraHint(): DailySession = copy(hintsGranted = hintsGranted + 1)

    private val sealed get() = challenge.rules as? ChallengeRules.SealedDiscovery
    private val mirror get() = challenge.rules as? ChallengeRules.Mirror
    private val corrupted get() = challenge.rules as? ChallengeRules.Corrupted

    /** Whether this dig has a false clue still to be found. */
    val hasCorruption: Boolean get() = corrupted != null

    /** The clue as printed *for this player right now*: the one clue read everything else goes through. */
    fun clueAt(orientation: LineOrientation, index: Int): LineClue =
        challenge.clueFor(orientation, index, corrected = flaggedLine == LineRef(orientation, index))

    /**
     * Each change plus its mirror twin, on a Mirror Relic; unchanged
     * otherwise. A cell and its twin always carry one mark, so every write
     * path (a stroke, a tap, a hint) widens here once instead of each
     * knowing about the fold.
     */
    private fun withTwins(changes: List<MarkChange>): List<MarkChange> {
        val fold = mirror ?: return changes
        // A plain member rather than an extension on the list: inside an
        // extension on List, a bare `size` is the *list's* size, not the board's.
        return changes.flatMap { change ->
            val twin = fold.twin(change.cell, size)
            listOf(change, MarkChange(twin, marks[twin], change.to))
        }
    }

    /** The board as it would look with [changes] laid, twins included. For the live stroke preview. */
    fun previewing(changes: List<MarkChange>): DailySession = copy(marks = marks.with(withTwins(changes)))

    fun isAccessible(cell: CellCoord): Boolean =
        sealed?.let { it.regionAt(cell) in openRegions } ?: true

    fun isSketch(cell: CellCoord): Boolean = cell in sketch

    /**
     * Filled squares against what the visible clues add up to, `0f..1f`.
     * Counts marks, right or wrong, so it says how much is down, never how
     * much is correct.
     */
    val fillProgress: Float
        get() {
            val total = challenge.visibleFillTotal.coerceAtLeast(1)
            return (marks.countOf(CellMark.FILLED).toFloat() / total).coerceIn(0f, 1f)
        }

    /** Whether [mark] on [cell] contradicts the answer. */
    fun disagrees(cell: CellCoord, mark: CellMark): Boolean = challenge.solution.disagrees(cell, mark)

    /** Every region open and the filled marks exactly the answer's. */
    val isSolved: Boolean
        get() {
            if (sealed?.regions?.toSet()?.let(openRegions::containsAll) == false) return false
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if ((marks[x, y] == CellMark.FILLED) != challenge.solution.isFilled(x, y)) return false
                }
            }
            return true
        }

    /**
     * Visible lines whose filled marks match their visible clue.
     *
     * A local, clue-only comparison: a satisfied line can still be wrong for
     * the board, so this says nothing about the answer. Hidden lines are
     * never reported -- their satisfaction would be a correctness oracle.
     */
    val satisfiedRows: Set<Int>
        get() = (0 until size).filterTo(mutableSetOf()) { y ->
            challenge.isClueVisible(LineOrientation.ROW, y) && marks.rowRuns(y) == clueAt(LineOrientation.ROW, y)
        }

    val satisfiedColumns: Set<Int>
        get() = (0 until size).filterTo(mutableSetOf()) { x ->
            challenge.isClueVisible(LineOrientation.COLUMN, x) &&
                marks.columnRuns(x) == clueAt(LineOrientation.COLUMN, x)
        }

    /** The next covering the player can work towards, for the status line and marker. */
    val nextRelease: Release?
        get() = sealed?.releases?.firstOrNull { release ->
            release.region !in openRegions && release.line.cells(size).all(::isAccessible)
        }

    /**
     * Writes marks the caller vouches for (a hint). Inaccessible cells and
     * no-ops are dropped; an action that changes nothing returns this
     * session untouched, so it triggers no save. Writing a sketch cell's own
     * mark is not a no-op: it adopts the claim as the player's.
     */
    fun applying(changes: List<MarkChange>, asHint: Boolean = false): DailySession {
        val written = write(withTwins(changes))
        if (written === this) return this
        return written.copy(hintsUsed = hintsUsed + if (asHint) 1 else 0).settled()
    }

    /**
     * Writes the player's own marks, then corrects the wrong ones.
     *
     * Order matters: corrections land **before** releases are checked, so a
     * wrong mark can never be what lifts a covering.
     */
    fun placing(changes: List<MarkChange>): Placement {
        val widened = withTwins(changes)
        val written = write(widened)
        val mistakes = widened
            .filter { isAccessible(it.cell) && disagrees(it.cell, it.to) }
            .mapTo(mutableSetOf()) { it.cell }
        if (written === this && mistakes.isEmpty()) return Placement(this, emptySet())
        val corrections = mistakes.map { MarkChange(it, written.marks[it], written.marks[it].withdrawn()) }
        val corrected = written.copy(marks = written.marks.with(corrections))
        return Placement(corrected.settled(), mistakes)
    }

    /**
     * Crosses the blanks of every finished line, then lifts whatever coverings
     * that unlocks, and repeats until nothing more happens.
     *
     * The crosses come first because a release needs its line *fully
     * resolved* -- every square filled or crossed -- and "cross the rest for
     * the sake of it" is exactly the chore this removes. A release can open
     * ground that completes another line, so one pass is not enough; each
     * round either crosses something new or opens a region, so it ends.
     * Called after the wrong marks are corrected, never before.
     */
    private fun settled(): DailySession {
        var current = this
        while (true) {
            val crossed = current.withCompletedLinesCrossed()
            val released = crossed.withReleases()
            if (crossed === current && released.openRegions == current.openRegions) return released
            current = released
        }
    }

    /**
     * The same board with the blanks of every finished, visible line crossed
     * -- see [crossesForCompletedLines].
     *
     * Lines holding a pencilled [sketch] square are left alone: that mark is
     * the puzzle's claim, not the player's, so "the player filled this line
     * correctly" is not yet true of it. Covered squares are skipped, and
     * hidden clues are never consulted (see [satisfiedRows]).
     */
    private fun withCompletedLinesCrossed(): DailySession {
        val rows = satisfiedRows.filterTo(mutableSetOf()) { y -> (0 until size).none { x -> CellCoord(x, y) in sketch } }
        val columns = satisfiedColumns.filterTo(mutableSetOf()) { x -> (0 until size).none { y -> CellCoord(x, y) in sketch } }
        val crosses = challenge.solution.crossesForCompletedLines(marks, rows, columns, ::isAccessible)
        if (crosses.isEmpty()) return this
        return copy(marks = marks.with(crosses))
    }

    private fun write(changes: List<MarkChange>): DailySession {
        val effective = changes
            .filter { isAccessible(it.cell) && (marks[it.cell] != it.to || isSketch(it.cell)) }
            .distinctBy { it.cell }
        if (effective.isEmpty()) return this
        return copy(
            marks = marks.with(effective.map { MarkChange(it.cell, marks[it.cell], it.to) }),
            // Any cell the player or a hint writes stops being a pencilled claim.
            sketch = sketch - effective.mapTo(mutableSetOf()) { it.cell },
        )
    }

    /** Back to the authored starting state. Assistance history is kept. */
    fun restarted(): DailySession =
        start(challenge).copy(hintsUsed = hintsUsed, hintsGranted = hintsGranted, totalsRevealed = totalsRevealed)

    /** A flag on a Corrupted Tablet: [correct] says whether it found the false clue. */
    data class Flagging(val session: DailySession, val correct: Boolean)

    /**
     * Accuses [line] of carrying the false clue. Right: its true clue is
     * printed from now on (and any line that finishes can cross itself).
     * Wrong: the board is untouched and the caller charges one heart.
     * `null` when there is nothing to flag: no corruption, or already found.
     */
    fun flagging(line: LineRef): Flagging? {
        val rules = corrupted ?: return null
        if (flaggedLine != null || line.index !in 0 until size) return null
        if (line != rules.line) return Flagging(this, correct = false)
        return Flagging(copy(flaggedLine = line).settled(), correct = true)
    }

    /** Spends one hint on the "totals disagree" tell. Written down so it is only given once. */
    fun withTotalsRevealed(): DailySession = copy(hintsUsed = hintsUsed + 1, totalsRevealed = true)

    /**
     * Opens every region whose release line is fully accessible, fully
     * resolved (each cell explicitly filled or crossed) and matches its
     * visible clue. Clue-local, never answer-based. Repeats so a chain of
     * releases resolves in one action.
     */
    private fun withReleases(): DailySession {
        val rules = sealed ?: return this
        var opened = openRegions
        var progressed = true
        while (progressed) {
            progressed = false
            for (release in rules.releases) {
                if (release.region in opened) continue
                val cells = release.line.cells(size)
                if (!cells.all { rules.regionAt(it) in opened }) continue
                if (cells.any { marks[it] == CellMark.UNKNOWN }) continue
                val line = release.line
                val runs = when (line.orientation) {
                    LineOrientation.ROW -> marks.rowRuns(line.index)
                    LineOrientation.COLUMN -> marks.columnRuns(line.index)
                }
                if (runs != clueAt(line.orientation, line.index)) continue
                opened = opened + release.region
                progressed = true
            }
        }
        return if (opened == openRegions) this else copy(openRegions = opened)
    }

    companion object {
        /** Hints every dig starts with. Two, matching the expedition board. */
        const val HintBudget = 2

        fun start(challenge: DailyChallenge): DailySession {
            val restoration = challenge.rules as? ChallengeRules.Restoration
            val marks = restoration?.sketch ?: PuzzleMarks.empty(challenge.size)
            val sketch = buildSet {
                if (restoration != null) {
                    for (y in 0 until challenge.size) for (x in 0 until challenge.size) {
                        if (marks[x, y] != CellMark.UNKNOWN) add(CellCoord(x, y))
                    }
                }
            }
            val open = (challenge.rules as? ChallengeRules.SealedDiscovery)?.initiallyOpen.orEmpty()
            return DailySession(challenge, marks, sketch, open)
        }
    }
}
