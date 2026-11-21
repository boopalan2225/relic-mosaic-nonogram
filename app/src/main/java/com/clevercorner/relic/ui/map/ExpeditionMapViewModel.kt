package com.clevercorner.relic.ui.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.model.PlotState
import com.clevercorner.relic.domain.model.plotState
import com.clevercorner.relic.domain.model.suggestedNextPlot
import com.clevercorner.relic.ui.catalog.CatalogStore
import com.clevercorner.relic.ui.catalog.CatalogUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One entry in the map's "where next" shelf. */
@Immutable
data class SiblingExpedition(
    val id: String,
    val title: String,
    val art: ArtAsset,
    /** Whether its puzzle bank is installed. An announced-but-empty one wears a lock. */
    val isPlayable: Boolean,
    /**
     * Whether progression or a purchase has opened it -- see
     * [com.clevercorner.relic.domain.model.unlockedExpeditionIds].
     *
     * Kept apart from [isPlayable] even though the card draws them the
     * same, because they are different facts with different fixes: one
     * wants a content update, the other wants a finished expedition or a
     * handful of coins.
     */
    val isUnlocked: Boolean,
    /** Whether this is the expedition the map is currently showing. */
    val isCurrent: Boolean,
    /** How much of it is restored, 0..1: how far its thumbnail has been dug up. */
    val progress: Float,
) {
    /** Installed *and* opened: the only combination that can be dug. */
    val isOpen: Boolean get() = isPlayable && isUnlocked
}

/** What the map screen needs in order to draw. */
@Immutable
data class MapUiState(
    val expedition: Expedition? = null,
    val progress: ExpeditionProgress? = null,
    /** Null while decoding. The map draws buried ground in the meantime. */
    val artwork: ImageBitmap? = null,
    val selectedPlot: PlotCoord? = null,
    /** A capped shelf of other expeditions, current dig included, for the filmstrip. */
    val shelf: List<SiblingExpedition> = emptyList(),
    /**
     * How many catalogue expeditions did **not** make the shelf. Drives the
     * trailing "more in the Museum" card -- zero means the shelf already
     * shows everything, so that card has nothing to offer and stays hidden.
     */
    val moreInMuseum: Int = 0,
    val error: String? = null,
) {
    val isLoading: Boolean get() = expedition == null && error == null

    val restoredCount: Int get() = progress?.restoredCount ?: 0

    val plotCount: Int get() = expedition?.plotCount ?: 0

    /**
     * Every plot restored.
     *
     * Derived from the counts rather than stored as a flag, so it cannot drift
     * out of step with the plots themselves.
     */
    val isExpeditionComplete: Boolean
        get() = expedition != null && progress != null && progress.isComplete(expedition.plotCount)

    /** Whether the selected plot can actually be dug right now. */
    val canDig: Boolean
        get() {
            val expedition = expedition ?: return false
            val progress = progress ?: return false
            val plot = selectedPlot ?: return false
            if (!expedition.isPlayable) return false
            return expedition.plotState(progress, plot) != PlotState.RESTORED &&
                expedition.plotState(progress, plot) != PlotState.LOCKED
        }
}

