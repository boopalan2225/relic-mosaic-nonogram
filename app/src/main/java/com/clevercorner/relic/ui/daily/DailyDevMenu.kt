package com.clevercorner.relic.ui.daily

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.ui.puzzle.LIFE_BUDGET
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * **Debug builds only.** The developer's menu for whichever dig is open: one
 * small "DEV" button that sits beside Settings in the header and opens a
 * dialog.
 *
 * - **Jump to**: pick a kind, then any dig of it by number. Digs are
 *   numbered within their kind, so a dig is one tap away and two digs that
 *   share a title can still be told apart (see [DevCatalog]).
 * - **This dig**: Prev / Next within the kind, Random, Replay from a clean
 *   board and -- while previewing -- Today, the way back to the real dig.
 * - **Hearts, Hints, Finish**: put the dig in the state under test (out of
 *   hearts, out of hints, one swipe from won, won) without playing there.
 *
 * Every action is a preview, so none of them touch the saved records, the
 * calendar or the streak. Once a dig is finished the celebration covers the
 * whole screen, header included, so the screen draws this button a second
 * time *over* it -- otherwise Replay would be unreachable in exactly the
 * state it exists for.
 *
 * It is a button in the header rather than a banner because the board is the
 * one part of this screen that has to stay big enough for a finger.
 */
@Composable
internal fun DevMenu(state: DailyDigUiState, viewModel: DailyDigViewModel, modifier: Modifier = Modifier) {
    if (!BuildConfig.DEBUG) return
    if (state.challenge == null) return
    var open by rememberSaveable { mutableStateOf(false) }
    DevButton(onClick = { open = true }, modifier = modifier)
    if (open) DevDialog(state, viewModel, onClose = { open = false })
}

@Composable
private fun DevButton(onClick: () -> Unit, modifier: Modifier) {
    val tone = RelicTheme.colors.mistake
    Box(
        modifier = modifier
            .size(DevButtonSize)
            .clip(CircleShape)
            .background(tone.copy(alpha = 0.14f))
            .border(1.dp, tone.copy(alpha = 0.6f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.daily_dev_label),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tone,
        )
    }
}

@Composable
private fun DevDialog(state: DailyDigUiState, viewModel: DailyDigViewModel, onClose: () -> Unit) {
    val challenge = state.challenge ?: return
    val catalog = viewModel.devCatalog
    // What the picker is browsing: starts on the open dig's own kind and variant.
    var shown by rememberSaveable { mutableStateOf(challenge.kind) }
    var shownVariant by rememberSaveable { mutableStateOf(challenge.devVariant) }
    val filter = DevFilter(shown, shownVariant)
    val own = DevFilter(challenge.kind, challenge.devVariant)
    // Each action closes the menu first: it is a launcher, not a panel.
    fun act(action: () -> Unit): () -> Unit = { onClose(); action() }

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                Text(
                    text = stringResource(
                        R.string.daily_dev_position,
                        listOfNotNull(stringResource(challenge.kind.presentation().label), challenge.devVariant)
                            .joinToString(" \u00B7 "),
                        catalog?.numberOf(challenge, own) ?: 0,
                        catalog?.of(own)?.size ?: 0,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(
                        if (state.devPreview != null) R.string.daily_dev_preview else R.string.daily_dev_live,
                        challenge.id,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = RelicTheme.colors.textSecondary,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (catalog != null) {
                    DevSection(R.string.daily_dev_section_jump) {
                        DevKindChips(catalog.kinds, shown) { kind -> shown = kind; shownVariant = null }
                        val variants = catalog.variantsOf(shown)
                        if (variants.isNotEmpty()) {
                            DevVariantChips(variants, shownVariant) { shownVariant = it }
                        }
                        DevTiles(catalog, filter, currentId = challenge.id) { id -> act { viewModel.devJump(id) }() }
                    }
                }
                DevSection(R.string.daily_dev_section_dig) {
                    DevRow {
                        DevAction(R.string.daily_dev_prev, act { viewModel.devStep(-1, filter) })
                        DevAction(R.string.daily_dev_next, act { viewModel.devStep(1, filter) })
                        DevAction(R.string.daily_dev_random, act { viewModel.devRandom(filter) })
                    }
                    DevRow {
                        DevAction(R.string.daily_dev_reset, act(viewModel::devReset))
                        if (state.devPreview != null) {
                            DevAction(R.string.daily_dev_back_to_today, act(viewModel::openToday))
                        }
                    }
                }
                DevSection(R.string.daily_dev_section_hearts) {
                    DevRow {
                        DevAction(R.string.daily_dev_hearts_full, act { viewModel.devSetHearts(LIFE_BUDGET) })
                        DevAction(R.string.daily_dev_hearts_one, act { viewModel.devSetHearts(1) })
                        DevAction(R.string.daily_dev_hearts_none, act { viewModel.devSetHearts(0) })
                    }
                }
                DevSection(R.string.daily_dev_section_hints) {
                    DevRow {
                        DevAction(R.string.daily_dev_hint_add, act(viewModel::devAddHint))
                        DevAction(R.string.daily_dev_hint_none, act(viewModel::devSpendHints))
                    }
                }
                DevSection(R.string.daily_dev_section_finish) {
                    DevRow {
                        DevAction(R.string.daily_dev_almost, act(viewModel::devAlmostSolve))
                        DevAction(R.string.daily_dev_solve, act(viewModel::devSolve))
                    }
                    if (challenge.kind == ChallengeKind.CORRUPTED_TABLET) {
                        DevRow { DevAction(R.string.daily_dev_reveal_liar, act(viewModel::devRevealLiar)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.daily_dev_close)) } },
    )
}

@Composable
private fun DevSection(@StringRes titleRes: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelMedium,
            color = RelicTheme.colors.textSecondary,
        )
        content()
    }
}

@Composable
private fun DevRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

/** One equal-width button in a [DevRow]. */
@Composable
private fun RowScope.DevAction(@StringRes labelRes: Int, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Wraps rather than scrolls, so every kind -- the selected one included -- is always in view. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DevKindChips(kinds: List<ChallengeKind>, selected: ChallengeKind, onSelect: (ChallengeKind) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        kinds.forEach { kind ->
            FilterChip(
                selected = kind == selected,
                onClick = { onSelect(kind) },
                label = { Text(stringResource(kind.presentation().label), maxLines = 1) },
            )
        }
    }
}

/** The variants of the chosen kind, with an "All" chip to browse the whole kind. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DevVariantChips(variants: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.daily_dev_variant_all), maxLines = 1) },
        )
        variants.forEach { variant ->
            FilterChip(
                selected = variant == selected,
                onClick = { onSelect(variant) },
                label = { Text(variant, maxLines = 1) },
            )
        }
    }
}

/** Every dig in [filter] as a numbered tile; the open one is gold. */
@Composable
private fun DevTiles(catalog: DevCatalog, filter: DevFilter, currentId: String, onPick: (String) -> Unit) {
    val colors = RelicTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        catalog.of(filter).withIndex().toList().chunked(TilesPerRow).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach { (index, challenge) ->
                    val current = challenge.id == currentId
                    Box(
                        modifier = Modifier
                            .size(TileSize)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (current) colors.gold.copy(alpha = 0.25f) else colors.surfaceVariant)
                            .border(1.dp, if (current) colors.gold else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { onPick(challenge.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

/** Same width as the gear it sits beside. */
private val DevButtonSize = 44.dp
private val TileSize = 38.dp
private const val TilesPerRow = 6
