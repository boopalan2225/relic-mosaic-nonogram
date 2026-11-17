package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Every colour the board canvas draws with, resolved once at the call site.
 *
 * The canvas used to take the whole of `RelicColors` and reach into it for
 * ten fields. That worked while the board wore the same palette as the rest
 * of the app; it stopped working the moment the board became a cream sheet
 * on a green table, because \"which `RelicColors` field does a grid line
 * use?\" became a question with two answers depending on the screen.
 *
 * Naming the dozen colours the board actually needs makes the drawing code
 * read in board terms -- [cell], [rule], [cross] -- and leaves exactly one
 * place ([rememberBoardPalette]) that knows which theme token each one comes
 * from.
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
    /** Gold: the grid's frame, the clue panels' edge, hints and the cursor. */
    val frame: Color,
    val panel: Color,
    val panelDeep: Color,
    val solidFill: Color,
)

@Composable
@ReadOnlyComposable
fun rememberBoardPalette(): BoardPalette {
    val colors = RelicTheme.colors
    return BoardPalette(
        cell = colors.jewelBoard,
        gridLine = colors.jewelBoardLine,
        rule = colors.jewelBoardRule,
        cross = colors.jewelCross,
        mistake = colors.cellMistake,
        onMistake = colors.jewelBoard,
        frame = colors.gold,
        panel = colors.jewelPanel,
        panelDeep = colors.jewelPanelDeep,
        solidFill = colors.cellFilledSolid,
    )
}
