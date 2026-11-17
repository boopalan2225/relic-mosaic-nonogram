package com.clevercorner.relic.domain.puzzle

import com.clevercorner.relic.domain.art.CellCoord

/**
 * One puzzle in progress: the answer, the clues, the player's marks and enough
 * history to undo.
 *
 * Immutable. Every action returns a new session, which is what makes "save the
 * result, *then* play the reveal animation" (section 5) straightforward — the
 * saved value cannot be mutated out from under the animation by a stray touch.
 */
data class PuzzleSession(
    val puzzleId: String,
    val solution: PuzzleSolution,
    val clues: PuzzleClues,
    val marks: PuzzleMarks,
    val hintsUsed: Int = 0,
    private val undoStack: List<List<MarkChange>> = emptyList(),
) {
    val size: Int get() = solution.size

    val canUndo: Boolean get() = undoStack.isNotEmpty()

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
     * A filled mark where the answer is empty.
     *
     * With mistake assistance on (the recommended default in section 4) these
     * are shown as mistakes and, crucially, reveal no artwork — so the picture
     * can never be used to brute-force the logic.
     */
    fun isMistake(cell: CellCoord): Boolean =
        marks[cell] == CellMark.FILLED && !solution.isFilled(cell)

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
     * Filtering no-ops here keeps the undo stack honest: dragging back over
     * cells you already painted should not cost extra undo presses.
     */
    fun changeFor(cell: CellCoord, to: CellMark): MarkChange? {
        require(marks.contains(cell)) { "$cell is outside a ${size}x$size board" }
        val from = marks[cell]
        return if (from == to) null else MarkChange(cell, from, to)
    }

    /**
     * Commits a batch of changes as a single undo step.
     *
     * A drag stroke is one gesture, so it is one undo — anything else is
     * infuriating to use.
     */
    fun applying(changes: List<MarkChange>): PuzzleSession {
        if (changes.isEmpty()) return this
        return copy(marks = marks.with(changes), undoStack = undoStack + listOf(changes))
    }

    fun applying(cell: CellCoord, to: CellMark): PuzzleSession =
        applying(listOfNotNull(changeFor(cell, to)))

    fun undone(): PuzzleSession {
        val last = undoStack.lastOrNull() ?: return this
        return copy(
            marks = marks.with(last.map(MarkChange::reversed)),
            undoStack = undoStack.dropLast(1),
        )
    }

    /**
     * Applies a hint: marks the cells of one deduction, as a single undo step.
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
            undoStack = undoStack + listOf(changes),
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
