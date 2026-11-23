package com.clevercorner.relic.ui.tutorial

import androidx.annotation.StringRes
import com.clevercorner.relic.domain.puzzle.PuzzleClues
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import com.clevercorner.relic.domain.puzzle.deriveClues
import com.clevercorner.relic.ui.puzzle.LIFE_BUDGET
import kotlin.math.abs
import kotlin.math.min

/**
 * What a scripted finger does to one square. Each kind knows how long its
 * moment lasts ([slotBeats]) and when, inside that moment, the square
 * actually changes ([landBeat]) -- a hint needs a long look at its ring
 * before the fill, a mistake needs a long look at its flash after.
 */
internal enum class MarkKind(val slotBeats: Float, val landBeat: Float) {
    FILL(slotBeats = 1f, landBeat = 0.6f),
    CROSS(slotBeats = 1f, landBeat = 0.6f),

    /** A fill on a square that is empty in the picture: flashes red, costs a heart, is corrected. */
    MISTAKE(slotBeats = 1.8f, landBeat = 0.6f),

    /** A fill the game points out first. No finger: the ring does the pointing. */
    HINT(slotBeats = 2.2f, landBeat = 1.6f),
}

internal class ScriptedMark(val x: Int, val y: Int, val kind: MarkKind)

/** A clue's run, drawn translucent and slid along a row to show where it *could* sit. */
internal class GhostRun(val row: Int, val length: Int)

/** Shown from the moment [afterMarks] squares have landed, until the next caption takes over. */
internal class Caption(val afterMarks: Int, @param:StringRes val text: Int)

/** Which tool is lit in the stage's toolbar. */
internal enum class Tool { FILL, CROSS }

/** The extra control the lesson needs on stage beside the board. */
internal enum class StageChrome { NONE, TOOLS, HEARTS, HINT }

/** Where the pointing finger is, in cell units (a square's centre is `x + 0.5`). */
internal class Finger(val x: Float, val y: Float, val pressed: Float, val alpha: Float)

internal class GhostPose(val left: Float, val alpha: Float)

/**
 * One lesson's animation, as a script played against a clock in *beats*.
 *
 * The board is never stored as state. Everything on stage -- the finger,
 * each square, the ghost, the hearts, the caption -- is a pure function of
 * the clock, so a still frame (for people who have turned animations off)
 * is just "ask the same functions about the last beat". The functions are
 * cheap enough to call from a draw lambda sixty times a second.
 *
 * Timeline: an intro (the focus frame, or the ghost sweep), then one slot
 * per [marks] entry, then a hold so the finished picture can be read.
 *
 * @param solution `'1'` filled, `'0'` empty. The clues are derived from it,
 *   the same way the real board's are.
 * @param start what the board already shows: `'#'` filled, `'x'` crossed,
 *   `'.'` unknown. Defaults to an untouched board.
 * @param focusRow a row to frame in gold, and whose clue to light up.
 * @param focusColumn the same, for a column.
 */
