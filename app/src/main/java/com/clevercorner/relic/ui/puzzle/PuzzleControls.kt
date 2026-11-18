package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CrossGlyph
import com.clevercorner.relic.ui.common.LightbulbGlyph
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.UndoGlyph
import com.clevercorner.relic.ui.common.WreathGlyph
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The dig's controls, as two stacked rows of gold-edged dig-table hardware.
 *
 * Fill/Cross gets its own full-width row because it is the mode every mark
 * is made in -- the thing the player's eye should find without hunting
 * through smaller icon chips -- and Undo/Hint share the row below it as two
 * equal pills. Everything is cut from the same panel material as the clue
 * boxes on the board, because this toolbar and the board are the same
 * object (a dig table), not a board plus a Material settings strip bolted
 * underneath it.
 */
@Composable
fun SolvingControls(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PaintModeToggle(state.paintMode, viewModel::setPaintMode)

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val colors = RelicTheme.colors

            ToolbarPill(
                onClick = viewModel::undo,
                enabled = state.canUndo,
                modifier = Modifier.weight(1f),
            ) {
                UndoGlyph(if (state.canUndo) colors.jewelOnPanel else colors.jewelOnPanelMuted)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.puzzle_undo),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.jewelOnPanel,
                )
            }

            ToolbarPill(
                onClick = viewModel::useHint,
                enabled = state.hintsRemaining > 0,
                modifier = Modifier.weight(1f),
            ) {
                LightbulbGlyph(if (state.hintsRemaining > 0) colors.gold else colors.jewelOnPanelMuted)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.puzzle_hint),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.jewelOnPanel,
                )
                Spacer(Modifier.size(6.dp))
                HintCountBadge(state.hintsRemaining)
            }
        }
    }
}

/**
 * The dig table's own hardware material: panel fill, gold rule.
 *
 * One declaration rather than one per control, so the radius and the fill
 * cannot drift apart between the toggle and the two pills below it.
 * [enabled] dims the panel itself rather than swapping to a different
 * token, which is what keeps a spent Undo looking like the *same object*,
 * turned off, instead of a different and plainer control.
 */
@Composable
private fun Modifier.toolbarSurface(shape: Shape, enabled: Boolean = true): Modifier {
    val colors = RelicTheme.colors
    val fill = Brush.verticalGradient(listOf(colors.jewelPanel, colors.jewelPanelDeep))
    return clip(shape)
        .background(fill, shape)
        .then(if (enabled) Modifier else Modifier.background(Color.Black.copy(alpha = 0.22f), shape))
        .border(FrameWidth, goldFrame(), shape)
}

