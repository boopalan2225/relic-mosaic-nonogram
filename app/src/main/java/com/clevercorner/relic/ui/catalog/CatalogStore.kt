package com.clevercorner.relic.ui.catalog

import com.clevercorner.relic.data.content.Catalog
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.model.unlockedExpeditionIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * The catalogue and the player's standing in it: one join for the whole app,
 * kept hot for the life of the process.
 *
 * ### Why this is app-scoped and not per-screen
 *
 * Home, Museum, Categories, Archive, Settings, Exhibit and Complete all ask
 * the same question: what is installed, and how far along is it? Each used to
 * build its own `CatalogViewModel`, scoped to its back-stack entry, and each
 * started at `isLoading = true` and re-ran the whole join. The *data* was
 * cached; the *state* was not. So every landing on one of those screens drew
 * at least one loading frame -- a spinner, a zero coin balance, a `0 / 0`
 * progress card -- *during* the screen transition, then swapped in the real
 * thing a frame or two later.
 *
 * Here the join runs once, eagerly, from app start. [state] is a `StateFlow`,
 * and `collectAsStateWithLifecycle()` on a `StateFlow` starts from its current
 * `.value`, so every screen after the first composes with real data on its
 * very first frame.
 *
 * ### Cost
 *
 * A few kilobytes of summaries. The catalogue itself and the save store were
 * already process-scoped; this keeps one derived view of them alongside.
 * `distinctUntilChanged` means a board save that changes neither progress nor
 * the purse does not push a new state to anyone.
 */
class CatalogStore(
    content: ContentRepository,
    saves: SaveRepository,
    scope: CoroutineScope,
) {
    val state: StateFlow<CatalogUiState> = flow {
        val catalog = content.catalog()
        emitAll(
            combine(
                saves.allProgress(catalog.expeditions),
                saves.coins,
                saves.purchasedExpeditionIds,
                saves.activeExpeditionId,
            ) { progressById, coins, purchasedIds, activeId ->
                catalogState(catalog, progressById, coins, purchasedIds, activeId)
            }
        )
    }
        .catch { failure ->
            emit(
                CatalogUiState(
                    isLoading = false,
                    error = failure.message ?: "Could not load the collection",
                )
            )
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, CatalogUiState())
}

private fun catalogState(
    catalog: Catalog,
    progressById: Map<String, ExpeditionProgress>,
    coins: Int,
    purchasedIds: Set<String>,
    activeExpeditionId: String?,
): CatalogUiState {
    val expeditions = catalog.expeditions
    val unlocked = unlockedExpeditionIds(
        expeditions = expeditions,
        progressById = progressById,
        purchasedIds = purchasedIds,
    )
    return CatalogUiState(
        summaries = expeditions.mapIndexed { index, expedition ->
            ExpeditionSummary(
                expedition = expedition,
                progress = progressById[expedition.id] ?: ExpeditionProgress(expedition.id),
                isUnlocked = expedition.id in unlocked,
                unlockCost = CoinEconomy.unlockCost(index),
            )
        },
        activeExpeditionId = activeExpeditionId,
        coins = coins,
        isLoading = false,
    )
}
