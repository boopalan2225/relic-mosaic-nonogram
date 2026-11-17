package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** A board the player has started but not finished. */
data class SavedBoard(val marks: PuzzleMarks, val hintsUsed: Int)

/**
 * Reads and writes progress.
 *
 * Writes go through `DataStore.updateData`, which is atomic and serialised, so
 * "mark the plot restored" cannot half-happen and two completions cannot
 * interleave into a duplicated reward.
 */
class SaveRepository(private val store: DataStore<GameSaveDto>) {

    val themeMode: Flow<ThemeMode> = store.data.map { save ->
        runCatching { ThemeMode.valueOf(save.themeMode) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val activeExpeditionId: Flow<String?> = store.data.map { it.activeExpeditionId }

    /** Accessibility: draw solved cells as flat colour instead of artwork. */
    val solidFillMode: Flow<Boolean> = store.data.map { it.solidFillMode }

    /** A short system click when a cell is marked. */
    val soundEnabled: Flow<Boolean> = store.data.map { it.soundEnabled }

    /** A short haptic tick when a cell is marked. */
    val hapticsEnabled: Flow<Boolean> = store.data.map { it.hapticsEnabled }

    /** The one ad slot in the app. Off hides it everywhere, not per-screen. */
    val adsEnabled: Flow<Boolean> = store.data.map { it.adsEnabled }

    /**
     * Progress for one expedition.
     *
     * `startedPlotIndices` is derived rather than stored: a plot counts as
     * started when its puzzle has saved marks. Storing it separately would
     * create a second source of truth that could disagree with the boards, and
     * the disagreement would show up as a plot badge that lies.
     */
    fun progress(expedition: Expedition): Flow<ExpeditionProgress> = store.data.map { save ->
        save.expeditions[expedition.id].toProgress(expedition)
    }

    /**
     * Progress for every installed expedition, keyed by id.
     *
     * One flow off one store read, rather than the Collection screen
     * subscribing six times and recomposing six times.
     */
    fun allProgress(expeditions: List<Expedition>): Flow<Map<String, ExpeditionProgress>> =
        store.data.map { save ->
            expeditions.associate { it.id to save.expeditions[it.id].toProgress(it) }
        }

    suspend fun board(expeditionId: String, puzzleId: String, boardSize: Int): SavedBoard? {
        val save = store.data.first()
        val dto = save.expeditions[expeditionId]?.boards?.get(puzzleId) ?: return null
        val marks = PuzzleMarks.decode(boardSize, dto.marks) ?: return null
        return SavedBoard(marks, dto.hintsUsed)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.updateData { it.copy(themeMode = mode.name) }
    }

    suspend fun setSolidFillMode(enabled: Boolean) {
        store.updateData { it.copy(solidFillMode = enabled) }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        store.updateData { it.copy(soundEnabled = enabled) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        store.updateData { it.copy(hapticsEnabled = enabled) }
    }

    suspend fun setAdsEnabled(enabled: Boolean) {
        store.updateData { it.copy(adsEnabled = enabled) }
    }

    suspend fun setActiveExpedition(expeditionId: String) {
        store.updateData { it.copy(activeExpeditionId = expeditionId) }
    }

    suspend fun selectPlot(expeditionId: String, plotIndex: Int) {
        store.updateData { save ->
            save.withExpedition(expeditionId) { it.copy(selectedPlot = plotIndex) }
                .copy(activeExpeditionId = expeditionId)
        }
    }

    /** Saves in-progress marks. Called as the player works, so it stays cheap. */
    suspend fun saveBoard(
        expeditionId: String,
        puzzleId: String,
        marks: PuzzleMarks,
        hintsUsed: Int,
    ) {
        store.updateData { save ->
            save.withExpedition(expeditionId) { expedition ->
                expedition.copy(
                    boards = expedition.boards + (puzzleId to BoardSaveDto(marks.encode(), hintsUsed))
                )
            }
        }
    }

    /**
     * Records a solved plot. One atomic step, and idempotent.
     *
     * Marking restored and discarding the working board happen in the same
     * update, so there is no instant where a plot is both restored and still
     * in progress. Re-completing an already-restored plot is a no-op rather
     * than a second reward — which is exactly what happens when a player
     * finishes, backgrounds the app during the reveal, and returns.
     */
    suspend fun completePlot(expeditionId: String, plotIndex: Int, puzzleId: String) {
        store.updateData { save ->
            save.withExpedition(expeditionId) { expedition ->
                if (plotIndex in expedition.restoredPlots) {
                    expedition
                } else {
                    expedition.copy(
                        restoredPlots = expedition.restoredPlots + plotIndex,
                        boards = expedition.boards - puzzleId,
                    )
                }
            }
        }
    }

    /**
     * Developer Tools only (`SettingsScreen.kt`, gated behind
     * `BuildConfig.DEBUG`). Wipes every expedition's progress and the active
     * selection while leaving preferences -- theme, sound, haptics,
     * solid-fill -- untouched. A player's settings are not "progress".
     */
    suspend fun resetProgress() {
        store.updateData { it.copy(activeExpeditionId = null, expeditions = emptyMap()) }
    }
}

private fun GameSaveDto.withExpedition(
    expeditionId: String,
    change: (ExpeditionSaveDto) -> ExpeditionSaveDto,
): GameSaveDto {
    val existing = expeditions[expeditionId] ?: ExpeditionSaveDto()
    return copy(expeditions = expeditions + (expeditionId to change(existing)))
}

private fun ExpeditionSaveDto?.toProgress(expedition: Expedition): ExpeditionProgress {
    if (this == null) return ExpeditionProgress(expeditionId = expedition.id)

    val restored = restoredPlots
        // Clamp to the current map. A save written against a larger map must
        // not produce out-of-range plots after a content update.
        .filter { it in 0 until expedition.plotCount }
        .toSet()

    val started = boards.keys
        .mapNotNull { puzzleId -> expedition.puzzleIds.indexOf(puzzleId).takeIf { it >= 0 } }
        .toSet()

    return ExpeditionProgress(
        expeditionId = expedition.id,
        restoredPlotIndices = restored,
        startedPlotIndices = started - restored,
        selectedPlotIndex = selectedPlot?.takeIf { it in 0 until expedition.plotCount },
    )
}
