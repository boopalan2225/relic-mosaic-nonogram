package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R

/**
 * A pair of painted laurel sprigs around whatever [content] is centred
 * between them: the same artwork that flanks Home's primary pill, used to
 * end a long screen on a note rather than on blank paper.
 *
 * The painted sprigs, not `LaurelSprigGlyph`: that vector is drawn for
 * 16-20dp, and stretched to flourish size it comes apart into loose dashes.
 */
@Composable
fun LaurelFlourish(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        LaurelSprig(R.drawable.laurel_sprig_left, FlourishSprigSize)
        content()
        LaurelSprig(R.drawable.laurel_sprig_right, FlourishSprigSize)
    }
}

private val FlourishSprigSize = 44.dp
