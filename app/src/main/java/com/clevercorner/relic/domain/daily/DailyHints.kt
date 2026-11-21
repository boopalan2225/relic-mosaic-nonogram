package com.clevercorner.relic.domain.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.Deduction
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.deduceLine

/** What asking for help on a Daily Dig produced. */
sealed interface DailyHint {
    /** A teachable single-line step, using only what the player can see. */
    data class Explained(val deduction: Deduction) : DailyHint

    /**
     * Corrupted Tablet only, and only once: the printed row clues and column
     * clues add up to different totals, so one of them is false. Names no line.
     */
    data class TotalsDisagree(val rowTotal: Int, val columnTotal: Int) : DailyHint

    /**
     * No single-line step exists from the current marks. Said honestly
     * rather than accusing an arbitrary cell the logic cannot single out.
     */
    data object Nothing : DailyHint
}

/**
 * The next hint, reasoned from **player-visible information only**
 * (section 9). Never the answer, never a lost clue, never a provisional
 * sketch mark: those are claims to test, not facts to build on. The hint
 * reads clues and the player's own marks, so it teaches a deduction rather
 * than reciting the answer.
 *
 * Reuses the expedition's line engine ([deduceLine]) with different inputs:
 * that is the whole adaptation.
 */
fun DailySession.nextHint(): DailyHint {
    if (hasCorruption && flaggedLine == null && !totalsRevealed) {
        return DailyHint.TotalsDisagree(challenge.printedRowTotal, challenge.printedColumnTotal)
    }
    val lines = visibleLines()
    for ((orientation, index) in lines.map { it.orientation to it.index }) {
        val cells = LineRef(orientation, index).cells(size)
        val deduction = deduceLine(
            orientation = orientation,
            index = index,
            clue = clueAt(orientation, index),
            known = trustedLine(orientation, index),
            cellAt = cells::get,
        ) { position -> isAccessible(cells[position]) }
        // A hint never lies. Reasoning from a false clue can "prove" a wrong
        // square, so any step the answer contradicts is dropped, silently.
        if (deduction != null && deduction.cells.none { disagrees(it, deduction.mark) }) {
            return DailyHint.Explained(deduction)
        }
    }
    return DailyHint.Nothing
}

private fun DailySession.visibleLines(): List<LineRef> = LineOrientation.entries.flatMap { orientation ->
    (0 until size).filter { challenge.isClueVisible(orientation, it) }.map { LineRef(orientation, it) }
}

/** The line as the hint may reason from it: sketch claims read as unknown. */
private fun DailySession.trustedLine(orientation: LineOrientation, index: Int): List<CellMark> =
    LineRef(orientation, index).cells(size).map { cell: CellCoord ->
        if (isSketch(cell)) CellMark.UNKNOWN else marks[cell]
    }
