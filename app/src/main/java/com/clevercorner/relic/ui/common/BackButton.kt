package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Up one level", as a [CircleIconButton].
 *
 * This reverses an earlier rule -- recorded in [HomeButton] and in
 * `RelicNavHost` -- that no screen should draw its own back control because
 * "back is the system gesture's job". That argument was half right, and the
 * wrong half is worth spelling out so it does not get re-litigated:
 *
 * - **It is not a duplicate of a platform control; it *is* the platform
 *   convention.** Material's top app bar specifies a navigation icon on
 *   every non-top-level destination, and Android's own apps all draw one.
 *   An app that omits it is the odd one out, not the restrained one.
 * - **Under gesture navigation there is nothing on screen to duplicate.**
 *   The edge swipe is invisible and has to be known in advance. A drawn
 *   control is the only visible way out.
 * - **An edge swipe is not available to everyone.** It is a precise
 *   gesture at the very edge of the glass; a 44dp target in a predictable
 *   corner is reachable by people for whom that swipe is not, and it is
 *   reachable one-handed on a large screen where the far edge is not.
 *
 * What the old rule got *right* is kept: [HomeButton] is a different
 * control, not a louder version of this one. Back goes up exactly one
 * level; Home leaves an arbitrarily deep drill in a single tap. They are
 * only ever drawn together when they would actually do different things --
 * see `RelicNavHost`, which hides Home on any screen Back would already
 * take you home from.
 *
 * The glyph is the plain chevron rather than something more ornate.
 * Everything else in the header is decoration the player can take or leave;
 * this is the control they reach for when they are lost, and a wayfinding
 * control is the wrong place to be charming.
 */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CircleIconButton(
        onClick = onClick,
        contentDescription = stringResource(R.string.cd_back),
        modifier = modifier,
    ) {
        ChevronLeftGlyph(RelicTheme.colors.textPrimary)
    }
}
