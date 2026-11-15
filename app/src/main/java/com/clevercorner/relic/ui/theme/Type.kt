package com.clevercorner.relic.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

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
 * The concept's hierarchy is carried by the serif/sans split far more than by
 * point size -- titles are serif because they are inscriptions, descriptions
 * are sans because they are instructions -- and a call site asking for
 * `headlineSmall` has no way to express that. So it asks for [displayTitle]
 * instead, and the two decisions behind it live here.
 *
 * ### On the serif
 *
 * [FontFamily.Serif] is the platform's serif, which is Noto Serif on most
 * devices and whatever the OEM substituted on the rest. The concept's
 * wordmark is a high-contrast didone that Noto is not, and no amount of
 * weight tuning will make it one.
 *
 * This is a **placeholder, not the answer**. The project bundles no font
 * resources yet; when an appropriately licensed display serif is added, it
 * is swapped in at these six declarations and nowhere else -- which is the
 * entire reason the roles exist before the font does. Pretending the
 * platform serif is final would be the actual mistake.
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

private val Serif = FontFamily.Serif
private val Sans = FontFamily.Default

/**
 * Sizes are fixed `sp`, so they scale with the user's font setting. Nothing
 * on Home is allowed to shrink text to protect the composition; the layout
 * yields instead. See the Home screen's scroll behaviour.
 */
val RelicType = RelicTypography(
    displayTitle = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
    ),
    cardTitle = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
    ),
    actionLabel = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 23.sp,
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
