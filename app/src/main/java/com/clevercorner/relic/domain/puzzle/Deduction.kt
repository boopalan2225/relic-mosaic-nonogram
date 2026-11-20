package com.clevercorner.relic.domain.puzzle

import com.clevercorner.relic.domain.art.CellCoord

/** Whether a deduction was read across a row or down a column. */
enum class LineOrientation { ROW, COLUMN }

/**
 * Why a deduction holds.
 *
 * This is the part section 4 actually asks for: a hint should explain the
 * next deduction, not just hand over an answer. The kind is what lets the UI
 * say "every arrangement overlaps here" instead of "trust me".
 */
enum class DeductionKind {
    /** Every legal arrangement of this line's runs covers these cells. */
    OVERLAP,

    /** Every run in the line is already placed, so what remains must be empty. */
    LINE_COMPLETE,

    /** What is already marked rules out every arrangement but this one. */
    FORCED,
}

/** One teachable step: these cells, this mark, for this reason. */
data class Deduction(
    val orientation: LineOrientation,
    /** Zero-based index of the row or column it was read from. */
    val lineIndex: Int,
    val clue: LineClue,
    val kind: DeductionKind,
    val mark: CellMark,
    val cells: List<CellCoord>,
)

/**
 * What asking for a hint produced.
 *
 * [Contradiction] exists because a hint must never lie. Every deduction below
 * reasons from the player's own marks, so if one of those marks is wrong, the
 * reasoning is built on a false premise and could "prove" nonsense. When that
 * happens the only honest hint is to point at the bad mark -- and pointedly
 * not to silently delete it, because erasing the player's work uninvited is
 * worse than being told where to look.
 */
sealed interface HintResult {
    data class Explained(val deduction: Deduction) : HintResult

    data class Contradiction(val cell: CellCoord) : HintResult

    data object Nothing : HintResult
}

/**
 * Finds the next single-line deduction available from the current marks.
 *
 * Rows first, then columns, each in index order, so the same board always
 * produces the same hint -- a hint that wandered would be impossible to learn
 * from. Filled deductions are preferred over empty ones within a line because
 * they visibly advance the picture.
 *
 * This is a *single-line* solver on purpose. It is exactly the class of
 * reasoning a human is expected to do (§4), so anything it finds is something
 * the player could have found, which is what makes the explanation teaching
 * rather than cheating.
 */
fun PuzzleSession.nextDeduction(): Deduction? {
    for (y in 0 until size) {
        deductionInLine(LineOrientation.ROW, y)?.let { return it }
    }
    for (x in 0 until size) {
        deductionInLine(LineOrientation.COLUMN, x)?.let { return it }
    }
    return null
}

/**
 * A hint: the explained deduction, the bad mark blocking one, or nothing left.
 *
 * [HintResult.Contradiction] is close to unreachable now and that is the
 * point. Every stroke is corrected against the answer the instant it is
 * committed ([PuzzleSession.withMistakesCorrected]) and hints only ever
 * apply marks the solver proved, so a board at rest cannot carry a wrong
 * mark for this to find. It stays as the honest answer to "what if one
 * gets through anyway" -- a legacy save, a future mode that stops
 * correcting -- because the alternative is reasoning from a false premise
 * and calling it a hint.
 */
fun PuzzleSession.nextHint(): HintResult {
    mistakes.firstOrNull()?.let { return HintResult.Contradiction(it) }
    return nextDeduction()?.let(HintResult::Explained) ?: HintResult.Nothing
}

private fun PuzzleSession.deductionInLine(
    orientation: LineOrientation,
    index: Int,
): Deduction? {
    val clue = when (orientation) {
        LineOrientation.ROW -> clues.rows[index]
        LineOrientation.COLUMN -> clues.columns[index]
    }
    val cellAt = { position: Int ->
        when (orientation) {
            LineOrientation.ROW -> CellCoord(position, index)
            LineOrientation.COLUMN -> CellCoord(index, position)
        }
    }
    val known = (0 until size).map { marks[cellAt(it)] }
    return deduceLine(orientation, index, clue, known, cellAt) { true }
}

/**
 * The single-line deduction available in one line, given what is [known].
 *
 * The engine both boards share. [known] is whatever the caller is prepared
 * to *reason from* -- the expedition passes the marks as they stand, the
 * Daily Dig passes only the player's own marks, never a provisional sketch.
 * [actionable] filters cells the caller cannot mark (a sealed region), so a
 * hint never points somewhere the player is not allowed to touch.
 *
 * `null` when the line yields nothing new -- or contradicts its clue; tell
 * the two apart with [lineIsConsistent].
 */
