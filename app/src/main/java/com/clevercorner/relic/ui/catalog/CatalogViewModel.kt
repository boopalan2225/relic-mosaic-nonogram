package com.clevercorner.relic.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** One expedition plus its progress, ready to render as a card. */
data class ExpeditionSummary(
    val expedition: Expedition,
    val progress: ExpeditionProgress,
) {
    val restored: Int get() = progress.restoredCount
    val total: Int get() = expedition.plotCount
    val isComplete: Boolean get() = progress.isComplete(total)
    val isStarted: Boolean get() = progress.isStarted
    val fraction: Float get() = progress.completionFraction(total)
    val category: ArtCategory get() = expedition.category

    /**
     * Whether the player has ever looked at this artwork -- started or
     * finished, as opposed to purely announced in the catalogue.
     *
     * Backs the Home screen's "other expeditions" rule: a discovered
     * expedition shows its real thumbnail, because the player has already
     * seen real pixels of it inside the puzzle itself. An undiscovered one
     * shows a common placeholder instead, so there is still something left
     * to find.
     */
    val isDiscovered: Boolean get() = isStarted || isComplete
}

data class CatalogUiState(
    val summaries: List<ExpeditionSummary> = emptyList(),
    val activeExpeditionId: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    /** Finished artworks, which is exactly what the museum exhibits. */
    val recovered: List<ExpeditionSummary> get() = summaries.filter(ExpeditionSummary::isComplete)

    val totalRestored: Int get() = summaries.sumOf(ExpeditionSummary::restored)

    val totalPuzzles: Int get() = summaries.sumOf(ExpeditionSummary::total)

    /** What Continue should open: whatever was last played, else the first. */
    val current: ExpeditionSummary?
        get() = summaries.firstOrNull { it.expedition.id == activeExpeditionId }
            ?: summaries.firstOrNull { it.expedition.isPlayable && !it.isComplete }
            ?: summaries.firstOrNull()

    /**
     * Every installed expedition except [current], in catalogue order.
     *
     * Backs the Home screen's showcase row. Deliberately not filtered by
     * playability -- an unplayable expedition still belongs in the showcase,
     * just with its own "coming soon" treatment, same as everywhere else in
     * the catalogue.
     */
    val others: List<ExpeditionSummary>
        get() = summaries.filterNot { it.expedition.id == current?.expedition?.id }

    /**
     * Installed expeditions grouped by category, in category declaration
     * order. Backs the category-list screen -- a category with nothing
     * installed in it simply does not appear, rather than showing an empty
     * shell for content that was never shipped.
     */
    val byCategory: List<Pair<ArtCategory, List<ExpeditionSummary>>>
        get() = ArtCategory.entries.mapNotNull { category ->
            val items = summaries.filter { it.category == category }
            if (items.isEmpty()) null else category to items
        }
}

/**
 * Backs Home, Collection and Museum.
 *
 * All three ask the same question — "what is installed and how far along is
 * it?" — and differ only in how they filter and present the answer. Three
 * ViewModels would have been three copies of the same join.
 */
class CatalogViewModel(
    private val content: ContentRepository,
    private val saves: SaveRepository,
    val artwork: ArtImageCache,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val catalog = runCatching { content.catalog() }.getOrElse { failure ->
                _state.value = CatalogUiState(
                    isLoading = false,
                    error = failure.message ?: "Could not load the collection",
                )
                return@launch
            }

            val expeditions = catalog.expeditions
            // Collected rather than read once: finishing a plot must update the
            // Collection count without anyone remembering to refresh it.
            saves.allProgress(expeditions).collectLatest { progressById ->
                _state.value = _state.value.copy(
                    summaries = expeditions.map { expedition ->
                        ExpeditionSummary(
                            expedition = expedition,
                            progress = progressById[expedition.id]
                                ?: ExpeditionProgress(expedition.id),
                        )
                    },
                    isLoading = false,
                )
            }
        }

        viewModelScope.launch {
            saves.activeExpeditionId.collectLatest { id ->
                _state.value = _state.value.copy(activeExpeditionId = id)
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CatalogViewModel(
                    content = container.content,
                    saves = container.saves,
                    artwork = container.artwork,
                )
            }
        }
    }
}
