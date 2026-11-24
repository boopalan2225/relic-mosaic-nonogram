package com.clevercorner.relic.analytics

/**
 * One analytics event: a name and its parameters.
 *
 * Every sink (Logcat, Firebase, Crashlytics breadcrumbs) receives this same
 * value, so event names and parameter keys are spelled exactly once -- in
 * [Events] below -- instead of once per backend.
 */
data class AnalyticsEvent(
    val name: String,
    val params: Map<String, Any> = emptyMap(),
)

/** Whether the player is on an expedition plot or today's Daily Dig. */
enum class PlayMode(val reportingName: String) {
    EXPEDITION("expedition"),
    DAILY("daily"),
}

/** Which ad an event is about: a rewarded offer, or the between-levels break. */
enum class AdPlacement(val reportingName: String) {
    LIVES_REFILL("lives_refill"),
    HINT_REFILL("hint_refill"),
    COINS("coins"),
    AD_FREE_PASS("ad_free_pass"),
    LEVEL_BREAK("level_break"),
    CELEBRATION_BONUS("celebration_bonus"),
}

/** Parameter keys. Firebase truncates at 40 characters; these stay well short. */
object Params {
    const val SCREEN_NAME = "screen_name"
    const val SCREEN_CLASS = "screen_class"
    const val EXPEDITION_ID = "expedition_id"
    const val PLOT_INDEX = "plot_index"
    const val PUZZLE_ID = "puzzle_id"
    const val CHALLENGE_KIND = "challenge_kind"
    const val MODE = "mode"
    const val RESUMED = "resumed"
    const val ELAPSED_SEC = "elapsed_sec"
    const val PROGRESS_PCT = "progress_pct"
    const val MISTAKES = "mistakes"
    const val HEARTS_LEFT = "hearts_left"
    const val HINTS_USED = "hints_used"
    const val HINTS_LEFT = "hints_left"
    const val CLEAN_WIN = "clean_win"
    const val DAILY_FEATURED = "daily_featured"
    const val PLACEMENT = "placement"
    const val ORIGIN = "origin"
    const val SOURCE = "source"
    const val AMOUNT = "amount"
    const val ERROR_CODE = "error_code"
    const val REASON = "reason"
    const val PRICE = "price"
    const val SETTING = "setting"
    const val VALUE = "value"
    const val RESULT = "result"
    const val WINS = "wins"
    const val WIN_STREAK = "win_streak"

    // Firebase's own ad revenue vocabulary. The names are not ours to
    // choose: these exact keys are what the built-in reporting reads.
    const val AD_PLATFORM = "ad_platform"
    const val AD_FORMAT = "ad_format"
    const val CURRENCY = "currency"
    const val PRECISION = "precision"
}

/**
 * The complete event catalogue.
 *
 * Adding an event means adding exactly one factory here; no sink changes,
 * which is the whole point of routing everything through [AnalyticsEvent].
 *
 * Grouped by the question each group answers, because that is how the
 * Firebase console gets read:
 *
 *  - **Where do players go?**            [screenView]
 *  - **Do they finish what they start?** [puzzleStart] .. [puzzleAbandon]
 *  - **Where do they struggle?**         [puzzleMistake], [puzzleOutOfLives], [puzzleRestart]
 *  - **What do they use?**               hints, ads, settings, unlocks
 *  - **Is the review prompt working?**   [reviewPromptRequested] ..
 *
 * Every play event takes `run`: the parameters that say *which* puzzle and
 * *which* mode, built once by [PlayRun] so no factory re-spells them.
 */
object Events {

    // ---- Where do players go? -------------------------------------------

    /** Firebase's own event name, so its built-in Engagement reports light up. */
    fun screenView(name: String, expeditionId: String?) = AnalyticsEvent(
        "screen_view",
        buildMap {
            put(Params.SCREEN_NAME, name)
            // Firebase otherwise files every screen under the one Activity.
            put(Params.SCREEN_CLASS, name)
            expeditionId?.let { put(Params.EXPEDITION_ID, it) }
        },
    )

