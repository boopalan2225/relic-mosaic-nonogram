package com.clevercorner.relic.ui.catalog

import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable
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
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.model.unlockedExpeditionIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** One expedition plus its progress, ready to render as a card. */
@Immutable
data class ExpeditionSummary(
    val expedition: Expedition,
    val progress: ExpeditionProgress,
    /**
     * Whether progression or a purchase has opened this expedition up yet,
     * independent of [Expedition.isPlayable].
     *
     * The two are different gates: `isPlayable` means "a puzzle bank is
     * installed", this means "the player may dig here". See
     * [com.clevercorner.relic.domain.model.unlockedExpeditionIds] for the
     * two roads in — finish the one before it, or pay [unlockCost].
     */
    val isUnlocked: Boolean = true,
    /**
     * What opening this one early costs. Zero for the first expedition,
     * which is never locked and therefore never for sale.
     */
    val unlockCost: Int = 0,
) {
    val restored: Int get() = progress.restoredCount
    val total: Int get() = expedition.plotCount
    val isComplete: Boolean get() = progress.isComplete(total)
    val isStarted: Boolean get() = progress.isStarted
    val fraction: Float get() = progress.completionFraction(total)
    val category: ArtCategory get() = expedition.category

    /**
     * Whether this expedition can be bought right now: locked, installed,
     * and priced within the purse. The Museum's cards and the unlock
     * dialog both ask this, so it is answered once.
     */
    fun isAffordable(coins: Int): Boolean =
        !isUnlocked && expedition.isPlayable && coins >= unlockCost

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

@Immutable
data class CatalogUiState(
    val summaries: List<ExpeditionSummary> = emptyList(),
    val activeExpeditionId: String? = null,
    /** The purse, for the Home and Museum coin chips and the unlock dialog. */
    val coins: Int = 0,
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
            ?: summaries.firstOrNull { it.isUnlocked && it.expedition.isPlayable && !it.isComplete }
            ?: summaries.firstOrNull()

    /**
     * The expedition standing between the player and [id] — the one whose
     * completion opens it for nothing.
     *
     * Named rather than merely counted, because "finish Dolphins of the
     * Courtyard first" is an invitation and "locked" is a wall.
     */
    fun predecessorOf(id: String): ExpeditionSummary? =
        summaries.indexOfFirst { it.expedition.id == id }
            .takeIf { it > 0 }
            ?.let { summaries[it - 1] }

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
 * The three saved things a catalogue row is built from, carried together.
 *
 * Exists only so [CatalogViewModel]'s `combine` has a name for its tuple
 * instead of a `Triple` whose `first`/`second`/`third` the reader has to
 * keep straight.
 */
private data class CatalogSnapshot(
    val progressById: Map<String, ExpeditionProgress>,
    val coins: Int,
    val purchasedIds: Set<String>,
)

/**
 * Backs Home, Collection and Museum.
 *
 * All three ask the same question — "what is installed and how far along is
 * it?" — and differ only in how they filter and present the answer. Three
 * ViewModels would have been three copies of the same join.
 */
/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class CatalogViewModel(
    private val content: ContentRepository,
    private val saves: SaveRepository,
    val artwork: ArtImageCache,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    init {
        // First thing this app's "app start" equivalent does: there is no
        // login screen to hang a welcome bonus on, so loading the catalogue
        // -- which every entry point does before showing anything -- stands
        // in for it. Idempotent inside the save, so firing this on every
        // catalogue load (including a config change that recreates this
        // ViewModel) costs nothing once the flag is already set.
        viewModelScope.launch { saves.grantWelcomeBonusIfNeeded() }

        viewModelScope.launch {
            val catalog = runCatching { content.catalog() }.getOrElse { failure ->
                _state.value = CatalogUiState(
                    isLoading = false,
                    error = failure.message ?: "Could not load the collection",
                )
                return@launch
            }

            val expeditions = catalog.expeditions
            // Collected rather than read once: finishing a plot must update
            // the Collection count -- and the purse, and what the purse can
            // afford -- without anyone remembering to refresh them. One
            // combine rather than three collectors, so a card can never
            // render a price against last frame's balance.
            combine(
                saves.allProgress(expeditions),
                saves.coins,
                saves.purchasedExpeditionIds,
                ::CatalogSnapshot,
            ).collectLatest { snapshot ->
                val unlocked = unlockedExpeditionIds(
                    expeditions = expeditions,
                    progressById = snapshot.progressById,
                    purchasedIds = snapshot.purchasedIds,
                )
                _state.value = _state.value.copy(
                    summaries = expeditions.mapIndexed { index, expedition ->
                        ExpeditionSummary(
                            expedition = expedition,
                            progress = snapshot.progressById[expedition.id]
                                ?: ExpeditionProgress(expedition.id),
                            isUnlocked = expedition.id in unlocked,
                            unlockCost = CoinEconomy.unlockCost(index),
                        )
                    },
                    coins = snapshot.coins,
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

    /**
     * Buys the way into a locked expedition.
     *
     * Fire-and-forget on purpose: the purse, the unlock set and every card
     * that reads them all hang off the same save flow, so a successful
     * purchase redraws the Museum by itself. The repository re-checks the
     * balance atomically, so a double tap debits once — this does not need
     * to guard what the store already guarantees.
     */
    fun unlockWithCoins(summary: ExpeditionSummary) {
        viewModelScope.launch {
            saves.purchaseExpedition(summary.expedition.id, summary.unlockCost)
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