/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class ExpeditionMapViewModel(
    private val expeditionId: String,
    private val catalog: CatalogStore,
    private val content: ContentRepository,
    private val saves: SaveRepository,
    /**
     * Public, unlike the other three: the filmstrip decodes its own
     * thumbnails straight from the cache, exactly as the catalogue screens
     * do with [com.clevercorner.relic.ui.catalog.CatalogViewModel.artwork].
     * Funnelling six small bitmaps through UI state would buy nothing but a
     * second copy of the cache's job.
     */
    val artwork: ArtImageCache,
) : ViewModel() {

    /**
     * Built synchronously from the app-wide catalogue whenever it is already
     * joined -- which it is for every visit after app start -- so the map's
     * first frame, drawn *during* the screen transition, is the map itself
     * rather than a spinner that is swapped out mid-slide.
     */
    private val _state = MutableStateFlow(
        catalog.state.value.takeUnless { it.isLoading }?.toMapState() ?: MapUiState()
    )
    val state: StateFlow<MapUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        if (_state.value.isLoading) {
            _state.value = catalog.state.first { !it.isLoading }.toMapState()
        }
        val expedition = _state.value.expedition ?: return

        // The next screen is a puzzle on this map. Parse its solution bank
        // now, while the player is choosing a plot, so opening one costs a
        // cached lookup instead of a JSON parse behind a spinner.
        viewModelScope.launch { runCatching { content.warmBank(expedition.id) } }

        // Artwork last and separately. The map is interactive the moment the
        // catalogue is in; waiting on a 6 MiB decode to show anything at all
        // would make a fast screen feel slow.
        val image = runCatching { artwork.fullArtwork(expedition.art) }.getOrNull()
        _state.value = _state.value.copy(artwork = image)

        saves.setActiveExpedition(expedition.id)
    }

    /**
     * This map's state, from a catalogue that has finished joining.
     *
     * Everything the map shows is already in the catalogue's summaries --
     * the expedition, its progress, and whether each sibling on the shelf is
     * unlocked, decided by the same domain rule the Museum uses. Reading it
     * from there means the shelf and the Museum cannot disagree about a lock.
     */
    private fun CatalogUiState.toMapState(): MapUiState {
        error?.let { return MapUiState(error = it) }
        val current = summaries.firstOrNull { it.expedition.id == expeditionId }
            ?: return MapUiState(error = "No installed expedition '$expeditionId'")
        // The current dig first, then the rest in catalogue order.
        val shelf = (listOf(current) + summaries.filter { it !== current }).take(ShelfLimit)
        return MapUiState(
            expedition = current.expedition,
            progress = current.progress,
            selectedPlot = current.expedition.suggestedNextPlot(current.progress),
            shelf = shelf.map { entry ->
                SiblingExpedition(
                    id = entry.expedition.id,
                    title = entry.expedition.title,
                    art = entry.expedition.art,
                    isPlayable = entry.expedition.isPlayable,
                    isUnlocked = entry.isUnlocked,
                    isCurrent = entry === current,
                    progress = entry.fraction,
                )
            },
            moreInMuseum = (summaries.size - shelf.size).coerceAtLeast(0),
        )
    }

    /**
     * Selecting a plot does not open it. The map keeps the choice visible so a
     * mistap costs nothing -- section 1 promises no forced anything.
     */
    fun selectPlot(plot: PlotCoord) {
        val current = _state.value
        val expedition = current.expedition ?: return
        val progress = current.progress ?: return
        if (expedition.plotState(progress, plot) == PlotState.LOCKED) return

        _state.value = current.copy(selectedPlot = plot)
        viewModelScope.launch {
            saves.selectPlot(expedition.id, expedition.grid.indexOf(plot))
        }
    }

    /** Re-reads progress after a plot is restored elsewhere. */
    fun refreshProgress() {
        val expedition = _state.value.expedition ?: return
        viewModelScope.launch {
            val progress = saves.progress(expedition).first()
            _state.value = _state.value.copy(
                progress = progress,
                selectedPlot = expedition.suggestedNextPlot(progress),
            )
        }
    }

    /**
     * Artwork is the single largest allocation in the app, so it is dropped as
     * soon as the screen holding it goes away rather than waiting for memory
     * pressure to ask nicely.
     *
     * Only *this* map's artwork. Opening a sibling map clears this ViewModel
     * after the sibling has already loaded its own; an unconditional release
     * here used to throw the sibling's artwork away, so its next puzzle
     * decoded the full image all over again.
     */
    override fun onCleared() {
        _state.value.expedition?.let { artwork.releaseFullArtwork(it.art.id) }
    }

    companion object {
        /**
         * How many cards the map's shelf shows before handing off to the
         * Museum -- "a few more", not the whole catalogue. Capped at the
         * current dig plus 2 others (3 total) per product direction: this
         * is a taste, not a browser, and the "More in Museum" card is
         * always there to pick up the rest. See
         * [com.clevercorner.relic.data.content.Catalog.shelfFor].
         */
        private const val ShelfLimit = 3

        fun factory(container: AppContainer, expeditionId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ExpeditionMapViewModel(
                        expeditionId = expeditionId,
                        catalog = container.catalog,
                        content = container.content,
                        saves = container.saves,
                        artwork = container.artwork,
                    )
                }
            }
    }
}