    // ---- Do they finish what they start? --------------------------------

    fun puzzleStart(run: Map<String, Any>, resumed: Boolean, progressPct: Int) =
        AnalyticsEvent(
            "puzzle_start",
            run + mapOf(
                Params.RESUMED to resumed,
                Params.PROGRESS_PCT to progressPct,
            ),
        )

    fun puzzleComplete(
        run: Map<String, Any>,
        elapsedSec: Long,
        mistakes: Int,
        heartsLeft: Int,
        hintsUsed: Int,
        cleanWin: Boolean,
    ) = AnalyticsEvent(
        "puzzle_complete",
        run + mapOf(
            Params.ELAPSED_SEC to elapsedSec,
            Params.MISTAKES to mistakes,
            Params.HEARTS_LEFT to heartsLeft,
            Params.HINTS_USED to hintsUsed,
            Params.CLEAN_WIN to cleanWin,
        ),
    )

    /** Left before finishing. The other half of the completion funnel. */
    fun puzzleAbandon(
        run: Map<String, Any>,
        elapsedSec: Long,
        progressPct: Int,
        mistakes: Int,
        hintsUsed: Int,
        struggled: Boolean,
    ) = AnalyticsEvent(
        "puzzle_abandon",
        run + mapOf(
            Params.ELAPSED_SEC to elapsedSec,
            Params.PROGRESS_PCT to progressPct,
            Params.MISTAKES to mistakes,
            Params.HINTS_USED to hintsUsed,
            Params.REASON to if (struggled) "after_struggle" else "left",
        ),
    )

    // ---- Where do they struggle? ----------------------------------------

    fun puzzleMistake(run: Map<String, Any>, heartsLeft: Int) = AnalyticsEvent(
        "puzzle_mistake",
        run + mapOf(Params.HEARTS_LEFT to heartsLeft),
    )

    fun puzzleOutOfLives(run: Map<String, Any>, elapsedSec: Long, progressPct: Int) =
        AnalyticsEvent(
            "puzzle_out_of_lives",
            run + mapOf(
                Params.ELAPSED_SEC to elapsedSec,
                Params.PROGRESS_PCT to progressPct,
            ),
        )

    fun puzzleRestart(run: Map<String, Any>, progressPct: Int) = AnalyticsEvent(
        "puzzle_restart",
        run + mapOf(Params.PROGRESS_PCT to progressPct),
    )

    // ---- What do they use? ----------------------------------------------

    fun hintUsed(run: Map<String, Any>, hintsLeft: Int) = AnalyticsEvent(
        "hint_used",
        run + mapOf(Params.HINTS_LEFT to hintsLeft),
    )

    /** Hearts came back -- by ad, or free with ads off. Pairs with [puzzleOutOfLives]. */
    fun livesRefilled(run: Map<String, Any>) = AnalyticsEvent("lives_refilled", run)

    fun hintGranted(run: Map<String, Any>) = AnalyticsEvent("hint_granted", run)

    /** A refill dialog opened: out of hearts, or out of hints. Ads on or off. */
    fun refillPromptShown(placement: AdPlacement) =
        AnalyticsEvent("refill_prompt_shown", mapOf(Params.PLACEMENT to placement.reportingName))

    fun adShown(placement: AdPlacement) =
        AnalyticsEvent("ad_shown", mapOf(Params.PLACEMENT to placement.reportingName))

    fun adRewardEarned(placement: AdPlacement) =
        AnalyticsEvent("ad_reward_earned", mapOf(Params.PLACEMENT to placement.reportingName))

    fun adLoadFailed(errorCode: Int, reason: String) =
        AnalyticsEvent("ad_load_failed", mapOf(Params.ERROR_CODE to errorCode, Params.REASON to reason))

