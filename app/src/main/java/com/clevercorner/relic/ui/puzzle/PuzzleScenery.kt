package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.rememberChromeImage
import com.clevercorner.relic.data.art.rememberChromePainter
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The puzzle screen's scenery: the ground it stands on, the plaque the
 * board is mounted in, and the ruins along its foot.
 *
 * All three used to be one fixed jewel-green identity -- the "dig table" --
 * shared by both themes on the argument that a table does not change colour
 * when the lights go on. In practice that produced the one screen in Relic
 * whose light theme was built out of a dark theme's values, which is the
 * complaint this file exists to answer. The puzzle screen now stands on the
 * app's own page grounds, and only the *board* keeps a palette of its own.
 */

/**
 * The page, crown to foot.
 *
 * Exactly the ramp Home paints, for exactly the same reason: a backdrop
 * colour at the top, the body the content sits on through the middle, and
 * the ground a footer silhouette blends into at the bottom. Home's version
 * has to place its stops by measurement, because it has real paintings to
 * meet at both ends; here there is only the footer to meet, so the stops
 * are fixed and the middle is allowed to be generous.
 *
 * The crown is held to the top [CrownStop] because that is roughly where
 * the header plaque ends. Above the plaque the page is the warm (or navy)
 * colour the rest of the app opens with; below it the page is the body the
 * board sits on. A single flat fill is what made the old screen read as a
 * slab rather than a space.
 */
@Composable
fun puzzleGround(): Brush {
    val colors = RelicTheme.colors
    return remember(colors) {
        Brush.verticalGradient(
            0f to colors.pageCrown,
            CrownStop to colors.pageSurface,
            BodyStop to colors.pageSurface,
            1f to colors.pageGround,
        )
    }
}

/** Where the crown has finished becoming the body. Just below the plaque. */
private const val CrownStop = 0.22f

/** Where the body starts becoming the ground the ruins stand on. */
private const val BodyStop = 0.78f

/**
 * The plaque the board is mounted in: gold frame, flower finial, ruled
 * flourish along the foot.
 *
 * Two masters, one per theme. There was one for a while -- the parchment
 * plaque, shown in dark mode too -- which is why clue ink used to be a
 * single dark colour and why the board was the brightest thing on a
 * near-black screen by a distance.
 *
 * Decoded here rather than inside the canvas: `imageResource` caches
 * against the composition and a draw lambda is not a composable scope, so
 * hoisting it is both required and the thing that keeps the bitmap decoded
 * once per board instead of once per frame.
 */
@Composable
fun puzzleBoardPlaque(): ImageBitmap = rememberChromeImage(
    if (RelicTheme.isDark) R.drawable.puzzle_board_frame_dark
    else R.drawable.puzzle_board_frame_light,
)

/**
 * The ruins along the bottom of the screen.
 *
 * A **laid-out row**, not a backdrop behind the controls. Floating it
 * behind them would cost no height, which sounds like the better trade
 * until you notice the toolbar is 114dp of opaque pills and the footer is
 * 95dp of arches: the scenery would be entirely hidden by the thing it was
 * supposed to sit behind. So it takes its own strip, and the toolbar sits
 * on the skyline rather than in front of it.
 *
 * The two masters are not one painting in two colourways -- the sunlit one
 * has taller arches and a higher horizon than the dusk one -- so each is
 * drawn at **its own** proportions and the footer is simply shorter at
 * night. Squashing a skyline to make two files agree is visible; this is
 * not. `FillWidth` does that sizing from the bitmap, which is why there is
 * no aspect constant here to drift out of date.
 *
 * The files are trimmed to their painted bounds, so there is no
 * transparent tail to compensate for -- unlike Home's pathway, whose
 * masters are deliberately left intact.
 *
 * The ad banner, when there is one, goes directly below this: the slot is
 * [com.clevercorner.relic.ui.RelicNavHost]'s and sits outside the screen,
 * so "footer at the bottom, ad under it" needs nothing arranged here.
 */
@Composable
fun PuzzleFooter(modifier: Modifier = Modifier) {
    Image(
        painter = rememberChromePainter(
            if (RelicTheme.isDark) R.drawable.puzzle_footer_dark
            else R.drawable.puzzle_footer_light,
        ),
        // Decorative. It is a skyline; a screen reader gains nothing.
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = modifier.fillMaxWidth(),
    )
}
