package com.clevercorner.relic.domain.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.PuzzleClues
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import com.clevercorner.relic.domain.puzzle.deriveClues

/**
 * The Daily Dig: one curated excavation a day, each with a twist on the
 * familiar nonogram. See `docs/DAILY-DIG-CHALLENGES.md`.
 *
 * Concrete rule types and no registry, on purpose (section 10): a sealed
 * family is the smallest thing that lets another twist arrive as a new case
 * the compiler then forces every `when` to handle. Per-kind *presentation*
 * lives in one place, `ui/daily/ChallengeKindPresentation.kt`.
 */
enum class ChallengeKind {
    RESTORATION,
    SEALED_DISCOVERY,
    LOST_RECORDS,
    MIRROR_RELIC,
    CORRUPTED_TABLET,
}

/**
 * A deliberately framed detail of an existing painting.
 *
 * Reuse without duplication: the source art stays one asset and the daily
 * board is a [crop] of it, drawn through one continuous transform. [crop] is
 * square in source pixels so the square board never stretches it.
 */
data class DailyComposition(
    val id: String,
    val art: ArtAsset,
    val crop: UvRect,
    val subject: String,
    val note: String,
) {
    init {
        require(crop.left >= 0f && crop.top >= 0f && crop.right <= 1f && crop.bottom <= 1f) {
            "Composition '$id' crop leaves the artwork"
        }
        require(crop.width > 0f && crop.height > 0f) { "Composition '$id' crop is empty" }
        val widthPx = crop.width * art.size.width
        val heightPx = crop.height * art.size.height
        require(kotlin.math.abs(widthPx - heightPx) <= widthPx * SquareTolerance) {
            "Composition '$id' crop is ${widthPx}x$heightPx source px; daily crops must be square"
        }
    }

    private companion object {
        const val SquareTolerance = 0.01f
    }
}

/** One row or column, by zero-based index. */
data class LineRef(val orientation: LineOrientation, val index: Int) {
    fun cells(size: Int): List<CellCoord> = (0 until size).map { position ->
        when (orientation) {
            LineOrientation.ROW -> CellCoord(position, index)
            LineOrientation.COLUMN -> CellCoord(index, position)
        }
    }
}

/** Resolving [line] lifts the covering over [region]. */
data class Release(val line: LineRef, val region: String)

/** What makes a day different. Exactly one per challenge. */
sealed interface ChallengeRules {
    val kind: ChallengeKind

    /**
     * A provisional survey: [sketch] holds editable claims, some right and
     * some wrong. `UNKNOWN` means no claim. The clues remain the only truth.
     */
    data class Restoration(val sketch: PuzzleMarks) : ChallengeRules {
        override val kind get() = ChallengeKind.RESTORATION
    }

    /**
     * Covered regions opened in order. [regions] is one region id per cell,
     * row-major, so the regions partition the board by construction.
     */
    data class SealedDiscovery(
        val size: Int,
        val regions: List<String>,
        val initiallyOpen: Set<String>,
        val releases: List<Release>,
    ) : ChallengeRules {
        override val kind get() = ChallengeKind.SEALED_DISCOVERY

        fun regionAt(cell: CellCoord): String = regions[cell.y * size + cell.x]
    }

    /** Whole clues worn away. Never zero, never a wildcard run: simply absent. */
    data class LostRecords(
        val hiddenRows: Set<Int>,
        val hiddenColumns: Set<Int>,
    ) : ChallengeRules {
        override val kind get() = ChallengeKind.LOST_RECORDS
    }

    /**
     * A relic folded down the middle: the answer is its own mirror image, so
     * a cell and its [twin] always carry the same mark and the board writes
     * both at once. Column clues on the far side of the fold are implied by
     * their twins and so are not printed (see [isPrinted]).
     */
    data class Mirror(val axis: MirrorAxis) : ChallengeRules {
        override val kind get() = ChallengeKind.MIRROR_RELIC

        fun twin(cell: CellCoord, size: Int): CellCoord = CellCoord(size - 1 - cell.x, cell.y)

        fun isPrinted(orientation: LineOrientation, index: Int, size: Int): Boolean =
            orientation == LineOrientation.ROW || index < size / 2
    }

    /**
     * One clue is printed wrong. [shown] is what the tablet says on [line];
     * the truth is whatever the answer derives. How the player catches the
     * lie is the [style]; each one hands them something checkable, so the
     * false clue is found by reasoning and never by luck alone.
     *
     * Finding the line restores its true clue (see `DailySession.flagging`
     * and `DailySession.choosing`).
     */
    data class Corrupted(
        val line: LineRef,
        val shown: LineClue,
        val style: CorruptionStyle,
        /** Twin Ink only: whether the false reading is listed before the true one. */
        val falseFirst: Boolean = true,
        /** Suspect Smudges only: every smudged line, the false one among them. */
        val smudged: Set<LineRef> = emptySet(),
    ) : ChallengeRules {
        override val kind get() = ChallengeKind.CORRUPTED_TABLET
    }
}

