package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The Relic wordmark: the painted logo asset, light or dark to match the
 * resolved theme.
 *
 * This used to be a vector stand-in -- serif text with a drawn temple and
 * laurel glyphs -- because the painted artwork did not exist. It does now, so
 * the stand-in is gone rather than kept around as a fallback nobody would
 * ever see. (The temple and laurel *glyphs* survive on their own merits: the
 * Museum tab icon and the map's CTA flourishes still draw them.)
 *
 * The asset carries its own "MOSAIC NONOGRAMS" ribbon, which is why Home no
 * longer prints a tagline underneath it -- that line said "Nonogram Puzzle
 * Expeditions" directly below the word "NONOGRAMS".
 *
 * Sized by [height] rather than by width: the light and dark masters are
 * painted, not generated from one template, so their aspect ratios differ by
 * about two percent. Pinning the height keeps the header's vertical rhythm
 * identical across themes and lets the negligible width difference fall
 * where it may. [ContentScale.Fit] guarantees neither is ever distorted.
 */
@Composable
fun RelicWordmark(
    modifier: Modifier = Modifier,
    height: Dp = WordmarkHeight,
) {
    Image(
        painter = painterResource(
            if (RelicTheme.isDark) R.drawable.relic_logo_dark else R.drawable.relic_logo_light
        ),
        // It is an image *of text*, so it gets that text as its alternative
        // rather than being hidden from screen readers.
        contentDescription = stringResource(R.string.app_name),
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height),
    )
}

/** Home's wordmark height. The only size it is currently drawn at. */
val WordmarkHeight = 104.dp
