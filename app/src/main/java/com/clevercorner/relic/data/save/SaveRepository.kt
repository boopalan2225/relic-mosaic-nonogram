package com.clevercorner.relic.data.save

import androidx.datastore.core.DataStore
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.domain.model.CoinSource
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/** A board the player has started but not finished. */
data class SavedBoard(val marks: PuzzleMarks, val hintsUsed: Int)

/** How a referral code redemption went. */
enum class ReferralResult { SUCCESS, SELF_REFERRAL, ALREADY_REDEEMED, INVALID_CODE }

/** How a rewarded-ad credit went. */
sealed interface AdRewardResult {
    data class Granted(val amount: Int) : AdRewardResult
    data object DailyCapReached : AdRewardResult
}

/** What claiming today's featured plot paid, broken down for the celebration UI. */
data class DailyClaimResult(
    val puzzleCoins: Int,
    val streakCoins: Int,
    val newStreakCount: Int,
) {
    val total: Int get() = puzzleCoins + streakCoins
}

/**
 * Reads and writes progress.
 *
 * Writes go through `DataStore.updateData`, which is atomic and serialised, so
 * "mark the plot restored" cannot half-happen and two completions cannot
 * interleave into a duplicated reward.
 */
class SaveRepository(
    private val store: DataStore<GameSaveDto>,
    private val clock: DeviceClock,
) {

    /** Every UI-facing preference, emitted only when one of them changes. */
    val preferences: Flow<Preferences> = store.data.map { it.toPreferences(clock.read()) }.distinctUntilChanged()

    val activeExpeditionId: Flow<String?> = store.data.map { it.activeExpeditionId }

    /** Accessibility: draw solved cells as flat colour instead of artwork. */
    val solidFillMode: Flow<Boolean> = store.data.map { it.solidFillMode }

    /** A short system click when a cell is marked. */
    val soundEnabled: Flow<Boolean> = store.data.map { it.soundEnabled }

    /** A short haptic tick when a cell is marked. */
    val hapticsEnabled: Flow<Boolean> = store.data.map { it.hapticsEnabled }

    /** The purse, for every screen that shows a balance or a price. */
    val coins: Flow<Int> = store.data.map { it.coins }

    /** Every coin ever earned. For the wallet's "lifetime earned" line. */
    val lifetimeCoinsEarned: Flow<Int> = store.data.map { it.lifetimeCoinsEarned }

    /** Every coin ever spent. For the wallet's "lifetime spent" line. */
    val lifetimeCoinsSpent: Flow<Int> = store.data.map { it.lifetimeCoinsSpent }

    /** Newest-first recent activity, for the wallet's ledger list. */
    val recentTransactions: Flow<List<TransactionDto>> = store.data.map { it.recentTransactions }

    /** Consecutive game-days the daily reward has been claimed. */
    val dailyStreakCount: Flow<Int> = store.data.map { it.dailyStreakCount }

    /** The last game-day a daily reward was claimed, or -1 if never. */
    val dailyStreakLastEpochDay: Flow<Long> = store.data.map { it.dailyStreakLastEpochDay }

    /** Whether this install has already redeemed a referral code. */
    val referralRedeemed: Flow<Boolean> = store.data.map { it.referralRedeemed }

    /** How many of today's rewarded-ad credits are left, given the daily cap. */
    fun adRewardsRemainingToday(epochDay: Long): Flow<Int> = store.data.map { save ->
        val usedToday = if (save.adRewardsEpochDay == epochDay) save.adRewardsToday else 0
        (CoinEconomy.RewardedAdDailyCap - usedToday).coerceAtLeast(0)
    }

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

    /** The player's wish about ads. Has no effect without the ad-free purchase; see [toPreferences]. */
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
            val finishing = restoredInRange >= expedition.plotCount
            awarded = CoinEconomy.plotReward(restoredInRange, expedition.plotCount)

            var next = save.withExpedition(expedition.id) {
                it.copy(restoredPlots = restored, boards = it.boards - puzzleId)
            }
            // Two ledger lines, not one "plot + maybe bonus" lump sum: the
            // activity list should be able to say "that one was the finishing
            // bonus" rather than leaving the player to do the arithmetic.
            next = next.earn(CoinEconomy.PlotReward, CoinSource.PLOT_RESTORED)
            if (finishing) next = next.earn(CoinEconomy.ExpeditionBonus, CoinSource.EXPEDITION_COMPLETE)
            next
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
            save.spend(cost, CoinSource.EXPEDITION_PURCHASE)
                .copy(purchasedExpeditions = save.purchasedExpeditions + expeditionId)
        }
        return purchased
    }

    /**
     * Grants [CoinEconomy.WelcomeBonus], once per install.
     *
     * Called from [com.clevercorner.relic.ui.catalog.CatalogViewModel] on
     * its first load rather than from a dedicated "first run" hook -- the
     * catalogue loading *is* first run, for an app with no login screen to
     * hang the concept on, and the idempotency guard inside this
     * `updateData` makes calling it again on every subsequent load free.
     *
     * @return the amount granted, or 0 if this install already has it.
     */
    suspend fun grantWelcomeBonusIfNeeded(): Int {
        var granted = 0
        store.updateData { save ->
            granted = 0
            if (save.welcomeBonusGranted) return@updateData save
            granted = CoinEconomy.WelcomeBonus
            save.earn(granted, CoinSource.WELCOME_BONUS).copy(welcomeBonusGranted = true)
        }
        return granted
    }

    /**
     * This install's shareable code, generating one the first time it is
     * asked for.
     *
     * Deliberately not a server-issued code: there is no account system to
     * issue one from, so this is eight characters of local randomness.
     * Good enough to make a "here's my code" share button honest about
     * what it is; see [redeemReferralCode] for what it cannot promise.
     */
    suspend fun ensureReferralCode(): String {
        val existing = store.data.first().referralCode
        if (existing.isNotBlank()) return existing

        var code = existing
        store.updateData { save ->
            if (save.referralCode.isNotBlank()) {
                code = save.referralCode
                return@updateData save
            }
            code = UUID.randomUUID().toString().take(REFERRAL_CODE_LENGTH).uppercase()
            save.copy(referralCode = code)
        }
        return code
    }

    /**
     * Redeems someone else's referral code for [CoinEconomy.ReferralReward],
     * once per install.
     *
     * **Honesty note, because the reference spec's "validate the code"
     * requirement implies a server this app does not have:** this can only
     * check the two things a single offline device is actually in a
     * position to check -- that the code is not blank, and that it is not
     * the player's own. It cannot confirm the code was ever issued to a
     * real other player, or that it has not already been redeemed by a
     * hundred other installs; that needs a backend to arbitrate, which is
     * exactly the "server is the source of truth" requirement this whole
     * app does not meet. Shipping this as if it were fraud-proof would be
     * a worse outcome than not shipping it, so it is not claimed to be.
     */
    suspend fun redeemReferralCode(code: String, ownCode: String): ReferralResult {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return ReferralResult.INVALID_CODE
        if (trimmed.equals(ownCode, ignoreCase = true)) return ReferralResult.SELF_REFERRAL

        var result = ReferralResult.ALREADY_REDEEMED
        store.updateData { save ->
            if (save.referralRedeemed) {
                result = ReferralResult.ALREADY_REDEEMED
                return@updateData save
            }
            result = ReferralResult.SUCCESS
            save.earn(CoinEconomy.ReferralReward, CoinSource.REFERRAL).copy(referralRedeemed = true)
        }
        return result
    }

    /**
     * Claims today's featured-plot bonus and advances the streak.
     *
     * One claim per game-day: a second call on the same [epochDay] is a
     * no-op that returns null, the same idempotency shape as
     * [completePlot]. The streak continues only on a claim the very next
     * day; any larger gap -- including one -- restarts it at 1, because a
     * streak that forgives missed days is not measuring what it says it is
     * measuring.
     *
     * @param epochDay `LocalDate.now().toEpochDay()` from the caller. See
     *   the class-level honesty note: this is the device clock, not a
     *   server's, so changing the system date changes the streak. An
     *   offline single-player game has no authority to do better than that.
     */
    suspend fun claimDailyReward(hintsUsed: Int, epochDay: Long): DailyClaimResult? {
        var result: DailyClaimResult? = null
        store.updateData { save ->
            result = null
            if (save.dailyStreakLastEpochDay == epochDay) return@updateData save

            val continuing = save.dailyStreakLastEpochDay == epochDay - 1
            val newStreak = if (continuing) save.dailyStreakCount + 1 else 1
            val puzzleCoins = CoinEconomy.dailyPuzzleReward(hintsUsed)
            val milestoneHit = newStreak % CoinEconomy.StreakMilestoneInterval == 0
            val streakCoins = if (milestoneHit) CoinEconomy.StreakMilestoneReward else 0

            result = DailyClaimResult(puzzleCoins, streakCoins, newStreak)

            var next = save.copy(dailyStreakCount = newStreak, dailyStreakLastEpochDay = epochDay)
            next = next.earn(puzzleCoins, CoinSource.DAILY_PUZZLE)
            if (milestoneHit) next = next.earn(streakCoins, CoinSource.STREAK_MILESTONE)
            next
        }
        return result
    }

    /**
     * Credits [CoinEconomy.RewardedAdReward] for one verified ad completion,
     * subject to [CoinEconomy.RewardedAdDailyCap].
     *
     * The caller -- [com.clevercorner.relic.ui.common.RewardedAdController]
     * -- only calls this from the SDK's own "user earned reward" callback,
     * never from a tap or a dismiss, so "verified" here means what the
     * reference spec means by it: the ad provider said the view completed,
     * not that the player asked to be paid.
     *
     * @param epochDay today, so the cap resets when the day turns over.
     */
    suspend fun grantAdReward(epochDay: Long): AdRewardResult {
        var result: AdRewardResult = AdRewardResult.DailyCapReached
        store.updateData { save ->
            val usedToday = if (save.adRewardsEpochDay == epochDay) save.adRewardsToday else 0
            if (usedToday >= CoinEconomy.RewardedAdDailyCap) {
                result = AdRewardResult.DailyCapReached
                return@updateData save
            }
            result = AdRewardResult.Granted(CoinEconomy.RewardedAdReward)
            save.earn(CoinEconomy.RewardedAdReward, CoinSource.REWARDED_AD)
                .copy(adRewardsToday = usedToday + 1, adRewardsEpochDay = epochDay)
        }
        return result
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
        store.updateData { it.earn(amount, CoinSource.DEBUG_GRANT) }
    }

    /**
     * Developer Tools only. Jumps one expedition straight to [count]
     * restored plots, so a tester can see any point on the progress bar --
     * the starter plot, the halfway point, the last one before completion
     * -- without clicking through real puzzles to get there.
     *
     * Restored plots are taken as indices `0 until count`, which is the
     * same order [com.clevercorner.relic.domain.model.plotState] would fill
     * them in on a freshly authored map, not a guarantee that every one of
     * them is currently *reachable* from the starter plot -- this is a
     * preview of the progress bar and the unlock rule, not a simulation of
     * the dig path itself.
     *
     * Deliberately touches no coins (see [grantCoins] for that) and drops
     * the saved board of any plot the new count now covers, so stepping
     * progress back down again never leaves a restored-looking plot with a
     * stale in-progress board underneath it.
     */
    suspend fun debugSetRestoredPlotCount(expedition: Expedition, count: Int) {
        val target = count.coerceIn(0, expedition.plotCount)
        store.updateData { save ->
            val restored = (0 until target).toList()
            val restoredSet = restored.toSet()
            val keptBoards = save.expeditions[expedition.id]?.boards.orEmpty()
                .filterKeys { puzzleId -> expedition.puzzleIds.indexOf(puzzleId) !in restoredSet }
            save.withExpedition(expedition.id) { it.copy(restoredPlots = restored, boards = keptBoards) }
        }
    }

    /**
     * Developer Tools only. Grants or revokes the "bought their way in"
     * flag directly -- the same field [purchaseExpedition] writes, but for
     * free and with no ledger entry, because a developer flipping this is
     * not a purchase and a fake "spent 0 coins" line in the wallet would be
     * exactly the kind of dishonest stand-in this save format avoids
     * everywhere else.
     *
     * Revoking it does **not** guarantee the expedition goes locked again:
     * see [com.clevercorner.relic.domain.model.unlockedExpeditionIds] --
     * an expedition that is complete, whose predecessor is complete, or
     * that the player has ever touched stays open on its own merits
     * regardless of this flag. That is the real rule in production too, so
     * a debug tool pretending otherwise would be testing a lie. Use
     * [debugClearExpedition] to force an expedition locked.
     */
    suspend fun debugSetPurchased(expeditionId: String, purchased: Boolean) {
        store.updateData { save ->
            val next = if (purchased) {
                save.purchasedExpeditions + expeditionId
            } else {
                save.purchasedExpeditions - expeditionId
            }
            save.copy(purchasedExpeditions = next.distinct())
        }
    }

    /**
     * Developer Tools only. Wipes one expedition back to untouched ground
     * -- its restored plots, saved boards and purchased flag -- without
     * touching the purse or any other expedition.
     *
     * [resetProgress] already does this for the whole catalogue at once;
     * this is the scalpel version, removing every road
     * [com.clevercorner.relic.domain.model.unlockedExpeditionIds] could
     * have opened this one expedition through, which is the only honest
     * way to force a single expedition locked again. The always-free first
     * expedition in the catalogue stays unlocked regardless -- clearing it
     * only clears its dig, which is correct: it was never locked to begin
     * with.
     */
    suspend fun debugClearExpedition(expeditionId: String) {
        store.updateData { save ->
            save.copy(
                expeditions = save.expeditions - expeditionId,
                purchasedExpeditions = save.purchasedExpeditions - expeditionId,
            )
        }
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
                // expedition back on the next tap. Lifetime totals, the
                // welcome-bonus flag, the referral code/redemption and the
                // streak all go with it for the same reason -- this is a
                // full "pretend this install never happened" reset, not a
                // partial one that leaves the wallet's history dangling.
                coins = 0,
                lifetimeCoinsEarned = 0,
                lifetimeCoinsSpent = 0,
                welcomeBonusGranted = false,
                referralCode = "",
                referralRedeemed = false,
                dailyStreakCount = 0,
                dailyStreakLastEpochDay = -1,
                adRewardsToday = 0,
                adRewardsEpochDay = -1,
                recentTransactions = emptyList(),
                purchasedExpeditions = emptyList(),
            )
        }
    }
}

