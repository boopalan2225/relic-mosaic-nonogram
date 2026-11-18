package com.clevercorner.relic.domain.model

/**
 * Coins: what digging pays, and what skipping ahead costs.
 *
 * Every number in the economy lives here and nowhere else. The moment a
 * reward is written at the call site that grants it, "how much is a plot
 * worth?" becomes a question you answer by grepping, and the Museum's
 * price tag and the purse's credit drift apart by a release or two.
 *
 * Prices are **derived from catalogue position** rather than stored in the
 * manifest, deliberately. A price is a balance decision, not content: it
 * wants to be tuned in one commit, not re-exported through
 * `tools/puzzlegen/generate.py` and shipped as six edited JSON fields that
 * can disagree with each other. If per-expedition pricing ever earns its
 * keep, `unlockCost` becomes the fallback for a manifest field and nothing
 * else in the app has to notice.
 */
object CoinEconomy {

    /** Paid for every restored plot. The steady drip that funds everything. */
    const val PlotReward = 10

    /** Paid once, on the plot that finishes an expedition. */
    const val ExpeditionBonus = 100

    /** What the second expedition in the catalogue costs to open early. */
    private const val FirstUnlockCost = 200

    /** How much dearer each subsequent expedition is than the one before. */
    private const val UnlockCostStep = 100

    /**
     * The price of opening the expedition at [catalogueIndex] without
     * finishing the one before it.
     *
     * Index 0 is free and always has been -- the first dig is the game's
     * front door, and a front door with a price is a paywall.
     *
     * The curve rises so that buying your way through the whole catalogue
     * is always more expensive than playing it, while skipping *one*
     * expedition stays within reach of having finished *one*: a 30-plot
     * expedition pays 400 coins, and the next two cost 200 and 300.
     */
    fun unlockCost(catalogueIndex: Int): Int =
        if (catalogueIndex <= 0) 0 else FirstUnlockCost + (catalogueIndex - 1) * UnlockCostStep

    /**
     * What restoring a plot pays, given how many plots are restored
     * *including* this one.
     *
     * Takes the count rather than a boolean so the caller cannot
     * accidentally pay the completion bonus twice -- it is awarded by the
     * plot that crosses the line, and there is only ever one of those.
     */
    fun plotReward(restoredCount: Int, plotCount: Int): Int =
        PlotReward + if (restoredCount >= plotCount) ExpeditionBonus else 0
}

/**
 * Which expeditions the player may open, by either road.
 *
 * Two ways in, exactly as the design asks:
 *
 * 1. **Earned** -- the first expedition is always open, and finishing one
 *    opens the next in catalogue order.
 * 2. **Bought** -- paying [CoinEconomy.unlockCost] opens one out of turn.
 *
 * Plus one rule that is not a road so much as a promise: anything the
 * player has already *touched* stays open. Old saves predate this gate
 * entirely, and a content reorder could otherwise slide a half-dug
 * expedition behind a lock the player has already walked through. Taking
 * something away is never the right answer to a reshuffled manifest.
 *
 * Derived, never stored -- the same reasoning as [plotState]. A persisted
 * unlock set could disagree with the catalogue it describes; a computed one
 * cannot.
 */
fun unlockedExpeditionIds(
    expeditions: List<Expedition>,
    progressById: Map<String, ExpeditionProgress>,
    purchasedIds: Set<String>,
): Set<String> = expeditions.mapIndexedNotNull { index, expedition ->
    val previous = expeditions.getOrNull(index - 1)
    val previousComplete = previous == null ||
        progressById[previous.id]?.isComplete(previous.plotCount) == true
    val alreadyTouched = progressById[expedition.id]?.isStarted == true
    expedition.id.takeIf { previousComplete || alreadyTouched || it in purchasedIds }
}.toSet()
