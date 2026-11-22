package com.clevercorner.relic.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * How a dialog feels, which is a different question from what it says.
 *
 * Two tones, not five: the accent is the first thing the eye reads, and a
 * palette of moods would make it a guessing game. [DANGER] is for jeopardy
 * and things that cannot be taken back; [GOLD] is for everything the game
 * is offering you. The *emblem* inside the medallion is what tells one
 * dialog from the next.
 */
enum class DialogTone { DANGER, GOLD }

@Composable
fun dialogAccent(tone: DialogTone): Color = when (tone) {
    DialogTone.DANGER -> RelicTheme.colors.mistake
    DialogTone.GOLD -> RelicTheme.colors.gold
}

/**
 * The gold-ruled panel every Relic dialog is cut from.
 *
 * A framed object rather than a Material `AlertDialog`: every other
 * surface in Relic that asks for a decision is a gold-ruled panel, and a
 * stock dialog would be the one place that looks like the operating
 * system instead of the game. This is just the frame -- reach for
 * [RelicDialog] unless the content really is custom (the unlock till).
 *
 * @param onDismiss `null` for a dialog that must be answered, which also
 *   turns off tap-outside and Back; otherwise called for both.
 */
@Composable
fun RelicDialogFrame(
    onDismiss: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val dismissable = onDismiss != null

    Dialog(
        onDismissRequest = onDismiss ?: {},
        properties = DialogProperties(
            dismissOnBackPress = dismissable,
            dismissOnClickOutside = dismissable,
            // The platform width is a narrow column that forces buttons to
            // wrap; the frame sets its own, capped for tablets.
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(heroSurfaceGradient())
                .border(FrameWidth, goldFrame(), shape)
                .padding(FrameInset)
                .border(InnerRuleWidth, innerHighlight(), shape)
                // Inside the frame, so the gold rule stays put and only the
                // content moves. A no-op until a dialog is taller than the
                // window -- the ad-free offer at a large font size, say --
                // when the alternative is buttons you cannot reach.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * The standard dialog: an emblem, a title, a sentence, then the way out.
 *
 * Anything situational goes in [content] (an ad status line, a ledger);
 * the buttons go in [actions], primary first. The primary button is
 * always the *safe* one -- see [RelicConfirmDialog] for why.
 *
 * @param emblem drawn in the medallion, handed the tone's accent to tint with.
 */
@Composable
fun RelicDialog(
    title: String,
    tone: DialogTone,
    emblem: @Composable (tint: Color) -> Unit,
    onDismiss: (() -> Unit)?,
    body: String? = null,
    content: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit,
) {
    val colors = RelicTheme.colors

    RelicDialogFrame(onDismiss = onDismiss) {
        Medallion(tone, emblem)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.heroOnSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.heroOnSurfaceMuted,
                textAlign = TextAlign.Center,
            )
        }
        content()
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = actions,
        )
    }
}

/**
 * A question with a destructive answer.
 *
 * The *safe* choice is the pill and the destructive one is the quiet text
 * below it, in the danger colour. Backwards from the stock "OK on the
 * right" layout on purpose: the loud button is the one a thumb lands on
 * by reflex, so it should be the one that loses nothing. Dismissing (tap
 * outside, Back) is the safe answer too.
 */
@Composable
fun RelicConfirmDialog(
    title: String,
    body: String,
    tone: DialogTone,
    emblem: @Composable (tint: Color) -> Unit,
    keepLabel: String,
    confirmLabel: String,
    onKeep: () -> Unit,
    onConfirm: () -> Unit,
) {
    RelicDialog(title = title, tone = tone, emblem = emblem, onDismiss = onKeep, body = body) {
        DialogPrimaryButton(label = keepLabel, onClick = onKeep)
        DialogSecondaryButton(
            label = confirmLabel,
            onClick = onConfirm,
            color = RelicTheme.colors.mistake,
        )
    }
}

/** The one loud button. Never pulses: a dialog should not hurry anybody. */
@Composable
fun DialogPrimaryButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    PrimaryActionPill(
        label = label,
        onClick = onClick,
        enabled = enabled,
        pulsing = false,
        laurels = false,
        fill = PillFill.ACTION,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The quiet way out, sized to a thumb. */
@Composable
fun DialogSecondaryButton(
    label: String,
    onClick: () -> Unit,
    color: Color = RelicTheme.colors.heroOnSurfaceMuted,
    enabled: Boolean = true,
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(
            text = label,
            color = if (enabled) color else RelicTheme.colors.heroOnSurfaceMuted.copy(alpha = 0.6f),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * The tinted disc (or capsule, for a wide emblem like a row of hearts)
 * every dialog opens with.
 */
@Composable
private fun Medallion(tone: DialogTone, emblem: @Composable (tint: Color) -> Unit) {
    val accent = dialogAccent(tone)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 68.dp, minHeight = 68.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .border(1.5.dp, accent.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        emblem(accent)
    }
}