/** Undo and Hint: same pill, different payload. */
@Composable
private fun ToolbarPill(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            // Section 7: 48dp minimum for anything tappable.
            .heightIn(min = ControlHeight)
            .toolbarSurface(PillShape, enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Hints left, on the Hint button itself.
 *
 * The control and the number it governs belong together; this used to be a
 * chip at the opposite end of the header.
 */
@Composable
private fun HintCountBadge(count: Int) {
    val colors = RelicTheme.colors
    Box(
        modifier = Modifier
            .size(22.dp)
            .background(if (count > 0) colors.action else colors.jewelOnPanelMuted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/**
 * Fill/Cross, full width and labelled, rather than a pair of small icon
 * chips sharing a row with Undo and Hint.
 *
 * This is the one control a stroke always goes through, so it gets the
 * widest, most legible treatment on the screen: the selected half fills
 * with a gold gradient rather than a flat cream key, which is what makes
 * it read as the dig table's own brass fitting instead of a generic
 * Material toggle dropped onto a themed background.
 *
 * Built as two equal `Modifier.weight(1f)` segments sharing one row rather
 * than a sliding selection indicator: a nonogram's mode changes mid-stroke
 * sometimes, and a selection that animates its position would lag exactly
 * the input it is supposed to confirm.
 */
@Composable
private fun PaintModeToggle(mode: PaintMode, onModeChange: (PaintMode) -> Unit) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val fill = Brush.verticalGradient(listOf(colors.jewelPanel, colors.jewelPanelDeep))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Fixed, not a minimum: the per-entry segments below fill the
            // Row's height, so a `heightIn(min = ...)` here leaves the Row
            // with no bound to fill *against* and it inflates to whatever
            // height its Column parent happens to have on offer -- which,
            // next to a `weight(1f)` board, is "nearly the whole screen".
            .height(ControlHeight)
            .clip(shape)
            .background(fill, shape)
            .border(FrameWidth, goldFrame(), shape)
            .padding(ToggleInset),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PaintMode.entries.forEach { entry ->
            val selected = mode == entry
            val tint = if (selected) colors.paintOnSelected else colors.jewelOnPanelMuted
            val label = stringResource(entry.labelRes())
            val keyShape = RoundedCornerShape(percent = 50)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(keyShape)
                    .then(
                        if (selected) {
                            Modifier.background(
                                Brush.verticalGradient(listOf(colors.goldSoft, colors.gold)),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .selectable(selected = selected, onClick = { onModeChange(entry) })
                    .semantics { contentDescription = label },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (entry) {
                    PaintMode.FILL -> FilledSquareGlyph(tint)
                    PaintMode.CROSS -> CrossGlyph(tint)
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = tint,
                )
            }
        }
    }
}

private fun PaintMode.labelRes(): Int = when (this) {
    PaintMode.FILL -> R.string.puzzle_fill
    PaintMode.CROSS -> R.string.puzzle_cross
}

@Composable
private fun FilledSquareGlyph(tint: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .background(tint, RoundedCornerShape(3.dp)),
    )
}

/**
 * The reward screen, such as it is: solved, saved, and the patch is already
 * on the map.
 *
 * A laurel wreath and a count, then one way onward. There is no score and
 * no stars -- section 1 is firm that nothing here grades the player -- so
 * the celebration is the *picture*, which is sitting uncovered in the tray
 * directly above this card. The card's job is to say "that is yours now"
 * and get out of the way.
 */
@Composable
fun RestoredActions(
    tiles: Int,
    coinsAwarded: Int,
    dailyBonusAwarded: Int,
    dailyStreakAfterClaim: Int?,
    onBackToMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(NoteCorner)
    val fill = Brush.verticalGradient(listOf(colors.jewelPanel, colors.jewelPanelDeep))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill, shape)
            .border(FrameWidth, goldFrame(), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WreathGlyph(colors.gold)
            Text(
                text = stringResource(R.string.puzzle_restored),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.jewelOnPanel,
            )
        }
        Text(
            text = stringResource(R.string.puzzle_restored_body, tiles),
            style = MaterialTheme.typography.bodySmall,
            color = colors.jewelOnPanelMuted,
        )
        // The pay packet. Shown only when there is one: re-entering a plot
        // that was already restored pays nothing, and a "+0 coins" would be
        // a worse lie than silence.
        if (coinsAwarded > 0) {
            Text(
                text = stringResource(R.string.coins_earned, coinsAwarded),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.gold,
            )
        }
        // A second line, not folded into the one above: this plot paid
        // twice today for two different reasons, and the player should be
        // able to tell "that was the dig" from "that was today's feature"
        // rather than wonder why the usual reward looked unusually large.
        if (dailyBonusAwarded > 0) {
            Text(
                text = dailyStreakAfterClaim?.let {
                    stringResource(R.string.daily_bonus_earned_with_streak, dailyBonusAwarded, it)
                } ?: stringResource(R.string.daily_bonus_earned, dailyBonusAwarded),
                style = MaterialTheme.typography.labelMedium,
                color = colors.jewelOnPanelMuted,
            )
        }
        PrimaryActionPill(
            label = stringResource(R.string.puzzle_back_to_map),
            onClick = onBackToMap,
            fill = PillFill.ACTION,
            laurels = false,
        )
    }
}

/** Section 7's comfortable target, applied to every control on the row. */
private val ControlHeight = 52.dp
private val FrameWidth = 1.5.dp

private val PillShape = RoundedCornerShape(percent = 50)

/** Breathing room between the toggle's frame and its keys. */
private val ToggleInset = 5.dp

private val NoteCorner = 14.dp
