package com.clevercorner.relic.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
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
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The hint, in words, in a lane of its own above the toolbar.
 *
 * The domain decides *what* follows and why; this only phrases it. Keeping
 * the wording here is what lets `domain/` stay free of Android resources
 * (sequencing rule 2) while still producing a hint that teaches.
 *
 * ### Why there is no button, and why it stopped floating
 *
 * It used to be a row with a "Got it" button on the end. The button cost
 * about 90dp of the card's width, so the explanation wrapped onto a
 * fourth line and the card got taller still. Now the whole card is the
 * dismiss target -- one tap anywhere, a far bigger and more forgiving hit
 * area than the button ever was.
 *
 * Then it was tried as an overlay floating over the foot of the board, to
 * stop the board resizing when a hint appeared. That fixed the resize by
 * **covering the bottom rows of the puzzle it was explaining**, which is
 * a worse bug than the one it replaced: a hint that hides the board is
 * not a hint. It takes layout height again; the board gives up the space
 * and eases into it. See the hint lane in `PuzzleScreen`.
 *
 * It is a live region so a screen reader announces the explanation when it
 * appears, rather than leaving it to be discovered by swiping. It is
 * deliberately **not** on a timer: an explanation that vanishes while you
 * are still reading it is worse than no explanation.
 */
@Composable
fun HintCard(hint: HintResult, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    HintCard(message = hint.explain(), onDismiss = onDismiss, modifier = modifier)
}

/** The same card around any explanation, for boards with their own hint vocabulary. */
@Composable
fun HintCard(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(HintLift, shape)
            .background(heroSurfaceGradient(), shape)
            .border(1.dp, colors.gold, shape)
            .clickable(onClickLabel = stringResource(R.string.hint_dismiss), onClick = onDismiss)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LampGlyph(colors.gold, Modifier.padding(top = 2.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.heroOnSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Enough shadow to read as a card over the board rather than a patch of
 * page that changed colour. The only elevation on this screen.
 */
private val HintLift = 8.dp

@Composable
private fun HintResult.explain(): String = when (this) {
    is HintResult.Explained -> deduction.explain()
    is HintResult.Contradiction ->
        stringResource(R.string.hint_contradiction, cell.y + 1, cell.x + 1)
    HintResult.Nothing -> stringResource(R.string.hint_nothing)
}

@Composable
internal fun Deduction.explain(): String {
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
