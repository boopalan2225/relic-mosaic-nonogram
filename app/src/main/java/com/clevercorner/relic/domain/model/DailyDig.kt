package com.clevercorner.relic.domain.model

import com.clevercorner.relic.domain.puzzle.PuzzleSolution

/**
 * The Daily Dig: one curated find a day, and the seal that records how
 * cleanly it came out of the ground.
 *
 * See `docs/DAILY-DIG-V1.md`. The short version of what makes this
 * different from an expedition plot:
 *
 * - **The silhouette is the artifact.** An expedition board's filled cells
 *   are deliberately unrelated to the artwork behind them
 *   ([com.clevercorner.relic.domain.puzzle.PuzzleSolution]'s own note says
 *   so, and the tutorial repeats it). Here they *are* the object. The
 *   fiction that keeps both true: on an expedition you clear tesserae off
 *   a mosaic; in the Daily Dig you record the outline of an object in the
 *   ground.
 * - **Zero new image assets.** An artifact is a grid, a name and a line of
 *   prose. A hundred of them cost text, not megabytes.
 * - **Nothing is ever taken away.** No hearts, no streak to break, no
 *   timer. The only thing at stake is the seal, and losing it still leaves
 *   you with the find.
 */

/**
 * One catalogued find: a silhouette plus its museum label.
 *
 * Authored by hand under `tools/puzzlegen/assemblages` and admitted only
 * after `pictogram.py` has proved it is uniquely solvable by deduction, far
 * enough from its neighbours to look like a different object, and neither
 * trivial nor a grind. None of those properties can be checked here, which
 * is exactly why they are checked there -- at content-build time, once,
 * rather than on a player's phone, never.
 */
data class DailyArtifact(
    val id: String,
    val name: String,
    val note: String,
    val solution: PuzzleSolution,
)

/**
 * A site's worth of finds -- the content unit the Daily Dig is authored in.
 *
 * Assemblages rather than a flat pile of objects, because a site yields
 * *related* things: the Harbour Site gives an anchor, a net weight, a fish
 * hook. Twenty-four related objects are quicker to author and better as a
 * set than twenty-four unrelated ones, and the month finally has a subject.
 */
data class DailyAssemblage(
    val site: String,
    val artifacts: List<DailyArtifact>,
) {
    init {
        require(artifacts.isNotEmpty()) { "Assemblage '$site' has no artifacts" }
        val duplicates = artifacts.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(duplicates.isEmpty()) {
            "Assemblage '$site' repeats artifact ids: ${duplicates.joinToString()}"
        }
    }
}

/**
 * Today's find.
 *
 * Deterministic and derived, never stored -- the same reasoning as every
 * other daily fact in this package (see [dailyFeaturedPlot]). Given the
 * same assemblage and the same day, every device picks the same artifact
 * without agreeing on it over a network that does not exist here.
 *
 * Plain `epochDay mod size`, matching [dailyFeaturedPlot] rather than
 * inventing a second scheme. With a full assemblage of 24-31 the cycle is
 * about a month; with the current fourteen-object trial batch it is a
 * fortnight, which is visible but deliberate -- a predictable cycle is
 * easier to test a loop against than a clever one.
 *
 * @param epochDay a day number from `java.time.LocalDate.toEpochDay()`.
 *   Device-clock-based, not server-verified. The app has no authority to
 *   do better offline, and says so rather than implying otherwise.
 */
fun DailyAssemblage.artifactFor(epochDay: Long): DailyArtifact =
    artifacts[epochDay.mod(artifacts.size.toLong()).toInt()]

/**
 * Why a dig's seal broke, or `null` while it is still whole.
 *
 * Two causes, and the pairing is the point. A seal that only broke on hints
 * would leave the board with no stake at all: mistakes correct themselves
 * here ([com.clevercorner.relic.domain.puzzle.PuzzleSession.withMistakesCorrected])
 * and the Daily Dig has no hearts to spend, so a player could fill all one
 * hundred cells, let every wrong one turn into a cross, and watch the
 * artifact solve itself for free.
 *
 * Covering both closes that door with one rule rather than by reintroducing
 * hearts: **the seal records a flawless dig.** Breaking it costs nothing
 * except the mark -- the find, and the day, are yours either way.
 */
enum class SealBreak {
    /** A hint was taken. */
    HINT,

    /** A mark the answer disagreed with was laid down. */
    MISTAKE,
}

/**
 * The seal on today's dig.
 *
 * Starts whole and can only ever break, never mend: a dig is flawless or it
 * is not, and letting it recover would make the mark mean "flawless since
 * the last time you looked".
 */
data class DigSeal(val brokenBy: SealBreak? = null) {

    val isIntact: Boolean get() = brokenBy == null

    /**
     * The seal after [cause] happens. Returns the same seal when it is
     * already broken, so the *first* cause is the one remembered and a
     * second mistake cannot overwrite the hint that really ended it.
     */
    fun broken(cause: SealBreak): DigSeal =
        if (isIntact) DigSeal(cause) else this
}
