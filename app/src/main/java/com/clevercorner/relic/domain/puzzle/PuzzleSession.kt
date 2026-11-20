package com.clevercorner.relic.domain.puzzle

import androidx.compose.runtime.Immutable
import com.clevercorner.relic.domain.art.CellCoord

/**
 * One puzzle in progress: the answer, the clues and the player's marks.
 *
 * Immutable. Every action returns a new session, which is what makes "save the
 * result, *then* play the reveal animation" (section 5) straightforward — the
 * saved value cannot be mutated out from under the animation by a stray touch.
 */
@Immutable
data class PuzzleSession(
    val puzzleId: String,
    val solution: PuzzleSolution,
    val clues: PuzzleClues,
    val marks: PuzzleMarks,
    val hintsUsed: Int = 0,
) {
    val size: Int get() = solution.size

    /**
     * Solved when the filled marks are exactly the filled cells of the answer.
     *
     * Crosses and blanks are interchangeable here: a player who deduces a cell
     * is empty need not prove it by marking it. Nobody is forced to tidy up.
     */
    val isSolved: Boolean
        get() {
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val isFilledMark = marks[x, y] == CellMark.FILLED
                    if (isFilledMark != solution.isFilled(x, y)) return false
                }
            }
            return true
        }

    /**
     * Whether [mark] on [cell] contradicts the answer.
     *
     * **Both directions count.** A fill where the answer is empty is
     * wrong, and so is a cross where the answer is filled: the player has
     * asserted "nothing here" about a tile of the mosaic. Only the first
     * half used to be enforced, which made Cross mode a free action --
     * you could cross the whole board, lose nothing, and end up in a
     * position the plot could never be solved from while the hint engine
     * refused to speak, because it has always counted both (see
     * [nextHint]). A rule the hints obey and the hearts ignore is not a
     * rule, it is a bug with two opinions.
     *
     * [CellMark.UNKNOWN] is never wrong: clearing a cell withdraws a
     * claim, and withdrawing a claim cannot be a mistake.
     */
    fun disagrees(cell: CellCoord, mark: CellMark): Boolean = solution.disagrees(cell, mark)

    /**
     * A mark the answer disagrees with.
     *
     * Transient by design. A wrong mark is *corrected* the moment the
     * stroke carrying it is committed -- see [withMistakesCorrected] -- so
     * this predicate describes a board mid-stroke, not a board at rest.
     * It used to describe a board at rest, which is how a plot could end
     * up wearing twenty red scars while all three hearts were still lit:
     * the marks were permanent and the hearts were not.
     */
    fun isMistake(cell: CellCoord): Boolean = disagrees(cell, marks[cell])

    /**
     * Every cell currently holding a mark the answer disagrees with, in
     * reading order -- which is what lets the hint engine take the first
     * one and point at it without sorting anything.
     *
     * Deliberately *not* written as `buildList { for (y in 0 until size) ... }`:
     * inside that builder, `size` is the list's own size -- zero, on the
     * first pass -- so the loop never runs and the board reports itself
     * spotless while twenty wrong marks sit on it. Comprehensions over
     * the board's own range cannot be captured by a receiver that way.
     */
    val mistakes: List<CellCoord>
        get() = (0 until size)
            .flatMap { y -> (0 until size).map { x -> CellCoord(x, y) } }
            .filter(::isMistake)

    /**
     * The same board with every wrong mark withdrawn.
     *
     * A wrong fill proves the cell is empty, and a cross is how this board
     * writes "empty" -- so correcting is not the game being lenient, it is
     * the game writing down what the player just learned. The cost is
     * charged in hearts by the caller, once per stroke, which is the only
     * place failure is allowed to mean anything.
     *
     * A wrong **cross** is cleared rather than turned into a fill, and the
     * asymmetry is deliberate: filling it would *pay* the player for being
     * wrong. The corrected cell would reveal its tile and advance the
     * progress bar, so three sloppy strokes in Cross mode would uncover
     * three rows of the picture -- a cheat code with a heart-shaped price
     * tag. Clearing says "not that" and leaves the work where it belongs.
     *
     * **No separate record.** The marks are all there is -- the board has no
     * history -- so the correction simply lands on them, and the stroke that
     * caused it stays visible to the caller as the mistake it was.
     */
    fun withMistakesCorrected(): PuzzleSession {
        val corrections = mistakes.map { cell ->
            val from = marks[cell]
            MarkChange(cell, from, from.withdrawn())
        }
        if (corrections.isEmpty()) return this
        return copy(marks = marks.with(corrections))
    }

    /**
     * The same board with the blanks of every finished line crossed.
     *
     * Fill a row or column correctly and its leftover squares are known to be
     * empty, so the board writes the crosses itself -- see
     * [crossesForCompletedLines]. Called after the player's own marks land
     * (a stroke or a hint), and after [withMistakesCorrected] so a line is
     * judged on the board as it stands once the wrong marks are gone. Never
     * called while a drag is in flight: the crosses belong to the stroke's
     * result, not to the finger's path.
     */
    fun withCompletedLinesCrossed(): PuzzleSession {
        val crosses = solution.crossesForCompletedLines(marks, satisfiedRows, satisfiedColumns)
        if (crosses.isEmpty()) return this
        return copy(marks = marks.with(crosses))
    }

    /**
     * Whether this cell's image window is currently uncovered.
     *
     * Section 5 state 2: correct fills expose their exact window, crosses stay
     * covered. On completion the caller switches to the whole patch instead —
     * finished artwork has no holes in it.
     */
    fun isRevealed(cell: CellCoord): Boolean =
        marks[cell] == CellMark.FILLED && solution.isFilled(cell)

    /**
     * How much of the answer is found, for progress display. `0f..1f`.
     */
    val progress: Float
        get() {
            val target = solution.filledCount
            if (target == 0) return 1f
            return foundCount.toFloat() / target
        }

    /** Filled cells correctly found, and how many there are to find. */
    val foundCount: Int
        get() {
            var found = 0
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (marks[x, y] == CellMark.FILLED && solution.isFilled(x, y)) found++
                }
            }
            return found
        }

    val targetCount: Int get() = solution.filledCount

    /**
     * Lines whose filled marks already satisfy their clue.
     *
     * The player earns a line long before they finish the board, and a
     * nonogram that does not say so makes them re-count a row they already
     * solved every time their eye passes over it. Compared against the clue
     * rather than against the answer on purpose: a line can be *right* for
     * its clue, so it is marked done, and the board as a whole still says
     * nothing about whether the rest is going well.
     */
    val satisfiedRows: Set<Int>
        get() = (0 until size).filterTo(mutableSetOf()) { y -> marks.rowRuns(y) == clues.rows[y] }

    val satisfiedColumns: Set<Int>
        get() = (0 until size).filterTo(mutableSetOf()) { x ->
            marks.columnRuns(x) == clues.columns[x]
        }

    /**
     * Builds the change for setting one cell, or `null` if it would do nothing.
     *
     * Filtering no-ops here keeps a drag honest: dragging back over cells
     * you already painted is not a change and is not reported as one.
     */
    fun changeFor(cell: CellCoord, to: CellMark): MarkChange? {
        require(marks.contains(cell)) { "$cell is outside a ${size}x$size board" }
        val from = marks[cell]
        return if (from == to) null else MarkChange(cell, from, to)
    }

    /**
     * Commits a batch of changes at once.
     *
     * A drag stroke is one gesture, so it lands as one update.
     */
    fun applying(changes: List<MarkChange>): PuzzleSession {
        if (changes.isEmpty()) return this
        return copy(marks = marks.with(changes))
    }

    fun applying(cell: CellCoord, to: CellMark): PuzzleSession =
        applying(listOfNotNull(changeFor(cell, to)))

    /**
     * Applies a hint: marks the cells of one deduction at once.
     *
     * Takes a list and a mark rather than one cell, because a real deduction
     * is often "these three cells are all empty" -- splitting that into three
     * hints would charge the player three times for one idea. Returns the
     * session unchanged when the cells are already marked that way.
     */
    fun hinted(cells: List<CellCoord>, mark: CellMark): PuzzleSession {
        val changes = cells.mapNotNull { changeFor(it, mark) }
        if (changes.isEmpty()) return this
        return copy(
            marks = marks.with(changes),
            hintsUsed = hintsUsed + 1,
        )
    }

    companion object {
        fun start(
            puzzleId: String,
            solution: PuzzleSolution,
            marks: PuzzleMarks = PuzzleMarks.empty(solution.size),
            hintsUsed: Int = 0,
        ): PuzzleSession = PuzzleSession(
            puzzleId = puzzleId,
            solution = solution,
            clues = solution.deriveClues(),
            marks = marks,
            hintsUsed = hintsUsed,
        )
    }
}
