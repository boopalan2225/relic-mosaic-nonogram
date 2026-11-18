package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Every colour the board draws with, resolved once at the call site.
 *
 * The canvas used to take the whole of `RelicColors` and reach into it for
 * ten fields. That worked while the board wore the same palette as the rest
 * of the app; it stopped working the moment the board became a sheet of
 * paper inside a plaque, because "which `RelicColors` field does a grid
 * line use?" became a question with two answers depending on the screen.
 *
 * Naming the colours the board actually needs makes the drawing code read
 * in board terms -- [cell], [rule], [cross] -- and leaves exactly one place
 * ([rememberBoardPalette]) that knows which theme token each one comes
 * from.
 *
 * [clueInk] and [clueSpent] are here rather than at the text-style call
 * site for the same reason, even though nothing on the canvas draws with
 * them: they are board colours, the clue numbers are part of the board, and
 * splitting "board colours" across two files is how the clue ink ended up
 * borrowing the grid rule's token and going invisible the day a second
 * plaque master arrived.
 */
data class BoardPalette(
    /** The sheet: unsolved cells and the paper behind the grid. */
    val cell: Color,
    val gridLine: Color,
    /** The heavier every-fifth rule, and the grid's own hairline edge. */
    val rule: Color,
    val cross: Color,
    val mistake: Color,
    /** The X drawn on a mistake. The sheet colour, so it reads as cut out. */
    val onMistake: Color,
    /** Gold: hint rings and the cell cursor. */
    val frame: Color,
    val solidFill: Color,
    /** Clue numbers in the gutters. On the plaque, so these two flip. */
    val clueInk: Color,
    /** A finished line's numbers: spent, but still countable. */
    val clueSpent: Color,
)

@Composable
@ReadOnlyComposable
fun rememberBoardPalette(): BoardPalette {
    val colors = RelicTheme.colors
    return BoardPalette(
        cell = colors.boardSheet,
        gridLine = colors.boardSheetLine,
        rule = colors.boardRule,
        cross = colors.boardCross,
        mistake = colors.mistake,
        onMistake = colors.boardSheet,
        frame = colors.gold,
        solidFill = colors.cellFilledSolid,
        clueInk = colors.boardClueInk,
        clueSpent = colors.boardClueSpent,
    )
}
