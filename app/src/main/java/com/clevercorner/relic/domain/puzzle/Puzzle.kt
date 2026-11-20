package com.clevercorner.relic.domain.puzzle

import com.clevercorner.relic.domain.art.CellCoord

/** Baseline board size from section 4. Every shipped puzzle is 10x10. */
const val DEFAULT_BOARD_SIZE = 10

/**
 * What the player has put in a cell.
 *
 * [CROSSED] means "I have decided this is empty". It is a player annotation,
 * never a hint, and it is not required to finish a puzzle.
 */
enum class CellMark { UNKNOWN, FILLED, CROSSED }

/**
 * The answer to one puzzle: a square binary grid.
 *
 * Note what this is *not*. It is not derived from the artwork, and its
 * silhouette has nothing to do with the picture behind it (section 4 — and the
 * tutorial has to say so out loud, because players will assume otherwise).
 */
class PuzzleSolution(
    val size: Int,
    private val filled: BooleanArray,
) {
    init {
        require(size > 0) { "Puzzle size must be positive, got $size" }
        require(filled.size == size * size) {
            "Expected ${size * size} cells for a ${size}x$size puzzle, got ${filled.size}"
        }
    }

    fun isFilled(x: Int, y: Int): Boolean = filled[y * size + x]

    fun isFilled(cell: CellCoord): Boolean = isFilled(cell.x, cell.y)

    val filledCount: Int get() = filled.count { it }

    /** Row-major `"0101..."` form used by the content manifest and the tooling. */
    fun toRowStrings(): List<String> = (0 until size).map { y ->
        buildString { for (x in 0 until size) append(if (isFilled(x, y)) '1' else '0') }
    }

    companion object {
        /**
         * Parses the manifest form: one string per row, `'1'` filled, `'0'` empty.
         * Strict on purpose — a malformed puzzle should fail at load, loudly,
         * not render as a subtly wrong picture.
         */
        fun fromRowStrings(rows: List<String>): PuzzleSolution {
            val size = rows.size
            require(size > 0) { "A puzzle needs at least one row" }
            val cells = BooleanArray(size * size)
            rows.forEachIndexed { y, row ->
                require(row.length == size) {
                    "Row $y has ${row.length} cells, expected $size (puzzles are square)"
                }
                row.forEachIndexed { x, char ->
                    cells[y * size + x] = when (char) {
                        '1' -> true
                        '0' -> false
                        else -> throw IllegalArgumentException(
                            "Row $y contains '$char'; only '0' and '1' are valid"
                        )
                    }
                }
            }
            return PuzzleSolution(size, cells)
        }
    }
}

/**
 * The run lengths shown beside one line.
 *
 * An all-empty line has no runs. Presentation shows that as a single "0"; the
 * model keeps it as an empty list so the solver does not have to special-case
 * a zero that does not mean a run of length zero.
 */
data class LineClue(val runs: List<Int>) {
    val isEmpty: Boolean get() = runs.isEmpty()

    /** Minimum cells this clue can occupy: the runs plus one gap between each. */
    val minimumSpan: Int get() = if (runs.isEmpty()) 0 else runs.sum() + runs.size - 1
}

/** Clues for every column and row of a puzzle, in index order. */
data class PuzzleClues(
    val columns: List<LineClue>,
    val rows: List<LineClue>,
)

/**
 * Extracts run lengths from a line of cells.
 *
 * This is the function section 4 singles out: **a blank must terminate the
 * current run.** The prototype dropped the gap and merged `[2, 3]` into `[5]`,
 * which produces clues that look plausible and are quietly unsolvable. The run
 * is closed on every non-filled cell and once more at the end of the line.
 */
private fun runsIn(length: Int, isFilled: (Int) -> Boolean): LineClue {
    val runs = mutableListOf<Int>()
    var current = 0
    for (i in 0 until length) {
        if (isFilled(i)) {
            current++
        } else if (current > 0) {
            runs += current
            current = 0
        }
    }
    if (current > 0) runs += current
    return LineClue(runs)
}

/** Derives the displayed clues from the answer. The answer is always the source. */
fun PuzzleSolution.deriveClues(): PuzzleClues = PuzzleClues(
    columns = (0 until size).map { x -> runsIn(size) { y -> isFilled(x, y) } },
    rows = (0 until size).map { y -> runsIn(size) { x -> isFilled(x, y) } },
)

/**
 * The runs the player's own [CellMark.FILLED] marks currently make in one
 * line, phrased as a clue so it can be compared with one.
 *
 * The same [runsIn] the answer's clues come from, pointed at the marks
 * instead. Re-deriving "is this line finished?" with a second, subtly
 * different scan is how a line ends up congratulating the player for a row
 * that is in fact wrong.
 */
fun PuzzleMarks.rowRuns(y: Int): LineClue = runsIn(size) { x -> this[x, y] == CellMark.FILLED }

fun PuzzleMarks.columnRuns(x: Int): LineClue = runsIn(size) { y -> this[x, y] == CellMark.FILLED }

