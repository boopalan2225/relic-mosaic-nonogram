package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CrossGlyph
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.RewardedAdState
import com.clevercorner.relic.ui.common.WreathGlyph
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.rememberRewardedAdController
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The dig's controls, as **one** row of hardware -- icon, caption, done.
 *
 * This was two stacked rows of full-width pills, then a single row of
 * gold-ringed icon buttons. The ring traded one problem for another:
 * three identical gold circles with small glyphs inside read as
 * decoration before they read as controls, to a player who has not yet
 * learned what each glyph means. The ring is gone and every button now
 * carries its own caption, which explains itself by construction -- no
 * glyph, however well drawn, loses to a word.
 *
 * Settings is here too, and emphatically *not* in the header any more. A
 * gear is chrome; the band above is a painting; the painting wins. This
 * row is where the screen keeps its hardware, so this is where the gear
 * belongs.
 */
@Composable
fun SolvingControls(
    state: PuzzleUiState,
    viewModel: PuzzleViewModel,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Still the widest thing on the row, and still labelled: it is the
        // mode every mark is made in, and the only one of the four whose
        // current *state* matters as much as its tap target.
        PaintModeToggle(state.paintMode, viewModel::setPaintMode, Modifier.weight(1f))

        HintButton(state, viewModel)

        IconLabelButton(
            onClick = onSettings,
            enabled = true,
            label = stringResource(R.string.cd_settings),
        ) {
            GearGlyph(colors.heroOnSurface, size = ToolbarIcon)
        }
    }
}

/**
 * Hint, with its remaining count on it -- and an ad behind it once that
 * count reaches zero.
 *
 * Running out is the designed state, not a dead end: the stock is small
 * ([PuzzleUiState.hintsRemaining]) precisely so that the offer gets made.
 * The caption stays "Hint" either way -- "Watch an ad for one more hint"
 * is too long to live under a 56dp icon -- and the badge carries the
 * state instead, with the fuller phrase kept for the screen reader.
 *
 * The ad's reward is granted from the controller's verified-completion
 * callback only -- see [RewardedAdController]. A dismissed or failed ad
 * grants nothing and leaves the badge exactly as it was.
 */
@Composable
private fun HintButton(state: PuzzleUiState, viewModel: PuzzleViewModel) {
    val colors = RelicTheme.colors
    val controller = rememberRewardedAdController()
    val exhausted = state.hintsRemaining <= 0
    val adReady = controller.state == RewardedAdState.READY

    IconLabelButton(
        onClick = {
            if (exhausted) controller.show(viewModel::grantHint) else viewModel.useHint()
        },
        enabled = state.canPlay && (!exhausted || adReady),
        label = stringResource(R.string.puzzle_hint),
        semanticLabel = stringResource(
            if (exhausted) R.string.puzzle_hint_watch else R.string.puzzle_hint,
        ),
        badge = {
            HintBadge(
                count = state.hintsRemaining,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // Hung off the icon's corner rather than parked on it.
                    // At 22dp an 18dp badge sharing the same box is not a
                    // badge, it is a lid.
                    .offset(x = BadgeOffsetX, y = BadgeOffsetY),
            )
        },
    ) {
        LampGlyph(
            tint = if (exhausted) colors.heroOnSurfaceMuted else colors.gold,
            size = HintIcon,
        )
    }
}

/**
 * The toolbar's material: hero surface, gold rule.
 *
 * One declaration rather than one per control, so the radius and the fill
 * cannot drift apart between the toggle, the buttons and the finished
 * card. [enabled] lets the panel *recede toward the page* rather than
 * swapping to a different token, which is what keeps a spent Hint looking
 * like the same object turned off instead of a different, plainer control.
 *
 * That recession is [heroSurfaceGradient]'s own `enabled` flag and not a
 * black wash over the top. A 22% black veil is a reasonable "off" on a
 * near-black panel and turns a parchment one into wet cement, which is
 * exactly what a disabled control looked like in light theme.
 */
@Composable
internal fun Modifier.toolbarSurface(shape: Shape, enabled: Boolean = true): Modifier =
    clip(shape)
        .background(heroSurfaceGradient(enabled), shape)
        .border(FrameWidth, goldFrame(), shape)

/**
 * Hint and Settings: an icon and a caption, no ring around either.
 *
 * Every icon sits in a slot of the same height ([IconSlotHeight]), centred,
 * so a 32dp lamp and a 22dp gear still put their captions on one baseline.
 *
 * [semanticLabel] lets the screen reader hear something richer than the
 * caption on screen -- Hint's exhausted state needs "watch an ad for one
 * more", too long a sentence to print under a 56dp icon but exactly the
 * sentence a screen reader should say instead of just "Hint".
 */
@Composable
internal fun IconLabelButton(
    onClick: () -> Unit,
    enabled: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    semanticLabel: String = label,
    badge: (@Composable BoxScope.() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    val colors = RelicTheme.colors

    Column(
        modifier = modifier
            .widthIn(min = ControlMinWidth)
            .heightIn(min = ControlHeight)
            .clip(RoundedCornerShape(ControlCorner))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = ControlPaddingV)
            .clearAndSetSemantics {
                contentDescription = semanticLabel
                role = Role.Button
                if (!enabled) disabled()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier.height(IconSlotHeight),
            contentAlignment = Alignment.Center,
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                icon()
                badge?.invoke(this)
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) colors.heroOnSurface else colors.heroOnSurfaceMuted,
            maxLines = 1,
        )
    }
}

