package com.clevercorner.relic.ui.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.FrameInset
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.InnerRuleWidth
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.RelicRibbon
import com.clevercorner.relic.ui.common.RibbonHeight
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroAccentGradient
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.innerHighlight
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.update.UpdateBanner
import com.clevercorner.relic.update.UpdateState
import com.clevercorner.relic.update.banner

/**
 * The update banner, wherever a screen wants one.
 *
 * Emits nothing at all when there is nothing to offer -- no empty box, no
 * stray gap in a column that spaces its children -- so a screen can drop this
 * in unconditionally and pay nothing until an update exists. The first time a
 * banner appears it grows in; swapping from the first banner to the second
 * crossfades.
 *
 * [modifier] is applied to the banner only while one is showing, which is why
 * a caller's trailing gap belongs here and not beside the call.
 */
@Composable
fun UpdateBannerSlot(modifier: Modifier = Modifier) {
    val ui = LocalAppUpdates.current
    val kind = ui.state.banner ?: return
    val motion = rememberMotionEnabled()
    // Starts hidden and is told to show, which is what makes it animate in.
    // With motion off it simply starts visible.
    val visible = remember { MutableTransitionState(!motion).apply { targetState = true } }

    AnimatedVisibility(
        visibleState = visible,
        modifier = modifier,
        enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
    ) {
        Crossfade(targetState = kind, label = "updateBanner") { shown ->
            when (shown) {
                UpdateBanner.AVAILABLE -> UpdateAvailableBanner(
                    downloading = ui.state as? UpdateState.Downloading,
                    onUpdate = ui.onUpdate,
                    onLater = { ui.onLater(UpdateBanner.AVAILABLE) },
                )
                UpdateBanner.READY -> UpdateReadyBanner(
                    onRestart = ui.onRestart,
                    onLater = { ui.onLater(UpdateBanner.READY) },
                )
            }
        }
    }
}

/**
 * Banner one: an update exists, or is on its way.
 *
 * Cut from the hero-card material, like Home's own cards, so it reads as part
 * of the app and not as something the store stuck on top. While downloading,
 * the same card carries the progress -- the tessera strip fills, and the
 * button steps aside -- rather than being replaced by a second one.
 *
 * @param downloading the download in progress, or `null` while it is only on offer.
 */
@Composable
internal fun UpdateAvailableBanner(
    downloading: UpdateState.Downloading?,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
) {
    val colors = RelicTheme.colors
    val percent = downloading?.fraction?.let { (it * 100).toInt() }

    UpdateBannerFrame(
        ribbon = stringResource(R.string.update_ribbon_available),
        background = heroSurfaceGradient(),
        onColor = colors.heroOnSurface,
        mutedColor = colors.heroOnSurfaceMuted,
        medallionFill = colors.heroOnSurface.copy(alpha = MedallionWash),
        glyph = { DownloadGlyph(colors.heroOnSurface) },
        title = stringResource(
            if (downloading == null) R.string.update_available_title else R.string.update_downloading_title,
        ),
        body = when {
            downloading == null -> stringResource(R.string.update_available_body)
            percent != null -> stringResource(R.string.update_downloading_body, percent)
            else -> stringResource(R.string.update_downloading_body_unknown)
        },
        strip = {
            TesseraStrip(
                lit = downloading?.fraction ?: 0f,
                litColor = colors.gold,
                unlitColor = colors.heroOnSurface.copy(alpha = UnlitWash),
                glintColor = colors.heroFrameHighlight,
            )
        },
        actions = {
            UpdateLaterButton(stringResource(R.string.update_action_later), colors.heroOnSurface, onLater)
            PrimaryActionPill(
                label = stringResource(
                    if (downloading == null) R.string.update_action_update else R.string.update_action_downloading,
                ),
                onClick = onUpdate,
                modifier = Modifier.weight(1f),
                enabled = downloading == null,
                laurels = false,
                minHeight = ActionHeight,
                fill = PillFill.ACTION,
            )
        },
    )
}

