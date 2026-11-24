package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.save.SaveRecovery
import com.clevercorner.relic.data.save.SaveRecoveryOutcome
import androidx.compose.ui.res.stringResource

/**
 * Says so, out loud, when the save file could not be read.
 *
 * The app used to handle this by quietly starting the player a new game.
 * That is the worst available option: a player whose hundreds of restored
 * plots have vanished will assume the app ate them (correct) and that
 * nobody noticed (also correct, until now). Telling them costs one dialog
 * and buys the difference between a bug and a betrayal.
 *
 * Mounted once at the root rather than per screen, because the recovery
 * happens during the very first read of the save -- before any particular
 * screen exists -- and the player deserves to be told wherever they land.
 */
@Composable
fun SaveRecoveryNotice(recovery: SaveRecovery) {
    val outcome by recovery.outcome.collectAsStateWithLifecycle()
    val current = outcome ?: return

    val body = when (current) {
        SaveRecoveryOutcome.RESTORED_FROM_MIRROR -> stringResource(R.string.save_recovery_restored_body)
        SaveRecoveryOutcome.RESET -> stringResource(R.string.save_recovery_reset_body)
    }

    RelicDialog(
        title = stringResource(R.string.save_recovery_title),
        tone = DialogTone.DANGER,
        emblem = { tint -> WarningGlyph(tint) },
        onDismiss = recovery::acknowledge,
        body = body,
    ) {
        DialogPrimaryButton(
            label = stringResource(R.string.save_recovery_acknowledge),
            onClick = recovery::acknowledge,
        )
    }
}
