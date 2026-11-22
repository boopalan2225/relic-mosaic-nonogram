package com.clevercorner.relic.domain.model

/**
 * One way to earn ad-free time from rewarded ads: watch [ads] in a row, bank
 * [minutes] in total.
 *
 * Every ad pays [AdFreePerks.PassMinutesPerAd] the moment it completes, and
 * finishing the pack adds [bonusMinutes] on top. So walking away halfway
 * keeps what was earned, and nobody can pick a big pack just to take its
 * per-ad rate and stop after one.
 */
data class AdPack(val ads: Int, val bonusMinutes: Int) {
    val minutes: Int get() = ads * AdFreePerks.PassMinutesPerAd + bonusMinutes
}

/**
 * One reading of the device's **monotonic** clock.
 *
 * [elapsedMs] is `SystemClock.elapsedRealtime()`: milliseconds since the phone
 * booted, counting deep sleep. The player cannot move it -- not by setting the
 * date, not by changing the time zone, not by switching automatic time off --
 * which is the whole reason ad-free time is measured with it and not with the
 * calendar.
 *
 * It restarts from zero on every boot, so a reading on its own cannot be
 * compared with one from before a restart. [bootCount] is what says whether
 * two readings share a boot.
 */
data class ClockReading(val elapsedMs: Long, val bootCount: Int)

/**
 * When banked ad-free time runs out, on the monotonic clock of one boot.
 *
 * Stored rather than ticked: nothing has to run for it to keep passing, so it
 * survives the app being killed or swiped away with no background work at
 * all. It does **not** survive a reboot -- the clock it was measured on is
 * gone -- and that is deliberate. A reboot ends the pass, which closes the one
 * door a monotonic clock leaves open (restart the phone to get a fresh
 * epoch), at the price of a few minutes of ad-free time for a player who
 * restarts their phone mid-pass.
 *
 * [NONE] means no time banked.
 */
data class PassDeadline(val untilElapsedMs: Long = 0, val bootCount: Int = 0) {

    /** Milliseconds of ad-free time left at [now]. Zero when none, expired, or from another boot. */
    fun msLeft(now: ClockReading): Long = when {
        untilElapsedMs <= 0 -> 0L
        // A reading we cannot tie to a boot cannot be trusted either way, so it
        // grants nothing: failing closed here means ads, never free time.
        now.bootCount < 0 || bootCount != now.bootCount -> 0L
        else -> (untilElapsedMs - now.elapsedMs).coerceIn(0L, AdFreePerks.PassStackCapMs)
    }

    fun secondsLeft(now: ClockReading): Int = (msLeft(now) / 1000).toInt()

    fun isActive(now: ClockReading): Boolean = msLeft(now) > 0

    /** Whether anything is stored at all -- even time that is spent or from another boot. */
    val isStored: Boolean get() = untilElapsedMs > 0

    /** Minutes that still fit under the cap. */
    fun roomMinutes(now: ClockReading): Int =
        AdFreePerks.PassStackCapMinutes - ((msLeft(now) + 59_999) / 60_000).toInt()

    /** Whether [pack] would fit under the cap in full. */
    fun canTake(pack: AdPack, now: ClockReading): Boolean = roomMinutes(now) >= pack.minutes

    /**
     * This deadline pushed out by [minutes], never further than the cap.
     *
     * Stacks onto what is left, or starts from [now] when nothing is -- and is
     * always stamped with [now]'s boot, so time granted after a restart is
     * measured on the new clock.
     */
    fun extendedBy(minutes: Int, now: ClockReading): PassDeadline {
        val left = minOf(msLeft(now) + minutes * 60_000L, AdFreePerks.PassStackCapMs)
        return PassDeadline(untilElapsedMs = now.elapsedMs + left, bootCount = now.bootCount)
    }

    companion object {
        val NONE = PassDeadline()
    }
}

