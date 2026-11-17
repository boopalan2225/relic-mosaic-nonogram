package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Up one level", as a [CircleIconButton].
 *
 * This reverses an earlier rule -- recorded in the Home button's old kdoc and
 * in `RelicNavHost` -- that no screen should draw its own back control because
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
 * The chrome compass ("Home") button that used to sit beside this one has
 * since been removed app-wide; Back is now the only drawn navigation
 * control in every header. The reasoning above still stands for why a
 * drawn control exists at all.
 *
 * The ring is now cut from the same material as [CategoryEmblem] --
 * `heroSurfaceGradient()` fill, `goldFrame()` border -- circular instead of
 * the identity tile's rounded square, so it reads as the same family of
 * chrome without borrowing the tile's shape. The chevron tints
 * `heroOnSurface` rather than `textPrimary` for exactly the reason recorded
 * against the Start Expedition CTA: a fill that changes between themes
 * needs an on-colour that was actually checked against both of them, and
 * `heroOnSurface` is the token built for that (9.0-12.5:1 either way).
 */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CircleIconButton(
        onClick = onClick,
        contentDescription = stringResource(R.string.cd_back),
        modifier = modifier,
        background = heroSurfaceGradient(),
        borderWidth = FrameWidth,
        borderBrush = goldFrame(),
    ) {
        ChevronLeftGlyph(RelicTheme.colors.heroOnSurface)
    }
}
