package com.clevercorner.relic.ui.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.ChallengeRules
import com.clevercorner.relic.domain.daily.CorruptionStyle
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.daily.choosing
import com.clevercorner.relic.domain.daily.flagging
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.MarkChange
import kotlin.random.Random

/**
 * **Debug builds only.** The bank's challenges grouped by kind, then by
 * variant, and numbered within each, so any dig is one tap away.
 *
 * Why not one flat list: the bank interleaves five kinds and runs to
 * hundreds of digs, and titles repeat across kinds, so stepping through it
 * one by one meant wading through everything else. Per kind, "Restoration
 * #4" is unambiguous; per variant ("Twin Ink #7") a kind with several ways
 * to play is a short list again.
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

    /** The variants of [kind] in bank order; empty when it only plays one way (nothing to choose). */
    fun variantsOf(kind: ChallengeKind): List<String> =
        all.filter { it.kind == kind }.mapNotNull { it.devVariant }.distinct()

    fun of(filter: DevFilter): List<DailyChallenge> =
        all.filter { it.kind == filter.kind && (filter.variant == null || it.devVariant == filter.variant) }

    /** One-based place of [challenge] within [filter]. 0 if it is not in it. */
    fun numberOf(challenge: DailyChallenge, filter: DevFilter): Int =
        of(filter).indexOfFirst { it.id == challenge.id } + 1

    /** The neighbour of [from] [delta] places along [filter], wrapping at either end. */
    fun step(from: DailyChallenge, delta: Int, filter: DevFilter): DailyChallenge {
        val group = of(filter).ifEmpty { of(DevFilter(from.kind)) }
        val index = group.indexOfFirst { it.id == from.id }
        return group[(index + delta).mod(group.size)]
    }

    /** Any dig within [filter], not [except] when there is a choice, so Random never reloads the one on screen. */
    fun random(filter: DevFilter, except: DailyChallenge?): DailyChallenge {
        val group = of(filter)
        return group.filter { it.id != except?.id }.ifEmpty { group }.random(random)
    }
}

/** What the dev menu is browsing: a kind, optionally narrowed to one of its variants. */
data class DevFilter(val kind: ChallengeKind, val variant: String? = null)

/**
 * **Debug builds only.** The way this dig differs from others of its kind,
 * or null when its kind only plays one way.
 */
internal val DailyChallenge.devVariant: String?
    get() = when (val r = rules) {
        is ChallengeRules.SealedDiscovery -> r.releases.firstOrNull()?.line?.orientation?.let(::axisLabel)
        is ChallengeRules.LostRecords -> axisLabel(
            if (r.hiddenRows.isNotEmpty()) LineOrientation.ROW else LineOrientation.COLUMN,
        )
        is ChallengeRules.Corrupted -> when (r.style) {
            CorruptionStyle.TWIN_INK -> "Twin Ink"
            CorruptionStyle.GRAND_TOTAL -> "Grand Seal"
            CorruptionStyle.SMUDGED -> "Smudges"
        }
        else -> null
    }

private fun axisLabel(orientation: LineOrientation): String =
    if (orientation == LineOrientation.ROW) "Rows" else "Columns"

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
    val rules = challenge.rules as? ChallengeRules.Corrupted ?: return this
    val line = rules.line
    val found = when (rules.style) {
        // Twin Ink is read, not accused: pick the true reading.
        CorruptionStyle.TWIN_INK -> choosing(challenge.clueFor(line.orientation, line.index, corrected = true))
        CorruptionStyle.GRAND_TOTAL, CorruptionStyle.SMUDGED -> flagging(line)
    }
    return found?.session ?: this
}

/** **Debug builds only.** Every hint spent, so the "out of hints" path is one tap away. */
internal fun DailySession.devHintsSpent(): DailySession = copy(hintsUsed = hintsUsed + hintsRemaining)