internal fun deduceLine(
    orientation: LineOrientation,
    index: Int,
    clue: LineClue,
    known: List<CellMark>,
    cellAt: (Int) -> CellCoord,
    actionable: (Int) -> Boolean,
): Deduction? {
    if (known.none { it == CellMark.UNKNOWN }) return null

    val analysis = analyseLine(known.size, clue.runs, known) ?: return null

    val forcedFilled = mutableListOf<CellCoord>()
    val forcedEmpty = mutableListOf<CellCoord>()
    for (position in known.indices) {
        if (known[position] != CellMark.UNKNOWN || !actionable(position)) continue
        if (!analysis.canBeEmpty[position]) forcedFilled += cellAt(position)
        if (!analysis.canBeFilled[position]) forcedEmpty += cellAt(position)
    }

    val untouched = known.all { it == CellMark.UNKNOWN }
    val placed = known.count { it == CellMark.FILLED }

    return when {
        forcedFilled.isNotEmpty() -> Deduction(
            orientation = orientation,
            lineIndex = index,
            clue = clue,
            kind = if (untouched) DeductionKind.OVERLAP else DeductionKind.FORCED,
            mark = CellMark.FILLED,
            cells = forcedFilled,
        )

        forcedEmpty.isNotEmpty() -> Deduction(
            orientation = orientation,
            lineIndex = index,
            clue = clue,
            kind = if (placed == clue.runs.sum()) {
                DeductionKind.LINE_COMPLETE
            } else {
                DeductionKind.FORCED
            },
            mark = CellMark.CROSSED,
            cells = forcedEmpty,
        )

        else -> null
    }
}

/** Whether any arrangement of [clue] fits what is [known] in one line. */
internal fun lineIsConsistent(clue: LineClue, known: List<CellMark>): Boolean =
    analyseLine(known.size, clue.runs, known) != null

private class LineAnalysis(val canBeFilled: BooleanArray, val canBeEmpty: BooleanArray)

/**
 * Which cells *could* be filled and which *could* be empty, across every
 * arrangement of [runs] that is consistent with what is already marked.
 *
 * A cell that can never be empty is therefore filled; one that can never be
 * filled is therefore empty. That is the whole engine.
 *
 * Returns `null` when no arrangement fits at all, which means the marks
 * contradict the clues -- the caller treats that as "do not reason from this".
 */
private fun analyseLine(length: Int, runs: List<Int>, known: List<CellMark>): LineAnalysis? {
    val canBeFilled = BooleanArray(length)
    val canBeEmpty = BooleanArray(length)
    var found = false

    forEachArrangement(length, runs, known) { line ->
        found = true
        for (i in 0 until length) {
            if (line[i]) canBeFilled[i] = true else canBeEmpty[i] = true
        }
    }

    return if (found) LineAnalysis(canBeFilled, canBeEmpty) else null
}

/**
 * Walks every arrangement of [runs] in a line of [length] that does not
 * contradict [known].
 *
 * Recursive placement with pruning. A 10-cell line has only a handful of
 * arrangements once a few cells are marked, so this stays trivial -- no cache
 * and no bitset cleverness required for a board this size.
 */
private fun forEachArrangement(
    length: Int,
    runs: List<Int>,
    known: List<CellMark>,
    onArrangement: (BooleanArray) -> Unit,
) {
    val line = BooleanArray(length)

    fun place(runIndex: Int, from: Int) {
        if (runIndex == runs.size) {
            // Everything left over has to be empty, so none of it may be a
            // cell the player has already filled.
            for (i in from until length) {
                if (known[i] == CellMark.FILLED) return
            }
            for (i in from until length) line[i] = false
            onArrangement(line)
            return
        }

        val runLength = runs[runIndex]
        val tail = runs.drop(runIndex).sum() + (runs.size - runIndex - 1)
        var start = from
        while (start + tail <= length) {
            // Cells skipped before this run are empty; if one of them is
            // already filled, every later start skips it too -- stop.
            if (start > from && known[start - 1] == CellMark.FILLED) break

            val gap = start + runLength
            val fits = (start until gap).none { known[it] == CellMark.CROSSED } &&
                (gap >= length || known[gap] != CellMark.FILLED)

            if (fits) {
                for (i in from until start) line[i] = false
                for (i in start until gap) line[i] = true
                if (gap < length) line[gap] = false
                place(runIndex + 1, gap + 1)
            }
            start++
        }
    }

    place(0, 0)
}