/** Shortest code that still feels deliberate rather than a typo of itself. */
private const val REFERRAL_CODE_LENGTH = 8

/**
 * Applies one earn to the purse and appends it to the activity log.
 *
 * Every coin that enters the save goes through here -- there is exactly one
 * place that increments [GameSaveDto.coins] upward, so "how much did we
 * award" and "what does the ledger say we awarded" cannot quietly drift
 * apart the way they would if five call sites each did `copy(coins = ...)`
 * by hand.
 */
internal fun GameSaveDto.earn(amount: Int, source: CoinSource): GameSaveDto {
    if (amount <= 0) return this
    return copy(
        coins = coins + amount,
        lifetimeCoinsEarned = lifetimeCoinsEarned + amount,
        recentTransactions = recordTransaction("EARN", source, amount),
    )
}

/**
 * Applies one spend to the purse and appends it to the activity log.
 *
 * Callers are expected to have already checked affordability inside the
 * same `updateData` block -- this function trusts that and does not clamp,
 * so a caller that skips the check would be the one introducing a negative
 * balance, not this one silently hiding the bug.
 */
internal fun GameSaveDto.spend(amount: Int, source: CoinSource): GameSaveDto = copy(
    coins = coins - amount,
    lifetimeCoinsSpent = lifetimeCoinsSpent + amount,
    recentTransactions = recordTransaction("SPEND", source, amount),
)

private fun GameSaveDto.recordTransaction(type: String, source: CoinSource, amount: Int): List<TransactionDto> {
    val entry = TransactionDto(
        id = UUID.randomUUID().toString(),
        type = type,
        source = source.name,
        amount = amount,
        atEpochMillis = System.currentTimeMillis(),
    )
    return (listOf(entry) + recentTransactions).take(MAX_TRANSACTIONS)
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