/**
 * The player's marks on one board.
 *
 * Immutable, so a board state can be snapshotted into Compose state and
 * persisted without anyone defensively copying. A board
 * is 100 cells; copying it on each stroke costs nothing measurable.
 */
class PuzzleMarks private constructor(
    val size: Int,
    private val cells: List<CellMark>,
) {
    operator fun get(cell: CellCoord): CellMark = cells[cell.y * size + cell.x]

    operator fun get(x: Int, y: Int): CellMark = cells[y * size + x]

    fun contains(cell: CellCoord): Boolean =
        cell.x in 0 until size && cell.y in 0 until size

    /** Applies a batch of changes at once, so a drag stroke lands as one update. */
    fun with(changes: List<MarkChange>): PuzzleMarks {
        if (changes.isEmpty()) return this
        val next = cells.toMutableList()
        for (change in changes) {
            next[change.cell.y * size + change.cell.x] = change.to
        }
        return PuzzleMarks(size, next)
    }

    fun countOf(mark: CellMark): Int = cells.count { it == mark }

    /** Compact save form: one character per cell, row-major. */
    fun encode(): String = buildString {
        for (cell in cells) {
            append(
                when (cell) {
                    CellMark.UNKNOWN -> '.'
                    CellMark.FILLED -> '#'
                    CellMark.CROSSED -> 'x'
                }
            )
        }
    }

    companion object {
        fun empty(size: Int): PuzzleMarks =
            PuzzleMarks(size, List(size * size) { CellMark.UNKNOWN })

        /**
         * Restores from [encode]. Returns `null` for anything malformed rather
         * than throwing: a corrupted save should cost the player one puzzle's
         * progress, not crash the app on launch.
         */
        fun decode(size: Int, encoded: String): PuzzleMarks? {
            if (encoded.length != size * size) return null
            val cells = encoded.map { char ->
                when (char) {
                    '.' -> CellMark.UNKNOWN
                    '#' -> CellMark.FILLED
                    'x' -> CellMark.CROSSED
                    else -> return null
                }
            }
            return PuzzleMarks(size, cells)
        }
    }
}

/** One cell changing from one mark to another. */
data class MarkChange(val cell: CellCoord, val from: CellMark, val to: CellMark)

/**
 * Whether [mark] on [cell] contradicts this answer.
 *
 * Both directions count: a fill where the answer is empty is wrong, and so
 * is a cross where it is filled. [CellMark.UNKNOWN] is never wrong --
 * clearing a cell withdraws a claim, and withdrawing a claim cannot be a
 * mistake. The one definition every board shares (expedition and Daily Dig).
 */
fun PuzzleSolution.disagrees(cell: CellCoord, mark: CellMark): Boolean = when (mark) {
    CellMark.FILLED -> !isFilled(cell)
    CellMark.CROSSED -> isFilled(cell)
    CellMark.UNKNOWN -> false
}

/**
 * What a wrong mark is corrected to: a wrong fill becomes a cross (it
 * proves the cell is empty), a wrong cross is simply cleared.
 *
 * The asymmetry is deliberate. Turning a wrong cross into a fill would pay
 * the player for being wrong: the tile would be revealed and progress would
 * advance, so sloppy Cross-mode strokes would uncover the picture.
 */
fun CellMark.withdrawn(): CellMark =
    if (this == CellMark.FILLED) CellMark.CROSSED else CellMark.UNKNOWN

/**
 * The crosses a finished line is owed: every still-blank square in a row of
 * [rows] or a column of [columns], as changes ready to apply.
 *
 * A player who has filled a line correctly has said everything the line has
 * to say; the blanks left in it are empty by definition, and making them
 * tap each one to prove it is busywork. Crosses never gate completion
 * (`isSolved` ignores them), so this is purely the board writing down what
 * is already known -- the same thing [withdrawn] does for a wrong fill.
 *
 * **It cannot be wrong, whatever it is handed.** Only squares the answer
 * says are empty are ever crossed, so a caller passing a line that is
 * "satisfied" by a wrong mark gets nothing for the squares that are really
 * filled. Marked squares are never touched, and nor are lines with nothing
 * to fill: a blank line is satisfied by its `0` clue from the first move,
 * and crossing it unasked would hand over the opening for free.
 *
 * [canMark] is for boards where some squares cannot be written to (a Daily
 * Dig's covered ground).
 */
fun PuzzleSolution.crossesForCompletedLines(
    marks: PuzzleMarks,
    rows: Set<Int>,
    columns: Set<Int>,
    canMark: (CellCoord) -> Boolean = { true },
): List<MarkChange> {
    val owed = LinkedHashSet<CellCoord>()
    for (y in rows) {
        if ((0 until size).none { x -> isFilled(x, y) }) continue
        for (x in 0 until size) owed += CellCoord(x, y)
    }
    for (x in columns) {
        if ((0 until size).none { y -> isFilled(x, y) }) continue
        for (y in 0 until size) owed += CellCoord(x, y)
    }
    return owed
        .filter { marks[it] == CellMark.UNKNOWN && !isFilled(it) && canMark(it) }
        .map { MarkChange(it, CellMark.UNKNOWN, CellMark.CROSSED) }
}
