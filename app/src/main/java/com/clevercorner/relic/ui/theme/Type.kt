package com.clevercorner.relic.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.clevercorner.relic.R

/**
 * Material's scale, lightly tuned. Chrome, dialogs and list rows draw from
 * this; the painted screens draw from [RelicTypography] below.
 */
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
    ),
)

/**
 * Named roles for the illustrated screens.
 *
 * Material's scale names a *size* (`headlineSmall`); these name a **job**.
 * The concept's hierarchy is carried by the serif/sans split far more than
 * by point size -- titles are serif because they are inscriptions,
 * descriptions are sans because they are instructions -- and a call site
 * asking for `headlineSmall` has no way to express that. So it asks for
 * [displayTitle] instead, and the decision behind it lives here.
 */
@Immutable
data class RelicTypography(
    /** The current expedition's name. The largest type on Home. */
    val displayTitle: TextStyle,
    /** A shortcut door's name. */
    val cardTitle: TextStyle,
    /** Lettering inside a primary button. */
    val actionLabel: TextStyle,
    /** Descriptions and prose. Sans: this one is read, not admired. */
    val body: TextStyle,
    /** Small uppercase label above or across something, with tracking. */
    val eyebrow: TextStyle,
    /** "11 / 36 plots". Stronger than generic secondary text, as it is a fact. */
    val progressLabel: TextStyle,
)

/**
 * The platform serif. **A placeholder, and currently the wrong one.**
 *
 * Playfair Display -- the concept's actual face, and a high-contrast didone
 * that the platform serif is not -- was bundled here as a single 300KB
 * variable font with its OFL licence alongside it. Both files were removed
 * from the project afterwards and this declaration was reverted to
 * [FontFamily.Serif], so the illustrated screens are presently set in Noto
 * Serif, or in whatever serif the OEM happens to substitute.
 *
 * That is a deliberate-looking change made outside this file, so it is
 * being left alone rather than quietly undone. It is recorded here because
 * a comment claiming a bundled font that is not in the APK is worse than
 * no comment at all.
 *
 * To restore it: drop `PlayfairDisplay[wght].ttf` into `res/font/`, put
 * `OFL.txt` in `assets/fonts/` (the licence requires redistribution of its
 * terms), and build the family with `FontVariation.weight()` for Regular
 * and Bold off the one `wght` axis -- which needs API 26, this project's
 * `minSdk` exactly.
 *
 * Whatever lands here, it must not be one of the serifs sitting in macOS's
 * font folder. Baskerville, Didot and Georgia are all right there and all
 * Apple-licensed; none may be redistributed in an APK.
 */
private val Serif = FontFamily.Serif

/**
 * The platform sans.
 *
 * The concept's descriptions are set in a humanist sans that Roboto is a
 * fair stand-in for, and a second bundled face to carry two lines of
 * ten-point text would be a poor trade even when the serif comes back.
 */
private val Sans = FontFamily.Default

/**
 * Sizes are fixed `sp`, so they scale with the user's font setting. Nothing
 * on Home is allowed to shrink text to protect the composition; the layout
 * yields instead. See the Home screen's scroll behaviour.
 *
 * [displayTitle] is sized against the longest word in the catalogue rather
 * than by eye. "Laurel-Crowned" measures 190dp at 24sp in a 187dp column,
 * which is how a 3dp overflow turned into "Laurel-Crowne / d Muse" on a
 * real device; 21sp gives it 169dp and 10% of headroom for a substituted
 * serif with wider metrics.
 */
val RelicType = RelicTypography(
    displayTitle = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
    ),
    cardTitle = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    actionLabel = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.2.sp,
    ),
    body = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
    ),
    eyebrow = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        // Wide enough to read as a stamped caption. Applied here rather than
        // at the call site, which is where it used to live.
        letterSpacing = 1.8.sp,
    ),
    progressLabel = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
)
