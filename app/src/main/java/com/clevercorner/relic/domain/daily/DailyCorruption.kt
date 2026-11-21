package com.clevercorner.relic.domain.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.disagrees
import com.clevercorner.relic.domain.puzzle.withdrawn

/**
 * The Corrupted Tablet's rules of play, kept apart from the board rules
 * every kind shares (`DailySession`).
 *
 * Three styles lie in three different ways ([CorruptionStyle]), and one
 * principle runs through all of them: **nothing is a heart-costing guess.**
 * The player is only ever charged for something the board gave them enough
 * to reason about, and a lie they were warned about cannot cost them a
 * heart for believing it.
 *
 * - **Pencil ground.** On a line the player has been told may lie
 *   ([pencilLines]) marks are free and are not corrected -- correcting them
 *   would be a free peek at the answer. They are tidied for free once the
 *   line is settled.
 * - **One accusation per line.** A wrong accusation costs a heart and
 *   clears that line of suspicion for good, so the same mistake cannot be
 *   paid for twice and every dig always ends.
 */

/**
 * The lines still under suspicion: where marks are free and no hint may
 * reason from the printed clue. Empty once the lie is found.
 */
val DailySession.pencilLines: Set<LineRef>
    get() = if (flaggedLine != null) emptySet() else challenge.suspects - clearedLines

/** Every cell that rests on a line in [pencilLines]. */
val DailySession.pencilCells: Set<CellCoord>
    get() = pencilLines.flatMapTo(mutableSetOf()) { it.cells(size) }

/**
 * Lines that must not cross their own blanks on completion: the lines under
 * suspicion, and the false line itself until it is found (so a Grand Total
 * Seal, which names no suspects, cannot leak through the crosses either).
 */
internal val DailySession.crossExempt: Set<LineRef>
    get() {
        val rules = challenge.rules as? ChallengeRules.Corrupted ?: return emptySet()
        return if (flaggedLine == null) pencilLines + rules.line else emptySet()
    }

/** Whether tapping [line]'s clue can do anything: it may still be accused, or (Twin Ink) read. */
fun DailySession.isAccusable(line: LineRef): Boolean {
    val rules = challenge.rules as? ChallengeRules.Corrupted ?: return false
    if (flaggedLine != null || line in clearedLines || line.index !in 0 until size) return false
    return when (rules.style) {
        CorruptionStyle.TWIN_INK -> line == rules.line
        CorruptionStyle.SMUDGED -> line in rules.smudged
        CorruptionStyle.GRAND_TOTAL -> true
    }
}

/** The result of an accusation or a reading: [correct] says whether the caller charges a heart. */
data class Flagging(val session: DailySession, val correct: Boolean)

/**
 * Accuses [line] of carrying the false clue (Suspect Smudges and Grand
 * Total Seal). Right: its true clue is printed from now on. Wrong: the line
 * is cleared of suspicion and the caller charges one heart.
 *
 * `null` when there is nothing to accuse: no corruption, already found, the
 * line is not a suspect, or this is Twin Ink (which is read, not accused:
 * see [choosing]).
 */
fun DailySession.flagging(line: LineRef): Flagging? {
    val rules = challenge.rules as? ChallengeRules.Corrupted ?: return null
    if (rules.style == CorruptionStyle.TWIN_INK || !isAccusable(line)) return null
    return if (line == rules.line) {
        Flagging(settling(copy(flaggedLine = line)), correct = true)
    } else {
        Flagging(settling(copy(clearedLines = clearedLines + line)), correct = false)
    }
}

/**
 * Twin Ink: picks which of the two readings of the suspect line is true.
 * Right costs nothing. Wrong costs a heart -- but the true reading is
 * restored either way, so a wrong pick never leaves the dig stuck.
 *
 * `null` when this is not a Twin Ink dig, or the line is already settled.
 */
fun DailySession.choosing(reading: LineClue): Flagging? {
    val rules = challenge.rules as? ChallengeRules.Corrupted ?: return null
    if (rules.style != CorruptionStyle.TWIN_INK || flaggedLine != null) return null
    val truth = challenge.clueFor(rules.line.orientation, rules.line.index, corrected = true)
    return Flagging(settling(copy(flaggedLine = rules.line)), correct = reading == truth)
}

/**
 * [next] with whatever marks the settled lines were holding tidied up, free
 * of charge: a mark that was pencilled on a line that is no longer in doubt
 * is held to the answer after all, so a wrong one is corrected the way any
 * wrong mark is. The player has already paid for, or earned, the answer to
 * that line, so this reveals nothing they did not just learn.
 */
private fun DailySession.settling(next: DailySession): DailySession {
    val released = pencilCells - next.pencilCells
    val corrections = released
        .filter { next.isAccessible(it) && next.challenge.solution.disagrees(it, next.marks[it]) }
        .map { MarkChange(it, next.marks[it], next.marks[it].withdrawn()) }
    val tidy = if (corrections.isEmpty()) next else next.copy(marks = next.marks.with(corrections))
    return tidy.settled()
}
