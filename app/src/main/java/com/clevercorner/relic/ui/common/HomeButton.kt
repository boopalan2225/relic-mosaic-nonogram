package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The one "take me back to Home" action, as a [CircleIconButton].
 *
 * **Home is not Back**, and that distinction is the whole reason this
 * exists. From Puzzle, back means "to the map"; from a category, back means
 * "to the browser". Neither gets you out of a four-deep drill in one tap.
 * That is the gap this fills, and it is the only thing that earns its 44dp.
 *
 * This used to be the *only* navigation control, on the argument that an
 * on-screen back chevron merely duplicated the system gesture. That half of
 * the reasoning turned out to be wrong -- see [BackButton] -- and screens
 * now draw both. The correction matters here because the two are no longer
 * interchangeable: `RelicNavHost` omits this button entirely on any screen
 * where Back would already reach Home, so it is never a louder copy of the
 * control beside it.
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
