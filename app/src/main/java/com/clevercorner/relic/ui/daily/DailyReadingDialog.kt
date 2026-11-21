package com.clevercorner.relic.ui.daily

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.ui.common.DialogPrimaryButton
import com.clevercorner.relic.ui.common.DialogSecondaryButton
import com.clevercorner.relic.ui.common.DialogTone
import com.clevercorner.relic.ui.common.RelicDialog
import com.clevercorner.relic.ui.common.WarningGlyph
import com.clevercorner.relic.ui.puzzle.asRowText

/**
 * Twin Ink's picker: the suspect line prints two readings, and the player
 * says which is true. One button per reading, in the order the tablet lists
 * them, so neither is favoured by position beyond what the tablet itself says.
 * A wrong pick costs a heart but restores the truth either way.
 */
@Composable
internal fun ReadingDialog(
    line: LineRef,
    readings: List<LineClue>,
    onPick: (LineClue) -> Unit,
    onDismiss: () -> Unit,
) {
    RelicDialog(
        title = stringResource(R.string.daily_reading_title),
        tone = DialogTone.GOLD,
        emblem = { tint -> WarningGlyph(tint) },
        onDismiss = onDismiss,
        body = stringResource(R.string.daily_reading_body, line.spoken()),
    ) {
        readings.forEach { reading ->
            DialogPrimaryButton(label = reading.asRowText(), onClick = { onPick(reading) })
        }
        DialogSecondaryButton(label = stringResource(R.string.daily_reading_keep), onClick = onDismiss)
    }
}
