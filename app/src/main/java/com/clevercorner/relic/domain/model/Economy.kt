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

    /** Granted once per install, the first time the catalogue loads. */
    const val WelcomeBonus = 50

    /** Granted once, the first time a referral code is redeemed. */
    const val ReferralReward = 50

    /** Granted per completed rewarded-ad view. Spec reference value. */
    const val RewardedAdReward = 12

    /**
     * How many rewarded-ad views pay out per game-day.
     *
     * Not in the reference doc, but section 8 explicitly asks for "any
     * limits or cooldowns on rewarded ads" to be configurable, and an
     * uncapped 12-coins-on-demand would make every other source in this
     * object decorative -- a player who just watches ads back to back
     * would out-earn the whole catalogue in an afternoon. The cap is what
     * keeps ads a *meaningful top-up* rather than the entire economy.
     */
    const val RewardedAdDailyCap = 5

    /**
     * One more hint, bought with coins. One plot's reward: a hint costs
     * about what a plot earns, so a hint-heavy plot nets nothing.
     *
     * Offered to a player on ads **only when no ad can be shown** (offline, no
     * fill, blocked network) -- never beside a working ad. A coin refill beside
     * a ready ad would swap our most valuable impression for coins nobody
     * needs for anything else. With no ad there is no revenue to lose, and the
     * player is not stranded. Paying owners get coins as "skip the wait".
     */
    const val HintRefillCost = 10

    /**
     * Refilling hearts with coins. Same rules as [HintRefillCost]: a fallback
     * when there is no ad, and an owner's way to skip the wait.
     */
    const val HeartsRefillCost = 20

    /** How many consecutive game-days of play earn the streak milestone. */
    const val StreakMilestoneInterval = 30

    /** Paid every [StreakMilestoneInterval]th consecutive day. Spec reference value. */
    const val StreakMilestoneReward = 160

    /**
     * What today's featured plot pays, on top of its ordinary
     * [PlotReward], the first time it is solved today.
     *
     * Spec asks for an 8-15 range where "a flawless escape earns more".
     * This game's nearest equivalent to "flawless" is hints spent: zero
     * hints is the one everyone who raced through is tempted to want
     * rewarded, and the floor stays inside the asked-for range rather
     * than falling out the bottom of it for a heavily-hinted solve.
     */
    fun dailyPuzzleReward(hintsUsed: Int): Int = when {
        hintsUsed <= 0 -> 15
        hintsUsed == 1 -> 12
        hintsUsed == 2 -> 10
        else -> 8
    }

    /** What the second expedition in the catalogue costs to open early. */
    private const val FirstUnlockCost = 280

    /** How much dearer each subsequent expedition is than the one before. */
    private const val UnlockCostStep = 150

    /**
     * The price of opening the expedition at [catalogueIndex] without
     * finishing the one before it.
     *
     * Index 0 is free and always has been -- the first dig is the game's
     * front door, and a front door with a price is a paywall.
     *
     * ### Why 280, stepping by 150
     *
     * Section 5's balancing rule: a direct-unlock price should sit above
     * what the *non-ad* sources in this object can plausibly deliver
     * during the window a player would actually want to skip ahead in,
     * so a rewarded ad is a genuine shortcut rather than a skin on a
     * button nobody needs. Working from every non-ad source configured
     * here -- not ads alone, as section 5 insists:
     *
     * - [WelcomeBonus] (50) and [ReferralReward] (50) each land once,
     *   ever, so they count once against the *first* locked expedition
     *   and are already spent for every one after it.
     * - The daily featured plot pays a generous 13-coin average (using
     *   the top of the range, not the middle, so this estimate is not
     *   quietly flattering itself) for every day the catalogue has been
     *   installed.
     * - The 30-day streak milestone (160) only enters the sum once a
     *   full month of daily play has passed.
     *
     * Ten days of free play before wanting to skip the second expedition
     * is a reasonable window: 50 + 50 + 10×13 = 230. 280 sits above that
     * by exactly four rewarded ads (4×12 = 48) -- reachable in minutes,
     * not required forever, and nowhere close to impossible. Each later
     * tier assumes proportionally more elapsed time (and therefore more
     * accumulated non-ad income, including -- past day 30 -- the streak
     * milestone), so the step is wider than the welcome/referral/ad
     * numbers alone would justify. This is a starting curve, not a
     * verdict: re-run this arithmetic in this comment whenever a reward
     * amount, a price, or the intended pace of play changes, per
     * section 5's own instruction not to set and forget it.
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
 * Every place a coin can come from or go to, for the activity ledger.
 *
 * One enum rather than a free-text `source` field (the reference spec's
 * suggestion): a typo in a string is a silent accounting bug that shows up
 * as "where did 12 coins go", and this way the compiler catches it instead.
 */
enum class CoinSource {
    PLOT_RESTORED,
    EXPEDITION_COMPLETE,
    WELCOME_BONUS,
    DAILY_PUZZLE,
    STREAK_MILESTONE,
    REFERRAL,
    REWARDED_AD,
    /** The ad-free perk: [AdFreePerks.DailyStipendCoins] once per game-day. */
    PATRON_STIPEND,
    /** Skipped the ad: coins for one more hint. */
    HINT_REFILL,
    /** Skipped the ad: coins for a full set of hearts. */
    HEARTS_REFILL,
    EXPEDITION_PURCHASE,
    /** Settings → Developer Tools, debug builds only. Never a real player-facing source. */
    DEBUG_GRANT,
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
