package com.clevercorner.relic.ui.settings

import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.catalog.CatalogUiState
import com.clevercorner.relic.ui.catalog.ExpeditionSummary

/**
 * Every number and story the About page quotes, read once from the live
 * catalogue.
 *
 * Nothing on the About page is typed in twice: add an expedition, or finish
 * one, and the page follows. A pure function of [CatalogUiState] and the day,
 * so it can be checked without a screen.
 */
internal data class AboutFacts(
    val expeditions: Int,
    val plots: Int,
    val worlds: List<WorldStat>,
    val restored: Int,
    val recovered: Int,
    val museumFact: MuseumFact?,
) {
    val restoredFraction: Float get() = if (plots == 0) 0f else restored.toFloat() / plots
}

/** One culture's corner of the collection, and how much of it has been dug. */
internal data class WorldStat(
    val category: ArtCategory,
    val expeditions: Int,
    val restored: Int,
    val plots: Int,
)

/** One true thing about a recovered artwork, as the museum would print it. */
internal data class MuseumFact(val title: String, val lore: String)

/**
 * `null` while there is nothing to quote yet. Worlds keep catalogue order.
 *
 * The museum fact only ever comes from a *recovered* expedition: its lore
 * names the artwork, and an artwork the player has not dug up yet should
 * stay a surprise. Which one is shown turns with [epochDay], so the page
 * has something new to say tomorrow but never flickers while it is open.
 */
internal fun CatalogUiState.toAboutFacts(epochDay: Long): AboutFacts? =
    summaries.takeIf { it.isNotEmpty() }?.let { all ->
        AboutFacts(
            expeditions = all.size,
            plots = totalPuzzles,
            worlds = all.groupBy { it.category.id }.values.map(::worldStat),
            restored = totalRestored,
            recovered = recovered.size,
            museumFact = recovered
                .takeIf { it.isNotEmpty() }
                ?.let { it[(epochDay % it.size).toInt()] }
                ?.let { MuseumFact(title = it.expedition.title, lore = it.expedition.lore) },
        )
    }

private fun worldStat(inWorld: List<ExpeditionSummary>) = WorldStat(
    category = inWorld.first().category,
    expeditions = inWorld.size,
    restored = inWorld.sumOf(ExpeditionSummary::restored),
    plots = inWorld.sumOf(ExpeditionSummary::total),
)
