package com.clevercorner.relic.ui.tutorial

import androidx.annotation.StringRes
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.tutorial.LessonPart.NONOGRAM
import com.clevercorner.relic.ui.tutorial.LessonPart.RELIC
import com.clevercorner.relic.ui.tutorial.MarkKind.CROSS
import com.clevercorner.relic.ui.tutorial.MarkKind.FILL
import com.clevercorner.relic.ui.tutorial.MarkKind.HINT
import com.clevercorner.relic.ui.tutorial.MarkKind.MISTAKE

/**
 * What a lesson is about: the puzzle itself, which any nonogram has, or how
 * this game plays it. A newcomer needs the first before the second makes sense.
 */
internal enum class LessonPart(@param:StringRes val label: Int) {
    NONOGRAM(R.string.tutorial_part_nonogram),
    RELIC(R.string.tutorial_part_relic),
}

/** One page of the walkthrough: a few words, and an animation that shows them. */
internal class Lesson(
    val part: LessonPart,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    /** What the animation shows, for screen readers: the canvas has no text of its own. */
    @param:StringRes val description: Int,
    val scene: TutorialScene,
    @param:StringRes val tip: Int? = null,
)

/**
 * Every lesson plays on the same little picture -- a ring with a gem -- so
 * the player learns one board and watches new ideas happen *to* it, instead
 * of decoding a new diagram on each page.
 *
 * ```
 * . # # # .   3
 * # . . . #   1 1
 * # . # . #   1 1 1
 * # . . . #   1 1
 * . # # # .   3
 * ```
 */
private val Ring = listOf("01110", "10001", "10101", "10001", "01110")

internal val TutorialLessons: List<Lesson> = listOf(
    // The goal. Two rows are already dug so the picture is visibly forming; the finger finishes it.
    Lesson(
        part = NONOGRAM,
        title = R.string.tutorial_goal_title,
        body = R.string.tutorial_goal_body,
        description = R.string.tutorial_goal_cd,
        scene = TutorialScene(
            solution = Ring,
            start = listOf(".###.", "#...#", ".....", ".....", "....."),
            marks = listOf(
                ScriptedMark(0, 2, FILL),
                ScriptedMark(2, 2, FILL),
                ScriptedMark(4, 2, FILL),
                ScriptedMark(4, 3, FILL),
                ScriptedMark(0, 3, FILL),
                ScriptedMark(1, 4, FILL),
                ScriptedMark(2, 4, FILL),
                ScriptedMark(3, 4, FILL),
            ),
            captions = listOf(
                Caption(0, R.string.tutorial_goal_caption_1),
                Caption(2, R.string.tutorial_goal_caption_2),
                Caption(5, R.string.tutorial_goal_caption_3),
                Caption(8, R.string.tutorial_goal_caption_4),
            ),
        ),
    ),
    // Row 1 is clued 1 1 and column 0 is clued 3; they cross at (0, 1), which both need filled.
    Lesson(
        part = NONOGRAM,
        title = R.string.tutorial_lines_title,
        body = R.string.tutorial_lines_body,
        description = R.string.tutorial_lines_cd,
        scene = TutorialScene(
            solution = Ring,
            focusRow = 1,
            focusColumn = 0,
            marks = listOf(
                ScriptedMark(0, 1, FILL),
                ScriptedMark(0, 2, FILL),
                ScriptedMark(0, 3, FILL),
                ScriptedMark(4, 1, FILL),
            ),
            captions = listOf(
                Caption(0, R.string.tutorial_lines_caption_1),
                Caption(2, R.string.tutorial_lines_caption_2),
                Caption(3, R.string.tutorial_lines_caption_3),
                Caption(4, R.string.tutorial_lines_caption_4),
            ),
        ),
    ),
    // The middle row is clued 1 1 1: runs and gaps add up to exactly five squares.
    Lesson(
        part = NONOGRAM,
        title = R.string.tutorial_read_title,
        body = R.string.tutorial_read_body,
        description = R.string.tutorial_read_cd,
        scene = TutorialScene(
            solution = Ring,
            focusRow = 2,
            marks = listOf(
                ScriptedMark(0, 2, FILL),
                ScriptedMark(1, 2, CROSS),
                ScriptedMark(2, 2, FILL),
                ScriptedMark(3, 2, CROSS),
                ScriptedMark(4, 2, FILL),
            ),
            captions = listOf(
                Caption(0, R.string.tutorial_read_caption_1),
                Caption(2, R.string.tutorial_read_caption_2),
                Caption(5, R.string.tutorial_read_caption_3),
            ),
        ),
    ),
    Lesson(
        part = NONOGRAM,
        title = R.string.tutorial_mark_title,
        body = R.string.tutorial_mark_body,
        description = R.string.tutorial_mark_cd,
        tip = R.string.tutorial_mark_tip,
        scene = TutorialScene(
            solution = Ring,
            chrome = StageChrome.TOOLS,
            marks = listOf(
                ScriptedMark(1, 0, FILL),
                ScriptedMark(2, 0, FILL),
                ScriptedMark(3, 0, FILL),
                ScriptedMark(0, 0, CROSS),
                ScriptedMark(4, 0, CROSS),
            ),
            captions = listOf(
                Caption(0, R.string.tutorial_mark_caption_1),
                Caption(3, R.string.tutorial_mark_caption_2),
                Caption(5, R.string.tutorial_mark_caption_3),
            ),
        ),
    ),
    // A 3 in a row of five can sit at either end; the one square both ends cover is certain.
    Lesson(
        part = NONOGRAM,
        title = R.string.tutorial_logic_title,
        body = R.string.tutorial_logic_body,
        description = R.string.tutorial_logic_cd,
        scene = TutorialScene(
            solution = Ring,
            focusRow = 0,
            ghost = GhostRun(row = 0, length = 3),
            marks = listOf(ScriptedMark(2, 0, FILL)),
            captions = listOf(
                Caption(0, R.string.tutorial_logic_caption_1),
                Caption(1, R.string.tutorial_logic_caption_2),
            ),
        ),
    ),
    Lesson(
        part = RELIC,
        title = R.string.tutorial_hearts_title,
        body = R.string.tutorial_hearts_body,
        description = R.string.tutorial_hearts_cd,
        scene = TutorialScene(
            solution = Ring,
            chrome = StageChrome.HEARTS,
            marks = listOf(
                ScriptedMark(0, 0, MISTAKE),
                ScriptedMark(1, 0, FILL),
            ),
            captions = listOf(
                Caption(0, R.string.tutorial_hearts_caption_1),
                Caption(1, R.string.tutorial_hearts_caption_2),
                Caption(2, R.string.tutorial_hearts_caption_3),
            ),
        ),
    ),
    // Nearly finished already, so the last lesson ends on the reward: a restored patch.
    Lesson(
        part = RELIC,
        title = R.string.tutorial_hint_title,
        body = R.string.tutorial_hint_body,
        description = R.string.tutorial_hint_cd,
        tip = R.string.tutorial_hint_tip,
        scene = TutorialScene(
            solution = Ring,
            chrome = StageChrome.HINT,
            start = listOf("x#.#x", "#xxx#", "#x.x#", "#xxx#", "x#.#x"),
            marks = listOf(
                ScriptedMark(2, 2, HINT),
                ScriptedMark(2, 0, FILL),
                ScriptedMark(2, 4, FILL),
            ),
            captions = listOf(
                Caption(0, R.string.tutorial_hint_caption_1),
                Caption(1, R.string.tutorial_hint_caption_2),
                Caption(3, R.string.tutorial_hint_caption_3),
            ),
        ),
    ),
)
