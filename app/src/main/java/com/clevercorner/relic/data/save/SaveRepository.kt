package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import com.clevercorner.relic.domain.model.CoinEconomy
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

    /** The purse, for every screen that shows a balance or a price. */
    val coins: Flow<Int> = store.data.map { it.coins }

    /** Expeditions the player has bought their way into. */
    val purchasedExpeditionIds: Flow<Set<String>> =
        store.data.map { it.purchasedExpeditions.toSet() }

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
     * Records a solved plot and pays for it. One atomic step, and idempotent.
     *
     * Marking restored, discarding the working board and crediting the purse
     * happen in the same update, so there is no instant where a plot is both
     * restored and still in progress, and none where it is restored but
     * unpaid. Re-completing an already-restored plot is a no-op rather than a
     * second reward — which is exactly what happens when a player finishes,
     * backgrounds the app during the reveal, and returns.
     *
     * Takes the whole [expedition] rather than its id because the completion
     * bonus depends on whether *this* plot is the last one, and only the
     * expedition knows how many there are.
     *
     * @return the coins awarded; zero when the plot was already restored.
     */
    suspend fun completePlot(expedition: Expedition, plotIndex: Int, puzzleId: String): Int {
        var awarded = 0
        store.updateData { save ->
            // Reset per attempt: DataStore may re-run this block, and a
            // reward that accumulated across retries would be a gift.
            awarded = 0
            val current = save.expeditions[expedition.id] ?: ExpeditionSaveDto()
            if (plotIndex in current.restoredPlots) return@updateData save

            val restored = current.restoredPlots + plotIndex
            // Counted in range, for the same reason progress is clamped on
            // read: stale indices from a larger map must not conjure a
            // completion bonus the player never earned.
            val restoredInRange = restored.count { it in 0 until expedition.plotCount }
            awarded = CoinEconomy.plotReward(restoredInRange, expedition.plotCount)

            save.withExpedition(expedition.id) {
                it.copy(restoredPlots = restored, boards = it.boards - puzzleId)
            }.copy(coins = save.coins + awarded)
        }
        return awarded
    }

    /**
     * Opens an expedition early, for coins.
     *
     * Check and debit happen inside one `updateData`, which DataStore
     * serialises — so two taps on the same button cannot both pass the
     * balance check and charge twice. The caller gets a straight answer
     * rather than having to re-read the purse and infer one.
     *
     * @return true if the purchase went through; false if the player could
     *   not afford it, or already owns it.
     */
    suspend fun purchaseExpedition(expeditionId: String, cost: Int): Boolean {
        var purchased = false
        store.updateData { save ->
            purchased = expeditionId !in save.purchasedExpeditions && save.coins >= cost
            if (!purchased) return@updateData save
            save.copy(
                coins = save.coins - cost,
                purchasedExpeditions = save.purchasedExpeditions + expeditionId,
            )
        }
        return purchased
    }

    /**
     * Developer Tools only (`SettingsScreen.kt`, gated behind
     * `BuildConfig.DEBUG`). Tops the purse up so the unlock till can be
     * exercised without restoring twenty patches first.
     *
     * Lives beside [resetProgress] rather than hiding in the UI layer
     * because the save is the only thing allowed to decide what a coin
     * balance is, in debug builds exactly as in release ones.
     */
    suspend fun grantCoins(amount: Int) {
        store.updateData { it.copy(coins = it.coins + amount) }
    }

    /**
     * Developer Tools only (`SettingsScreen.kt`, gated behind
     * `BuildConfig.DEBUG`). Wipes every expedition's progress and the active
     * selection while leaving preferences -- theme, sound, haptics,
     * solid-fill -- untouched. A player's settings are not "progress".
     */
    suspend fun resetProgress() {
        store.updateData {
            it.copy(
                activeExpeditionId = null,
                expeditions = emptyMap(),
                // Coins and purchases are progress too: leaving a full purse
                // behind a wiped catalogue would hand the tester every
                // expedition back on the next tap.
                coins = 0,
                purchasedExpeditions = emptyList(),
            )
        }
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
