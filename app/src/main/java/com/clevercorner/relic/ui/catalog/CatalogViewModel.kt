package com.clevercorner.relic.ui.catalog

import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import kotlinx.coroutines.flow.StateFlow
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

    /**
     * What Continue should open: whatever was last played *while it still has
     * digging in it*, else the first open expedition that does.
     *
     * A finished expedition never counts as current. The last-played id
     * stays saved after the final plot, so without this check Home kept
     * offering the painting that was already done and the one just unlocked
     * behind it never showed up -- completing an expedition looked like it
     * opened nothing. Only once *everything* open is finished does the last
     * played one (then the first) come back, so Home is never empty.
     */
    val current: ExpeditionSummary?
        get() = summaries.firstOrNull { it.expedition.id == activeExpeditionId && !it.isComplete }
            ?: summaries.firstOrNull { it.isUnlocked && it.expedition.isPlayable && !it.isComplete }
            ?: summaries.firstOrNull { it.expedition.id == activeExpeditionId }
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
     * Installed expeditions grouped by category, in catalogue order. Backs
     * the category-list screen -- a category with nothing installed in it
     * simply does not appear, rather than showing an empty shell for content
     * that was never shipped.
     *
     * Grouped from the summaries themselves rather than from a fixed list of
     * categories, so a shelf the manifest adds later appears with no code
     * change. Keyed by id, and `groupBy` keeps first-appearance order, which
     * is the manifest's own shelf order.
     */
    val byCategory: List<Pair<ArtCategory, List<ExpeditionSummary>>>
        get() = summaries
            .groupBy { it.category.id }
            .values
            .map { items -> items.first().category to items }
}

/**
 * Backs Home, Categories, Museum, Archive, Settings, Exhibit and Complete.
 *
 * A thin view over the app-wide [CatalogStore]: the state is the store's, so
 * a freshly opened screen composes with real data on its first frame instead
 * of a loading placeholder. What remains here is what genuinely belongs to a
 * screen -- its actions, launched in its own scope.
 *
 * `@Stable` rather than `@Immutable`: the *reference* handed to composables
 * never changes for the life of the screen, and every piece of state it
 * exposes is observable. That is the contract `@Stable` describes, and it
 * lets composables taking one as a parameter skip recomposition.
 */
@Stable
class CatalogViewModel(
    store: CatalogStore,
    private val saves: SaveRepository,
    val artwork: ArtImageCache,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    val state: StateFlow<CatalogUiState> = store.state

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
            val bought = saves.purchaseExpedition(summary.expedition.id, summary.unlockCost)
            if (bought) analytics.log(Events.expeditionUnlocked(summary.expedition.id, summary.unlockCost))
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CatalogViewModel(
                    store = container.catalog,
                    saves = container.saves,
                    artwork = container.artwork,
                    analytics = container.telemetry.analytics,
                )
            }
        }
    }
}
