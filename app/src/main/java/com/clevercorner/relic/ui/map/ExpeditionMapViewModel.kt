package com.clevercorner.relic.ui.map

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One entry in the map's category filmstrip. */
data class SiblingExpedition(
    val id: String,
    val title: String,
    val art: ArtAsset,
    /** Whether its puzzle bank is installed. An announced-but-empty one wears a lock. */
    val isPlayable: Boolean,
    /** Whether this is the expedition the map is currently showing. */
    val isCurrent: Boolean,
)

/** What the map screen needs in order to draw. */
data class MapUiState(
    val expedition: Expedition? = null,
    val progress: ExpeditionProgress? = null,
    /** Null while decoding. The map draws buried ground in the meantime. */
    val artwork: ImageBitmap? = null,
    val selectedPlot: PlotCoord? = null,
    /** The whole category, current dig included, for the filmstrip. */
    val siblings: List<SiblingExpedition> = emptyList(),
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

class ExpeditionMapViewModel(
    private val expeditionId: String,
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

    private val _state = MutableStateFlow(MapUiState())
    val state: StateFlow<MapUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val catalog = runCatching { content.catalog() }
            .getOrElse { failure ->
                _state.value = MapUiState(error = failure.message ?: "Could not load expedition")
                return
            }
        val expedition = runCatching { catalog.expedition(expeditionId) }
            .getOrElse { failure ->
                _state.value = MapUiState(error = failure.message ?: "Could not load expedition")
                return
            }

        val progress = saves.progress(expedition).first()
        _state.value = MapUiState(
            expedition = expedition,
            progress = progress,
            selectedPlot = expedition.suggestedNextPlot(progress),
            siblings = catalog.siblingsOf(expeditionId).map { sibling ->
                SiblingExpedition(
                    id = sibling.id,
                    title = sibling.title,
                    art = sibling.art,
                    isPlayable = sibling.isPlayable,
                    isCurrent = sibling.id == expeditionId,
                )
            },
        )

        // Artwork last and separately. The map is interactive the moment the
        // manifest is in; waiting on a 6 MiB decode to show anything at all
        // would make a fast screen feel slow.
        val image = runCatching { artwork.fullArtwork(expedition.art) }.getOrNull()
        _state.value = _state.value.copy(artwork = image)

        saves.setActiveExpedition(expedition.id)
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
     */
    override fun onCleared() {
        artwork.releaseFullArtwork()
    }

    companion object {
        fun factory(container: AppContainer, expeditionId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ExpeditionMapViewModel(
                        expeditionId = expeditionId,
                        content = container.content,
                        saves = container.saves,
                        artwork = container.artwork,
                    )
                }
            }
    }
}
