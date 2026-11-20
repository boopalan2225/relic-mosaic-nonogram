package com.clevercorner.relic.domain.daily

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.PuzzleClues
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import com.clevercorner.relic.domain.puzzle.deriveClues

/**
 * The Daily Dig: one curated excavation a day, each with a twist on the
 * familiar nonogram. See `docs/DAILY-DIG-CHALLENGES.md`.
 *
 * Three concrete rule types and no registry, on purpose (section 10): a
 * sealed family is the smallest thing that lets a fourth twist arrive as a
 * new case the compiler then forces every `when` to handle.
 */
enum class ChallengeKind { RESTORATION, SEALED_DISCOVERY, LOST_RECORDS }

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
}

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

    /** Every clue, including lost ones. Presentation must ask [isClueVisible] first. */
    val clues: PuzzleClues = solution.deriveClues()

    /**
     * How many squares the visible clues add up to: the one number the
     * player could work out for themselves, so showing progress against it
     * reveals nothing. Lost Records hides lines on one axis only, so the
     * other axis is always complete and is the one summed.
     */
    val visibleFillTotal: Int
        get() {
            val lost = rules as? ChallengeRules.LostRecords
            val intact = if (lost != null && lost.hiddenRows.isNotEmpty()) clues.columns else clues.rows
            return intact.sumOf { line -> line.runs.sum() }
        }

    fun isClueVisible(orientation: LineOrientation, index: Int): Boolean {
        val lost = rules as? ChallengeRules.LostRecords ?: return true
        return when (orientation) {
            LineOrientation.ROW -> index !in lost.hiddenRows
            LineOrientation.COLUMN -> index !in lost.hiddenColumns
        }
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
