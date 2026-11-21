package com.clevercorner.relic.ui.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.ChallengeRules
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.MarkChange
import kotlin.random.Random

/**
 * **Debug builds only.** The bank's challenges grouped by kind and numbered
 * within each, so any dig is one tap away.
 *
 * Why not one flat list: the bank interleaves five kinds, and titles repeat
 * across it ("A Hurried Survey" is two different digs), so stepping through
 * it one by one meant wading through everything else and could not tell two
 * digs apart. Per kind, "Restoration #4" is unambiguous and every kind is a
 * short list.
 *
 * Pure (no Android, no state), so the rules for stepping and picking are
 * ordinary code rather than something to eyeball on a device.
 */
internal class DevCatalog(
    private val all: List<DailyChallenge>,
    private val random: Random = Random.Default,
) {
    /** The kinds the bank actually has, in declaration order. */
    val kinds: List<ChallengeKind> = ChallengeKind.entries.filter { kind -> all.any { it.kind == kind } }

    fun of(kind: ChallengeKind): List<DailyChallenge> = all.filter { it.kind == kind }

    /** One-based place of [challenge] among its own kind. */
    fun numberOf(challenge: DailyChallenge): Int = of(challenge.kind).indexOfFirst { it.id == challenge.id } + 1

    /** The neighbour of [from] [delta] places along its kind, wrapping at either end. */
    fun step(from: DailyChallenge, delta: Int): DailyChallenge {
        val group = of(from.kind)
        val index = group.indexOfFirst { it.id == from.id }
        return group[(index + delta).mod(group.size)]
    }

    /** Any dig of [kind], not [except] when there is a choice, so Random never reloads the one on screen. */
    fun random(kind: ChallengeKind, except: DailyChallenge?): DailyChallenge {
        val group = of(kind)
        return group.filter { it.id != except?.id }.ifEmpty { group }.random(random)
    }
}

/**
 * **Debug builds only.** This dig from a clean board and then laid out as
 * the answer, except the last [leave] filled squares (and their mirror twins).
 *
 * `leave = 0` is a finished dig; `leave = 3` is a dig one swipe from done.
 * Both exist so the finish -- celebration, record, reveal -- can be tested in
 * one tap per kind instead of by playing every board out.
 *
 * Coverings are lifted and a Corrupted Tablet's false clue is put right, so
 * every kind lands in a consistent state. Goes through
 * [DailySession.applying], so lines that finish cross themselves exactly as
 * they do in play.
 */
internal fun DailySession.devSolved(leave: Int = 0): DailySession {
    val rules = challenge.rules
    val fold = rules as? ChallengeRules.Mirror
    val answer = (0 until size).flatMap { y -> (0 until size).map { x -> CellCoord(x, y) } }
        .filter { challenge.solution.isFilled(it.x, it.y) }
    val skipped = answer.takeLast(leave).flatMapTo(mutableSetOf()) { listOfNotNull(it, fold?.twin(it, size)) }
    val opened = restarted().copy(
        openRegions = (rules as? ChallengeRules.SealedDiscovery)?.regions.orEmpty().toSet(),
        sketch = emptySet(),
    )
    val laid = opened.applying(
        (answer - skipped).map { MarkChange(it, opened.marks[it], CellMark.FILLED) },
    )
    return laid.devLiarRevealed()
}

/** **Debug builds only.** A Corrupted Tablet with its false clue already found; anything else unchanged. */
internal fun DailySession.devLiarRevealed(): DailySession {
    val line = (challenge.rules as? ChallengeRules.Corrupted)?.line ?: return this
    return flagging(line)?.session ?: this
}

/** **Debug builds only.** Every hint spent, so the "out of hints" path is one tap away. */
internal fun DailySession.devHintsSpent(): DailySession = copy(hintsUsed = hintsUsed + hintsRemaining)