/**
 * How a Corrupted Tablet lies, and so what the player has to catch it with.
 *
 * Every style is admitted at build time only if the lie can be refuted by
 * line deduction alone (`tools/puzzlegen/daily_kinds.py`), so none of them
 * is a guess.
 */
enum class CorruptionStyle {
    /** The suspect line prints two readings. The board shows which cannot be true. */
    TWIN_INK,

    /** A seal prints the true number of squares. The side whose clues disagree with it lies. */
    GRAND_TOTAL,

    /** A few clues are smudged, the false one among them; every other clue is honest. */
    SMUDGED,
}

/** Which way a Mirror Relic folds. Only the vertical fold (left onto right) ships. */
enum class MirrorAxis { VERTICAL }

/**
 * One authored excavation. Immutable for a given [id] and [version]: a save
 * made against a version is only ever interpreted against that version.
 */
class DailyChallenge(
    val id: String,
    val version: Int,
    val title: String,
    val narrative: String,
    val completionNote: String,
    val solution: PuzzleSolution,
    val composition: DailyComposition,
    val rules: ChallengeRules,
) {
    val size: Int get() = solution.size
    val kind: ChallengeKind get() = rules.kind

    /** How this Corrupted Tablet lies; null on every other kind. */
    val corruptionStyle: CorruptionStyle? get() = (rules as? ChallengeRules.Corrupted)?.style

    /**
     * Every clue the answer derives, **true** ones. Private on purpose: the
     * tablet may print something else (see [clueFor]), so presentation, hints
     * and line-completion must never read these directly.
     */
    private val trueClues: PuzzleClues = solution.deriveClues()

    private fun trueClue(orientation: LineOrientation, index: Int): LineClue = when (orientation) {
        LineOrientation.ROW -> trueClues.rows[index]
        LineOrientation.COLUMN -> trueClues.columns[index]
    }

    /**
     * The clue as the tablet prints it: the one accessor everything that
     * reads a clue goes through. Only a Corrupted Tablet prints something
     * other than the truth, and only until the player has flagged that line
     * ([corrected]) or the dig is finished.
     */
    fun clueFor(orientation: LineOrientation, index: Int, corrected: Boolean = false): LineClue {
        val corruption = (rules as? ChallengeRules.Corrupted)
            ?.takeIf { !corrected && it.line == LineRef(orientation, index) }
        return corruption?.shown ?: trueClue(orientation, index)
    }

    /**
     * How many squares the answer fills. A Grand Total Seal prints exactly
     * this number; everything else only uses it as the progress bar's scale.
     */
    val answerTotal: Int get() = trueClues.rows.sumOf { line -> line.runs.sum() }

    /**
     * The lines whose printed clue the player is told may be false, and so
     * which no hint may reason from and no mark on is held to the answer
     * until the lie is found (see `DailySession.pencilLines`). Empty for a
     * Grand Total Seal, where only the side is known, and for every other kind.
     */
    val suspects: Set<LineRef>
        get() = when (val r = rules) {
            is ChallengeRules.Corrupted -> when (r.style) {
                CorruptionStyle.TWIN_INK -> setOf(r.line)
                CorruptionStyle.SMUDGED -> r.smudged
                CorruptionStyle.GRAND_TOTAL -> emptySet()
            }
            else -> emptySet()
        }

    /**
     * Twin Ink: both readings of the suspect line, in the order the tablet
     * lists them. Null on every other dig, and the answer to "which is true"
     * is never exposed here: the order is authored, not derived.
     */
    val twinReadings: List<LineClue>?
        get() {
            val r = (rules as? ChallengeRules.Corrupted)?.takeIf { it.style == CorruptionStyle.TWIN_INK } ?: return null
            val truth = trueClue(r.line.orientation, r.line.index)
            return if (r.falseFirst) listOf(r.shown, truth) else listOf(truth, r.shown)
        }

    /**
     * How many squares the visible clues add up to: the one number the
     * player could work out for themselves, so showing progress against it
     * reveals nothing. Every kind's true clues add up to the answer's
     * squares; summing the axis Lost Records leaves intact (or the rows)
     * keeps it the sum of clues the player can really see.
     */
    val visibleFillTotal: Int
        get() {
            val intact = when (val r = rules) {
                is ChallengeRules.LostRecords ->
                    if (r.hiddenRows.isNotEmpty()) trueClues.columns else trueClues.rows
                else -> trueClues.rows
            }
            return intact.sumOf { line -> line.runs.sum() }
        }

    fun isClueVisible(orientation: LineOrientation, index: Int): Boolean = when (val r = rules) {
        is ChallengeRules.LostRecords -> when (orientation) {
            LineOrientation.ROW -> index !in r.hiddenRows
            LineOrientation.COLUMN -> index !in r.hiddenColumns
        }
        is ChallengeRules.Mirror -> r.isPrinted(orientation, index, size)
        else -> true
    }

    private companion object {
        const val MinSmudged = 2
        const val MaxSmudged = 4
    }

    init {
        when (val r = rules) {
            is ChallengeRules.Restoration -> {
                require(r.sketch.size == size) { "Challenge '$id' sketch size mismatch" }
                require(r.sketch.countOf(CellMark.UNKNOWN) < size * size) {
                    "Challenge '$id' Restoration needs at least one sketch mark"
                }
            }

            is ChallengeRules.SealedDiscovery -> validateSealed(r)

            is ChallengeRules.LostRecords -> {
                require(r.hiddenRows.all { it in 0 until size }) { "Challenge '$id' hidden row out of range" }
                require(r.hiddenColumns.all { it in 0 until size }) { "Challenge '$id' hidden column out of range" }
                require(r.hiddenRows.isNotEmpty() || r.hiddenColumns.isNotEmpty()) {
                    "Challenge '$id' Lost Records hides nothing"
                }
                // A lost row and a lost column cross at a cell no clue
                // constrains, so such a board can never be unique.
                require(r.hiddenRows.isEmpty() || r.hiddenColumns.isEmpty()) {
                    "Challenge '$id' Lost Records must hide lines on one axis only"
                }
            }

            is ChallengeRules.Mirror -> {
                require(size % 2 == 0) { "Challenge '$id' Mirror Relic needs an even board" }
                require((0 until size).all { y -> (0 until size).all { x -> solution.isFilled(x, y) == solution.isFilled(size - 1 - x, y) } }) {
                    "Challenge '$id' Mirror Relic answer is not symmetric"
                }
            }

            is ChallengeRules.Corrupted -> {
                require(r.line.index in 0 until size) { "Challenge '$id' corrupted line out of range" }
                require(r.shown.runs.all { it >= 1 } && r.shown.minimumSpan <= size) {
                    "Challenge '$id' corrupted clue cannot fit a line"
                }
                require(r.shown != trueClue(r.line.orientation, r.line.index)) {
                    "Challenge '$id' corrupted clue equals the true one"
                }
                when (r.style) {
                    CorruptionStyle.SMUDGED -> {
                        require(r.line in r.smudged && r.smudged.size in MinSmudged..MaxSmudged) {
                            "Challenge '$id' smudges $MinSmudged to $MaxSmudged lines, the false one among them"
                        }
                        require(r.smudged.all { it.index in 0 until size }) {
                            "Challenge '$id' smudged line out of range"
                        }
                    }
                    CorruptionStyle.TWIN_INK, CorruptionStyle.GRAND_TOTAL ->
                        require(r.smudged.isEmpty()) { "Challenge '$id' smudges lines outside Suspect Smudges" }
                }
            }
        }
    }

    /**
     * The release graph must be walkable from the opening regions: every
     * trigger line entirely open before it is needed, never inside the
     * region it releases, and every region eventually reachable. Otherwise
     * the dig could deadlock, which is a content bug, so it fails at load.
     */
    private fun validateSealed(r: ChallengeRules.SealedDiscovery) {
        require(r.size == size && r.regions.size == size * size) { "Challenge '$id' region map size mismatch" }
        val all = r.regions.toSet()
        require(r.initiallyOpen.isNotEmpty() && all.containsAll(r.initiallyOpen)) {
            "Challenge '$id' must open at least one known region"
        }
        val open = r.initiallyOpen.toMutableSet()
        var progressed = true
        while (progressed) {
            progressed = false
            for (release in r.releases) {
                if (release.region in open) continue
                val lineRegions = release.line.cells(size).map(r::regionAt).toSet()
                require(release.region !in lineRegions) {
                    "Challenge '$id' release line ${release.line} runs through the region it opens"
                }
                if (open.containsAll(lineRegions)) {
                    open += release.region
                    progressed = true
                }
            }
        }
        require(open == all) { "Challenge '$id' leaves regions ${all - open} unreachable" }
    }
}