/**
 * Banner two: the update has arrived and only a restart is left.
 *
 * Deliberately a different colour from the first -- the action teal, the
 * app's "go" -- with every tile of the strip gold: the crate is open. The
 * choice it offers is a real one: *Restart* now, or *Play later* and carry on.
 */
@Composable
internal fun UpdateReadyBanner(onRestart: () -> Unit, onLater: () -> Unit) {
    val colors = RelicTheme.colors

    UpdateBannerFrame(
        ribbon = stringResource(R.string.update_ribbon_ready),
        background = heroAccentGradient(),
        onColor = colors.heroCtaOnColor,
        mutedColor = colors.heroCtaOnColor.copy(alpha = MutedOnAccent),
        medallionFill = colors.heroCtaDeep,
        glyph = { RestartGlyph(colors.heroCtaOnColor) },
        title = stringResource(R.string.update_ready_title),
        body = stringResource(R.string.update_ready_body),
        strip = {
            TesseraStrip(
                lit = 1f,
                litColor = colors.heroFrameHighlight,
                unlitColor = colors.heroCtaOnColor.copy(alpha = UnlitWash),
                glintColor = Color.White,
            )
        },
        actions = {
            UpdateLaterButton(stringResource(R.string.update_action_play_later), colors.heroCtaOnColor, onLater)
            PrimaryActionPill(
                label = stringResource(R.string.update_action_restart),
                onClick = onRestart,
                modifier = Modifier.weight(1f),
                laurels = false,
                minHeight = ActionHeight,
                fill = PillFill.CARD,
            )
        },
    )
}

/**
 * What both banners share: a gold-ruled card with a ribbon across its top
 * edge (as Settings' cards have), a medallion, two lines of words, the
 * strip, and a row of actions.
 */
@Composable
private fun UpdateBannerFrame(
    ribbon: String,
    background: Brush,
    onColor: Color,
    mutedColor: Color,
    medallionFill: Color,
    glyph: @Composable () -> Unit,
    title: String,
    body: String,
    strip: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(BannerCorner)

    // Built like Home's expedition card, so the two sit as a pair. The card is
    // pushed down by half a ribbon *here*, on the card, so the ribbon -- which
    // is anchored to the outer box -- hangs half over the top edge. (Putting
    // that padding on the box instead drops the ribbon flat onto the card's
    // edge and leaves the overhang as dead space above it.)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = RibbonHeight / 2)
                .clip(shape)
                .background(background, shape)
                .border(FrameWidth, goldFrame(), shape)
                .padding(FrameInset)
                .border(InnerRuleWidth, innerHighlight(), shape)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = RibbonTopInset,
                    bottom = 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Medallion(fill = medallionFill, content = glyph)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onColor,
                        // Said aloud when the banner arrives or changes, without
                        // the player having to go looking for it.
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(text = body, style = MaterialTheme.typography.bodySmall, color = mutedColor)
                }
            }
            strip()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        RelicRibbon(ribbon)
    }
}

@Composable
private fun Medallion(fill: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(MedallionSize)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(FrameWidth, goldFrame(), CircleShape),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/** The quieter of the two answers. A real touch target, though: it is half the question. */
@Composable
private fun UpdateLaterButton(label: String, color: Color, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = color),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private val BannerCorner = 24.dp

/** The height of both answers. 48dp is the touch-target floor, and the *Later* button already sits on it. */
private val ActionHeight = 48.dp

/**
 * How far down the content starts, measured from the card's inner rule: the
 * half of the ribbon that lies inside the card, plus a breath. The breath
 * is chosen so the gap under the ribbon equals the gap above the bottom
 * edge (8dp padding + the frame inset on either side) -- which is what
 * "evenly organised" means here, and what the old, flush-ribbon layout
 * missed by about 20dp.
 */
private val RibbonTopInset = RibbonHeight / 2 + 8.dp
private val MedallionSize = 48.dp
private const val MedallionWash = 0.10f
private const val UnlitWash = 0.16f
private const val MutedOnAccent = 0.85f