/**
 * What the one-time "ad-free" purchase buys, and what it deliberately does not.
 *
 * Like [CoinEconomy], every number lives here so the paywall copy, the
 * refill dialogs and the wallet cannot drift apart.
 *
 * ### The balance rule
 *
 * The purchase removes *friction*, not *the game*. Ads are how a free player
 * pays for hearts, hints and coin top-ups with their time; an ad-free player
 * pays with money once and should never feel they bought a worse deal --
 * but also must not be handed unlimited refills, or hearts stop meaning
 * anything and the free tier looks like a trap by comparison.
 *
 * - **Refills cost a short wait instead of an ad.** A rewarded ad is roughly
 *   15-30 seconds of the player's attention. The waits below sit just under
 *   that, so paying is visibly nicer than watching, without becoming free.
 *   Hints wait less than hearts: a hint is smaller and never blocks the board.
 * - **Coins arrive as a daily stipend instead of ads.** Free players can earn
 *   up to [CoinEconomy.RewardedAdDailyCap] x [CoinEconomy.RewardedAdReward]
 *   coins a day by watching. The stipend is a *third* of that ceiling per
 *   claim: enough that ad-free is not a coin-starved tier, low enough that
 *   nobody needs to buy it for the coins.
 *
 * Nothing here unlocks content, puzzles or expeditions -- that is the line
 * between a fair "remove ads" purchase and a pay-to-win one.
 */
object AdFreePerks {

    /** Store product id of the one-time, non-consumable purchase. */
    const val ProductId = "relic_ad_free"

    /**
     * What the *simulated* store (debug builds) claims to charge. Never shown
     * in a release build: real prices come from Play, per country.
     * Kept small on purpose: the purchase is a thank-you bonus, not the business.
     */
    const val PlaceholderPrice = "$2.99"

    /** The wait an ad-free player sits through to refill hearts, in place of an ad. */
    const val HeartsRefillWaitSeconds = 15

    /** The wait for one more hint. Shorter: a hint never freezes the board. */
    const val HintRefillWaitSeconds = 8

    /** Coins claimable once per game-day. See the balance rule above for why 36. */
    const val DailyStipendCoins = CoinEconomy.RewardedAdReward * 3

    /**
     * Ad-free minutes one rewarded ad is worth on its own.
     *
     * ### Why an ad, not coins
     *
     * Time is paid for in the one currency that pays us back. Coins were
     * tried first and leak: they are earned by *playing*, so a player could
     * fund passes with play alone and be ad-free half the time having watched
     * nothing -- and the price that would stop that is one nobody pays.
     *
     * ### The ceiling every pack is held under
     *
     * An hour of ad-free play costs roughly 50 banner impressions and six
     * between-level videos. In banner-impression units (1 banner, ~10 video,
     * ~25 rewarded) that is ~110 units, so one rewarded ad (~25) pays for
     * ~13.6 minutes of someone playing the whole time. **That is the line: no
     * pack may pay more per ad than that,** so even a player who plays every
     * single minute they were given cannot cost us money.
     *
     * Per ad, the packs pay 10 / 12.5 / 13.3 minutes. Played end to end, that
     * leaves margins of ~27% / ~8% / ~2% -- thin for the big packs on purpose,
     * and wider for everyone else, because the time runs in real time, app
     * open or not, and the idle minutes cost us nothing. (The first version of
     * the biggest pack paid 15 a minute and *lost* ~10% on a player who played
     * all of it; it relied on a guess that most would not.)
     *
     * **Unverified**: the unit values are typical industry ratios, not our
     * AdMob numbers. Re-do this sum with real ones before trusting any of it,
     * and keep the rule even if the numbers move: the ceiling is the
     * ceiling.
     */
    const val PassMinutesPerAd = 10

    /**
     * The packs on offer: 10, 25 and 40 minutes for one, two and three ads.
     * Few and meaningful on purpose -- three buttons are a choice, six are a
     * menu.
     */
    val Packs: List<AdPack> = listOf(
        AdPack(ads = 1, bonusMinutes = 0),
        AdPack(ads = 2, bonusMinutes = 5),
        AdPack(ads = 3, bonusMinutes = 10),
    )

    /**
     * The most pass time that can be banked at once.
     *
     * Without a ceiling a patient player could bank days of ad-free and the
     * permanent purchase would never make sense. Three hours is a long
     * evening, not a lifestyle.
     */
    const val PassStackCapMinutes = 180

    const val PassStackCapMs = PassStackCapMinutes * 60_000L
}
