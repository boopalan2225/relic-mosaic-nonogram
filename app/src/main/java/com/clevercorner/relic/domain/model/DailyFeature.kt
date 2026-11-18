package com.clevercorner.relic.domain.model

import com.clevercorner.relic.domain.art.PlotCoord
import java.time.LocalDate

/**
 * Today's game-day number, by the device's own clock.
 *
 * Every daily-reward computation in this app -- the featured plot, the
 * streak, the rewarded-ad cap -- goes through this one function rather than
 * each caller writing its own `LocalDate.now().toEpochDay()`. Centralising
 * it is what makes the honesty note true everywhere at once: **this is the
 * device clock, not a server's.** An offline single-save game has no
 * authority to do better than that, and changing the system date changes
 * what day the game thinks it is. A backend-backed game-day service would
 * close this gap; this app does not have one to call.
 */
fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

/**
 * Today's one spotlighted dig: a bonus on top of the ordinary plot reward,
 * for solving a specific plot on the day it is featured.
 *
 * This is deliberately **not** a second puzzle engine. The reference
 * economy's "daily puzzle" is a different kind of content in the source
 * game; this app's equivalent content is a plot in an expedition the
 * player can already reach, so the daily reward rides on the existing
 * dig instead of inventing a parallel one to solve and persist. Building
 * a second board-solving surface to reward 8-15 coins a day would be a
 * lot of new engine for a very small prize.
 *
 * Deterministic and derived, never stored, for the same reason every
 * other unlock fact in this file is: given the same catalogue, the same
 * progress, and the same day, every device picks the same plot without
 * agreeing on it over a network that does not exist here.
 *
 * @param epochDay a day number from `java.time.LocalDate.toEpochDay()`.
 *   Device-clock-based, not server-verified -- see
 *   [com.clevercorner.relic.data.save.SaveRepository.claimDailyReward] for
 *   the honest limitation that follows from having no backend.
 */
fun dailyFeaturedPlot(
    expeditions: List<Expedition>,
    progressById: Map<String, ExpeditionProgress>,
    unlockedIds: Set<String>,
    epochDay: Long,
): Pair<Expedition, PlotCoord>? {
    val candidates = expeditions
        .filter { it.id in unlockedIds && it.isPlayable }
        .flatMap { expedition ->
            val progress = progressById[expedition.id] ?: ExpeditionProgress(expedition.id)
            expedition.grid.allPlots()
                .filter { expedition.plotState(progress, it) == PlotState.AVAILABLE }
                .map { expedition to it }
        }
    if (candidates.isEmpty()) return null

    // A fixed seed per day, not `Random(epochDay)` reseeded per call: the
    // same day must pick the same plot everywhere this runs, including a
    // second call made later today after progress has changed shape.
    val index = (epochDay.mod(candidates.size.toLong())).toInt()
    return candidates[index]
}