/**
 * Hints left, perched on the corner of the icon that spends them.
 *
 * Zero is not hidden -- it is the state that offers the ad, so it has to
 * be visible enough to explain why the icon went grey.
 */
@Composable
private fun HintBadge(count: Int, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    Box(
        modifier = modifier
            .size(BadgeSize)
            .background(if (count > 0) colors.action else colors.textSecondary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/**
 * Fill/Cross, as the widest thing on the toolbar.
 *
 * This is the one control a stroke always goes through, so it keeps its
 * labels full-width rather than the smaller caption-under-icon treatment
 * Hint and Settings use: the others answer "what does this button
 * do", which a glyph plus a short word can manage, and this one answers
 * "what will my next tap *do*", which needs the room.
 *
 * The selected half fills with a gold gradient rather than a flat cream
 * key, which is what makes it read as a brass fitting on the plaque
 * instead of a generic Material toggle dropped onto a themed background.
 *
 * Built as two equal `Modifier.weight(1f)` segments sharing one row rather
 * than a sliding selection indicator: a nonogram's mode changes mid-stroke
 * sometimes, and a selection that animates its position would lag exactly
 * the input it is supposed to confirm.
 */
@Composable
internal fun PaintModeToggle(
    mode: PaintMode,
    onModeChange: (PaintMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            // Fixed, not a minimum: the per-entry segments below fill the
            // Row's height, so a `heightIn(min = ...)` here leaves the Row
            // with no bound to fill *against* and it inflates to whatever
            // height its parent happens to have on offer -- which, next to
            // a `weight(1f)` board, is "nearly the whole screen".
            .height(ControlHeight)
            .toolbarSurface(shape)
            .padding(ToggleInset),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PaintMode.entries.forEach { entry ->
            val selected = mode == entry
            val tint = if (selected) colors.paintOnSelected else colors.heroOnSurfaceMuted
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
                    PaintMode.CROSS -> CrossGlyph(tint, size = 16.dp)
                }
                Spacer(Modifier.size(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = tint,
                    maxLines = 1,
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
            .size(14.dp)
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .toolbarSurface(shape)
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
                color = colors.heroOnSurface,
            )
        }
        Text(
            text = stringResource(R.string.puzzle_restored_body, tiles),
            style = MaterialTheme.typography.bodySmall,
            color = colors.heroOnSurfaceMuted,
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
                color = colors.heroOnSurfaceMuted,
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

/**
 * Section 7's comfortable target, applied to every control on the row.
 *
 * Bumped from the ringed design's 48dp: the icon buttons are no longer
 * square, they are an icon stacked over a caption, and 48dp of *height*
 * started clipping the caption's descenders before this moved to 56. Now
 * 60: the 32dp hint lamp ([HintIcon]) plus its caption and 4dp of padding
 * needs about 59, and the Fill/Cross toggle shares the height, so it keeps
 * the taller target. Not more -- the plaque above is height-bound, so every
 * dp here is a dp off the card.
 */
private val ControlHeight = 60.dp
private val FrameWidth = 1.5.dp

/**
 * The toolbar's glyphs, a shade larger than the 18dp default.
 *
 * These three carry no ring and no fill of their own -- they are a mark
 * on the page next to a filled toggle -- so they need the extra weight to
 * look like they belong on the same row as it.
 */
private val ToolbarIcon = 22.dp

/**
 * The hint lamp, bigger than its neighbours on purpose.
 *
 * The lamp is a wide, low silhouette -- a spout, a belly and a handle with
 * empty corners above and below -- so at the gear's 22dp it carries far
 * less ink than the gear does and reads as the smallest thing on the row,
 * on the one control the player most wants to find when stuck.
 */
internal val HintIcon = 32.dp

/** Height of the icon area every toolbar button reserves, sized for the largest icon. */
private val IconSlotHeight = HintIcon

/** The hint count, small enough to perch on a corner without hiding the icon. */
private val BadgeSize = 16.dp

/** Padding above and below an [IconLabelButton]'s icon and caption; the badge's headroom comes out of this. */
private val ControlPaddingV = 4.dp

/**
 * How far off the icon's corner the badge hangs.
 *
 * Both values are bounded by the button's own padding: the Column clips
 * to its ripple shape, so a badge pushed past the padding around the icon
 * gets its corner shaved off. [BadgeOffsetY] is therefore *derived* from
 * [ControlPaddingV] rather than a number of its own -- it was a literal
 * (-5dp) tuned for 6dp of padding, and trimming the padding to 4dp to win
 * back height for the board silently clipped the top of the bubble.
 * Whoever changes the padding next now moves the badge with it. One dp is
 * left clear for antialiasing.
 *
 * Declared after [ControlPaddingV] on purpose: top-level properties
 * initialise in file order, and reading one that is further down is a
 * compile error.
 */
private val BadgeOffsetX = 7.dp
private val BadgeOffsetY = -ControlPaddingV + 1.dp

/** Keeps Hint and Settings from crowding each other at arm's length. */
private val ControlMinWidth = 54.dp
private val ControlCorner = 10.dp

/** Breathing room between the toggle's frame and its keys. */
private val ToggleInset = 5.dp

private val NoteCorner = 14.dp