    fun adShowFailed(errorCode: Int) =
        AnalyticsEvent("ad_show_failed", mapOf(Params.ERROR_CODE to errorCode))

    /**
     * What one impression was actually worth.
     *
     * Named `ad_impression` and parameterised Firebase's way on purpose:
     * that exact name and `value`/`currency` pair is what feeds the built-in
     * ad revenue reporting, and from there ARPDAU and LTV. Without it the
     * AdMob dashboard knows the number and the app never does, which means
     * no way to tell a profitable cohort from an expensive one.
     *
     * [valueMicros] is millionths of a unit of [currency]; Firebase wants
     * the unit, so it is divided here rather than at three call sites.
     * [precision] is AdMob's own estimate of how exact the figure is
     * (0 unknown, 1 estimated, 2 publisher-provided, 3 precise).
     */
    fun adRevenue(format: String, valueMicros: Long, currency: String, precision: Int) =
        AnalyticsEvent(
            "ad_impression",
            mapOf(
                Params.AD_PLATFORM to "admob",
                Params.AD_FORMAT to format,
                Params.VALUE to valueMicros / 1_000_000.0,
                Params.CURRENCY to currency,
                Params.PRECISION to precision,
            ),
        )

    fun expeditionUnlocked(expeditionId: String, price: Int) = AnalyticsEvent(
        "expedition_unlocked",
        mapOf(Params.EXPEDITION_ID to expeditionId, Params.PRICE to price),
    )

    fun expeditionComplete(expeditionId: String) =
        AnalyticsEvent("expedition_complete", mapOf(Params.EXPEDITION_ID to expeditionId))

    fun referralRedeemed(result: String) =
        AnalyticsEvent("referral_redeemed", mapOf(Params.RESULT to result))

    fun settingChanged(setting: String, value: Any) =
        AnalyticsEvent("setting_changed", mapOf(Params.SETTING to setting, Params.VALUE to value))

    // ---- Is the ad-free offer working? ----------------------------------

    /** The paywall opened. [origin] is where from: `settings`, or an [AdPlacement] name. */
    fun adFreePaywallShown(origin: String) =
        AnalyticsEvent("adfree_paywall_shown", mapOf(Params.ORIGIN to origin))

    /** A purchase attempt ended: `purchased`, `cancelled` or `unavailable`. */
    fun adFreePurchaseResult(origin: String, result: String) = AnalyticsEvent(
        "adfree_purchase_result",
        mapOf(Params.ORIGIN to origin, Params.RESULT to result),
    )

    /**
     * A rewarded ad was watched for ad-free time. [origin] is where the offer
     * was opened and [minutes] what that ad banked, a pack's bonus included on
     * its last ad -- so which pack sizes players choose can be read straight off.
     */
    fun adFreePassEarned(origin: String, minutes: Int) =
        AnalyticsEvent("adfree_pass_earned", mapOf(Params.ORIGIN to origin, Params.AMOUNT to minutes))

    /** Banked ad-free time ran out. The moment the permanent offer is shown. */
    fun adFreePassExpired() = AnalyticsEvent("adfree_pass_expired")

    /**
     * Coins left the purse on a refill. Per [source] and [amount], so the
     * prices in `CoinEconomy` can be tuned from what players actually choose.
     */
    fun coinsSpent(source: String, amount: Int) = AnalyticsEvent(
        "coins_spent",
        mapOf(Params.SOURCE to source, Params.AMOUNT to amount),
    )

    // ---- Is the review prompt working? ----------------------------------

    fun reviewPromptRequested(wins: Int, winStreak: Int) = AnalyticsEvent(
        "review_prompt_requested",
        mapOf(Params.WINS to wins, Params.WIN_STREAK to winStreak),
    )

    fun reviewPromptLaunched() = AnalyticsEvent("review_prompt_launched")

    fun reviewPromptFailed() = AnalyticsEvent("review_prompt_failed")
}
