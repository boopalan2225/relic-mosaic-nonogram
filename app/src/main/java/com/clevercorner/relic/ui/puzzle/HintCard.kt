package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.puzzle.Deduction
import com.clevercorner.relic.domain.puzzle.DeductionKind
import com.clevercorner.relic.domain.puzzle.HintResult
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.ui.common.LightbulbGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The hint, in words.
 *
 * The domain decides *what* follows and why; this only phrases it. Keeping
 * the wording here is what lets `domain/` stay free of Android resources
 * (sequencing rule 2) while still producing a hint that teaches.
 *
 * It is a live region so a screen reader announces the explanation when it
 * appears, rather than leaving it to be discovered by swiping.
 */
@Composable
fun HintCard(hint: HintResult, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.jewelPanel, shape)
            .border(1.dp, colors.gold, shape)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LightbulbGlyph(colors.gold, Modifier.padding(top = 2.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = hint.explain(),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.jewelOnPanel,
            )
        }

        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.hint_dismiss), color = colors.gold)
        }
    }
}

@Composable
private fun HintResult.explain(): String = when (this) {
    is HintResult.Explained -> deduction.explain()
    is HintResult.Contradiction ->
        stringResource(R.string.hint_contradiction, cell.y + 1, cell.x + 1)
    HintResult.Nothing -> stringResource(R.string.hint_nothing)
}

@Composable
private fun Deduction.explain(): String {
    val line = when (orientation) {
        LineOrientation.ROW -> stringResource(R.string.hint_line_row, lineIndex + 1)
        LineOrientation.COLUMN -> stringResource(R.string.hint_line_column, lineIndex + 1)
    }
    val runs = if (clue.isEmpty) "0" else clue.runs.joinToString(" ")

    return when (kind) {
        DeductionKind.OVERLAP -> stringResource(R.string.hint_overlap, line, runs)
        DeductionKind.FORCED -> stringResource(R.string.hint_forced, line, runs)
        DeductionKind.LINE_COMPLETE -> stringResource(R.string.hint_line_complete, line, runs)
    }
}
