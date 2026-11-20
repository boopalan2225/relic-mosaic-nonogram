package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.DailyRecordDto
import com.clevercorner.relic.data.save.DailySaveRepository
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.theme.RelicTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** One journal line: the stored record plus its painting, if this build still ships it. */
@Immutable
data class JournalEntry(val record: DailyRecordDto, val art: ArtAsset?)

/**
 * Completed digs, newest first. Read-only: a record is never edited or
 * replayed from here, and there is no streak or count to chase (section 13).
 */
class DailyJournalViewModel(content: ContentRepository, dailySaves: DailySaveRepository) : ViewModel() {

    val entries: StateFlow<List<JournalEntry>?> = combine(
        dailySaves.daily,
        flow { emit(content.catalog().expeditions.associate { it.art.id to it.art }) },
    ) { daily, artById ->
        daily.records.map { JournalEntry(it, artById[it.artId]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { DailyJournalViewModel(container.content, container.dailySaves) }
        }
    }
}

@Composable
fun DailyJournalScreen(
    viewModel: DailyJournalViewModel,
    artwork: ArtImageCache,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Column(modifier.fillMaxSize().background(colors.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.daily_journal),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
        }
        val list = entries ?: return@Column
        if (list.isEmpty()) {
            Text(
                text = stringResource(R.string.daily_journal_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(40.dp),
            )
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list, key = { "${it.record.scheduledEpochDay}:${it.record.challengeId}" }) { entry ->
                JournalRow(entry, artwork)
            }
        }
    }
}

@Composable
private fun JournalRow(entry: JournalEntry, artwork: ArtImageCache) {
    val colors = RelicTheme.colors
    val record = entry.record
    Row(
        modifier = Modifier.fillMaxWidth().dailyCard().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val crop = record.crop.takeIf { it.size == 4 }?.let { UvRect(it[0], it[1], it[2], it[3]) }
        if (entry.art != null && crop != null) {
            CompositionThumbnail(artwork, entry.art, crop, record.subject, JournalThumb)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val kind = runCatching { ChallengeKind.valueOf(record.kind) }.getOrNull()
            Text(
                text = listOfNotNull(kind?.label(), record.scheduledEpochDay.asDate()).joinToString(" \u00B7 "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.gold,
            )
            Text(record.title, style = MaterialTheme.typography.titleSmall, color = colors.heroOnSurface)
            Text(record.completionNote, style = MaterialTheme.typography.bodySmall, color = colors.heroOnSurfaceMuted)
        }
    }
}

private fun Long.asDate(): String =
    LocalDate.ofEpochDay(this).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

private val JournalThumb = 72.dp
