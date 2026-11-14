package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The one "take me back to Home" action, as a [CircleIconButton].
 *
 * This replaces the former per-screen back chevron, and the reasoning is
 * worth recording because it is a navigation *rule*, not a style choice:
 *
 * - **Back is the system's job.** Android's back gesture already pops exactly
 *   one level off the stack on every screen, for free, and it works the same
 *   way in every app the player owns. An on-screen chevron that does
 *   `popBackStack()` is a second, worse copy of a control the platform
 *   already draws.
 * - **Home is *not* back.** From Puzzle, back means "to the map"; from a
 *   category, back means "to the browser". Neither gets you out of a
 *   four-deep drill in one tap. That is the gap this button fills, and it is
 *   the only reason it earns its 44dp.
 *
 * The glyph is the compass, which is already the Expeditions tab's icon in
 * [com.clevercorner.relic.ui.RelicNavHost] -- Home *is* the Expeditions tab,
 * so reusing its icon means the button points at something the player has
 * already learned rather than introducing a second symbol for one place.
 */
@Composable
fun HomeButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CircleIconButton(
        onClick = onClick,
        contentDescription = stringResource(R.string.cd_home),
        modifier = modifier,
    ) {
        CompassGlyph(RelicTheme.colors.textPrimary)
    }
}