internal class TutorialScene(
    val solution: List<String>,
    val marks: List<ScriptedMark>,
    val captions: List<Caption>,
    val chrome: StageChrome = StageChrome.NONE,
    val start: List<String> = List(solution.size) { ".".repeat(solution.size) },
    val focusRow: Int? = null,
    val focusColumn: Int? = null,
    val ghost: GhostRun? = null,
) {
    val size: Int = solution.size
    val clues: PuzzleClues = PuzzleSolution.fromRowStrings(solution).deriveClues()

    private val introBeats = if (ghost != null) GhostIntroBeats else LeadBeats
    private val slotStarts: List<Float> = marks.runningFold(introBeats) { at, mark -> at + mark.kind.slotBeats }

    /** The beat the last finger lifts. */
    val marksEnd: Float = slotStarts.last()
    val totalBeats: Float = marksEnd + HoldBeats

    /** Whether the script ends with every filled square of the picture in place. */
    val completes: Boolean = run {
        val filled = mutableSetOf<Pair<Int, Int>>()
        start.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c == '#') filled += x to y } }
        marks.filter { it.kind == MarkKind.FILL || it.kind == MarkKind.HINT }.forEach { filled += it.x to it.y }
        solution.indices.all { y -> solution[y].indices.all { x -> solution[y][x] != '1' || (x to y) in filled } }
    }

    init {
        require(marks.isNotEmpty()) { "A lesson with nothing to do is not a lesson" }
        require(captions.firstOrNull()?.afterMarks == 0) { "The first caption must show from the start" }
        require(start.size == size && start.all { it.length == size }) { "start must match the solution's shape" }
        // A script that teaches a wrong answer is worse than none: fail at load, loudly.
        marks.forEach { mark ->
            require(mark.x in 0 until size && mark.y in 0 until size) { "Mark outside the board: ${mark.x},${mark.y}" }
            val inPicture = solution[mark.y][mark.x] == '1'
            val fills = mark.kind == MarkKind.FILL || mark.kind == MarkKind.HINT
            require(inPicture == fills) { "${mark.kind} at ${mark.x},${mark.y} contradicts the solution" }
        }
    }

    fun landsAt(index: Int): Float = slotStarts[index] + marks[index].kind.landBeat

    /** 0 until the mark lands, then 1 once its pop has finished. */
    fun landed(index: Int, t: Float): Float = ((t - landsAt(index)) / PopBeats).coerceIn(0f, 1f)

    fun sinceLanding(index: Int, t: Float): Float = t - landsAt(index)

    private fun landedCount(t: Float): Int = marks.indices.count { landsAt(it) <= t }

    fun captionAt(t: Float): Int = captions.indexOfLast { it.afterMarks <= landedCount(t) }

    fun heartsLit(t: Float): Int {
        val spent = marks.indices.count { marks[it].kind == MarkKind.MISTAKE && landsAt(it) <= t }
        return (LIFE_BUDGET - spent).coerceAtLeast(0)
    }

    private fun slotIndexAt(t: Float): Int =
        slotStarts.dropLast(1).indexOfLast { it <= t }.coerceAtLeast(0)

    fun toolAt(t: Float): Tool =
        if (marks[slotIndexAt(t)].kind == MarkKind.CROSS) Tool.CROSS else Tool.FILL

    fun hintPulsing(t: Float): Boolean = marks.indices.any {
        marks[it].kind == MarkKind.HINT && t >= slotStarts[it] && t <= landsAt(it)
    }

    /** How strongly the hint ring around mark [index] shows: it rises, waits, and fades once the square fills. */
    fun hintStrength(index: Int, t: Float): Float {
        if (marks[index].kind != MarkKind.HINT) return 0f
        val into = t - slotStarts[index]
        if (into < 0f) return 0f
        val rise = min(into / HintRiseBeats, 1f)
        val fade = 1f - ((into - marks[index].kind.landBeat) / HintFadeBeats).coerceIn(0f, 1f)
        return rise * fade
    }

    fun fingerAt(t: Float): Finger? {
        if (t < introBeats || t >= marksEnd) return null
        val index = slotIndexAt(t)
        val mark = marks[index]
        if (mark.kind == MarkKind.HINT) return null

        val into = t - slotStarts[index]
        val target = mark.x + 0.5f to mark.y + 0.5f
        val origin = marks.getOrNull(index - 1)?.let { it.x + 0.5f to it.y + 0.5f }
            ?: (target.first to size.toFloat())
        val travel = smooth(into / mark.kind.landBeat)
        val pressed = (1f - abs(into - mark.kind.landBeat) / PressBeats).coerceIn(0f, 1f)

        // The first finger rises into view and the last one drifts away; the ones between just travel.
        val arriving = if (index == 0) (into / FingerFadeBeats).coerceIn(0f, 1f) else 1f
        val leaving = if (index == marks.lastIndex) {
            1f - ((into - mark.kind.landBeat - FingerLingerBeats) / FingerFadeBeats).coerceIn(0f, 1f)
        } else {
            1f
        }
        return Finger(
            x = origin.first + (target.first - origin.first) * travel,
            y = origin.second + (target.second - origin.second) * travel,
            pressed = pressed,
            alpha = min(arriving, leaving),
        )
    }

    fun ghostAt(t: Float): GhostPose? {
        val run = ghost ?: return null
        if (t >= introBeats) return null
        // Triangle wave 0 -> 1 -> 0, eased so the run lingers at each end.
        val u = t / GhostSweepBeats
        val wave = 1f - abs(u % 2f - 1f)
        val alpha = min(t / FingerFadeBeats, (introBeats - t) / FingerFadeBeats).coerceIn(0f, 1f)
        return GhostPose(left = (size - run.length) * smooth(wave), alpha = alpha)
    }

    /** How much of the ghost's two end positions overlap, as a 0..1 glow: the squares that are certain. */
    fun overlapGlow(t: Float): Float {
        val pose = ghostAt(t) ?: return 0f
        return pose.alpha * (t / introBeats).coerceIn(0f, 1f)
    }

    /** 0..1 over the beat after the last square lands, for a script that finishes the picture. */
    fun celebration(t: Float): Float {
        if (!completes) return 0f
        return ((t - landsAt(marks.lastIndex) - PopBeats) / CelebrationBeats).coerceIn(0f, 1f)
    }

    private fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}

/** One beat is this long. Everything else in the script is measured in beats. */
internal const val BeatMillis = 650

private const val LeadBeats = 1.5f
private const val GhostIntroBeats = 6f
private const val GhostSweepBeats = 1.5f
private const val HoldBeats = 2.5f
private const val PopBeats = 0.35f
private const val PressBeats = 0.25f
private const val FingerFadeBeats = 0.3f
private const val FingerLingerBeats = 0.1f
private const val HintRiseBeats = 0.5f
private const val HintFadeBeats = 0.6f
private const val CelebrationBeats = 1.6f
