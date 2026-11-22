package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.CoinSource
import com.clevercorner.relic.domain.model.PassDeadline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The ad-free entitlement and its one daily perk, in the shared save store.
 *
 * A focused adapter in the mould of [InterstitialRepository], so the
 * already-large [SaveRepository] does not grow for a flag and a date.
 *
 * Deliberately knows nothing about *how* the purchase happened: whoever
 * confirmed it (a real store, today a debug simulation) calls [grant], and
 * a store sync that finds the purchase gone calls [revoke]. That is the
 * seam a real billing client plugs into.
 */
class AdFreeRepository(
    private val store: DataStore<GameSaveDto>,
    private val clock: DeviceClock,
) {

    /** Whether the one-time purchase is owned. */
    val owned: Flow<Boolean> = store.data.map { it.adFreeOwned }.distinctUntilChanged()

    /** Whether today's stipend has been claimed, given today's game-day. */
    fun stipendClaimedOn(epochDay: Long): Flow<Boolean> =
        store.data.map { it.patronStipendEpochDay == epochDay }.distinctUntilChanged()

    /**
     * Records the purchase and turns ads off in the same write, so the
     * player lands in an ad-free app on the very frame the dialog closes --
     * never owning the purchase while a banner is still up.
     */
    suspend fun grant() {
        store.updateData { it.copy(adFreeOwned = true, adsEnabled = false) }
    }

    /**
     * The purchase is no longer valid (refund, or a store sync that cannot
     * find it). Ads come back with it. Also what Developer Tools uses to
     * re-test the paywall.
     */
    suspend fun revoke() {
        store.updateData { it.copy(adFreeOwned = false, adsEnabled = true) }
    }

    /**
     * Pays [AdFreePerks.DailyStipendCoins] once per game-day, to an owner only.
     *
     * Checked and written inside one atomic `updateData`, so two fast taps
     * cannot pay twice -- the same guarantee the rewarded-ad cap relies on.
     *
     * @return whether coins were paid.
     */
    suspend fun claimStipend(epochDay: Long): Boolean {
        var paid = false
        store.updateData { save ->
            if (!save.adFreeOwned || save.patronStipendEpochDay == epochDay) return@updateData save
            paid = true
            save.earn(AdFreePerks.DailyStipendCoins, CoinSource.PATRON_STIPEND)
                .copy(patronStipendEpochDay = epochDay)
        }
        return paid
    }

    // ---- Ad-free time, earned by watching rewarded ads ---------------------

    /** The banked ad-free time. Changes only on a grant or an expiry -- time passing writes nothing. */
    val passDeadline: Flow<PassDeadline> = store.data.map { it.passDeadline() }.distinctUntilChanged()

    /**
     * Banks [minutes] of ad-free time on top of whatever is left.
     *
     * Called only from *verified* ad completions, so every minute given is
     * paid for -- see [AdFreePerks.PassMinutesPerAd] for the arithmetic.
     * Refused for an owner (nothing to earn), and clamped to
     * [AdFreePerks.PassStackCapMinutes], the ceiling that keeps the permanent
     * purchase meaningful. The paywall greys what will not fit; this is the
     * check that counts, in the same write as the credit.
     *
     * @return whether any time was added.
     */
    suspend fun grantPassMinutes(minutes: Int): Boolean {
        var granted = false
        store.updateData { save ->
            if (save.adFreeOwned || minutes <= 0) return@updateData save
            val now = clock.read()
            val before = save.passDeadline()
            val after = before.extendedBy(minutes, now)
            granted = after.msLeft(now) > before.msLeft(now)
            save.copy(adFreePassUntilElapsedMs = after.untilElapsedMs, adFreePassBootCount = after.bootCount)
        }
        return granted
    }

    /**
     * Clears the pass once it is no longer good: its time has passed, or it
     * belongs to a boot that is over.
     *
     * Time simply passes, and nothing writes when it does -- so without this
     * the app would go on thinking ads are off until something else touched
     * the save. Writing the zero is what makes the banner come back.
     *
     * @return `true` only on the call that clears it, so "your ad-free time
     *   is up" is said at most once however many times this is asked.
     */
    suspend fun settleExpired(): Boolean {
        var cleared = false
        store.updateData { save ->
            val deadline = save.passDeadline()
            if (!deadline.isStored || deadline.isActive(clock.read())) return@updateData save
            cleared = true
            save.copy(adFreePassUntilElapsedMs = 0, adFreePassBootCount = 0)
        }
        return cleared
    }

    /** Developer Tools only: leaves a short pass, so the time-up prompt can be seen without waiting. */
    suspend fun debugSetPassSeconds(seconds: Int) {
        store.updateData { save ->
            val now = clock.read()
            save.copy(
                adFreePassUntilElapsedMs = now.elapsedMs + seconds * 1000L,
                adFreePassBootCount = now.bootCount,
            )
        }
    }
}
