package com.clevercorner.relic.ui.daily

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.daily.ChallengeKind

/**
 * Everything the UI says or draws *about a kind*, in one place.
 *
 * Before this file, adding a challenge kind meant finding and extending six
 * scattered `when` blocks. Now it is one new case in [presentation] (the
 * compiler insists), plus the rules themselves in the domain and the bank.
 */
internal class KindPresentation(
    @StringRes val label: Int,
    /** The one-paragraph rule in the help dialog's "Today's twist" step. */
    @StringRes val helpBody: Int,
    @StringRes val helpCaption: Int,
    val diagram: MiniBoard,
    /** The kind in miniature, for the chip. [DrawScope] is square, `rect` is its whole canvas. */
    val emblem: DrawScope.(rect: Rect, gold: Color, materials: DailyMaterials) -> Unit,
    /** Whether the emblem wants a gold keyline to read on the chip (flat fills do, line art does not). */
    val keyline: Boolean,
)

internal fun ChallengeKind.presentation(): KindPresentation = when (this) {
    ChallengeKind.RESTORATION -> KindPresentation(
        label = R.string.daily_kind_restoration,
        helpBody = R.string.daily_help_restoration,
        helpCaption = R.string.daily_help_restoration_caption,
        // Row 2 is clued 5, so the pencilled cross in it is plainly wrong.
        diagram = MiniBoard(
            rows = listOf(".P...", "##X##", ".....", ".....", "....."),
            rowClues = RowClues,
            columnClues = ColumnClues,
            framedRow = 1,
            description = R.string.daily_help_cd_restoration,
        ),
        emblem = { rect, gold, _ -> drawPencil(rect, gold) },
        keyline = true,
    )

    ChallengeKind.SEALED_DISCOVERY -> KindPresentation(
        label = R.string.daily_kind_sealed,
        helpBody = R.string.daily_help_sealed,
        helpCaption = R.string.daily_help_sealed_caption,
        diagram = MiniBoard(
            rows = listOf(".##..", "#####", ".#.#.", "SSSSS", "SSSSS"),
            rowClues = RowClues,
            columnClues = ColumnClues,
            framedRow = 2,
            description = R.string.daily_help_cd_sealed,
        ),
        emblem = { rect, _, materials -> drawSediment(rect, materials, 1f) },
        keyline = true,
    )

    ChallengeKind.LOST_RECORDS -> KindPresentation(
        label = R.string.daily_kind_lost,
        helpBody = R.string.daily_help_lost,
        helpCaption = R.string.daily_help_lost_caption,
        diagram = MiniBoard(
            rows = Solved,
            rowClues = RowClues,
            columnClues = listOf("1", "4", MissingClue, "3", MissingClue),
            description = R.string.daily_help_cd_lost,
        ),
        emblem = { rect, gold, _ -> drawLostMark(rect, gold) },
        keyline = false,
    )

    // Four columns wide, like the real board is two halves: the fold sits
    // between columns 2 and 3, and the right-hand clues are the mirror sign.
    ChallengeKind.MIRROR_RELIC -> KindPresentation(
        label = R.string.daily_kind_mirror,
        helpBody = R.string.daily_help_mirror,
        helpCaption = R.string.daily_help_mirror_caption,
        diagram = MiniBoard(
            rows = listOf("#..#", "####", ".##.", "#..#", ".##."),
            rowClues = listOf("1 1", "4", "2", "1 1", "2"),
            columnClues = listOf("2\n1", "2\n1", MirroredClue, MirroredClue),
            foldAfterColumn = 2,
            description = R.string.daily_help_cd_mirror,
        ),
        emblem = { rect, gold, _ -> drawMirrorMark(rect, gold) },
        keyline = false,
    )

    // Row 4 (index 3) reads 4 where the truth is 3, so the rows add up to 14
    // and the columns to 13: the player's tell.
    ChallengeKind.CORRUPTED_TABLET -> KindPresentation(
        label = R.string.daily_kind_corrupted,
        helpBody = R.string.daily_help_corrupted,
        helpCaption = R.string.daily_help_corrupted_caption,
        diagram = MiniBoard(
            rows = Solved,
            rowClues = listOf("2", "5", "1 1", "4", "1"),
            columnClues = ColumnClues,
            framedRow = 3,
            description = R.string.daily_help_cd_corrupted,
        ),
        emblem = { rect, gold, _ -> drawCrackMark(rect, gold) },
        keyline = false,
    )
}

@Composable
internal fun ChallengeKind.label(): String = stringResource(presentation().label)

/**
 * A miniature board for the help dialog.
 *
 * [rows] is one string per row. Legend: `#` filled, `x` crossed, `.` empty,
 * `P` pencilled fill, `X` pencilled cross, `S` sediment. A clue of
 * [MissingClue] is a worn-away inscription, [MirroredClue] one implied by
 * its twin. [framedRow] gets the gold "look at this line" frame and
 * [foldAfterColumn] a dashed fold line after that many columns.
 */
internal class MiniBoard(
    val rows: List<String>,
    val rowClues: List<String>,
    val columnClues: List<String>,
    val framedRow: Int? = null,
    val foldAfterColumn: Int? = null,
    @StringRes val description: Int,
)

/** A worn inscription: unmistakably not a `0`, and not a count of anything. */
internal const val MissingClue = "?"

/** A column clue left off the far side of a Mirror Relic's fold: it equals its twin's. */
internal const val MirroredClue = "\u2194"

// A finished 5x5 used throughout, so each diagram builds on the last.
//   . # # . .   2
//   # # # # #   5
//   . # . # .   1 1
//   . # # # .   3
//   . . # . .   1
internal val RowClues = listOf("2", "5", "1 1", "3", "1")
internal val ColumnClues = listOf("1", "4", "2\n2", "3", "1")
internal val Solved = listOf(".##..", "#####", ".#.#.", ".###.", "..#..")
