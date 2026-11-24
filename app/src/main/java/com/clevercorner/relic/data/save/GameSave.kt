package com.clevercorner.relic.data.save

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/**
 * On-disk save shape.
 *
 * Every field has a default. That is what lets `ignoreUnknownKeys` plus
 * defaults act as a cheap forward/backward migration: an older build reading a
 * newer save ignores what it does not know, and a newer build reading an older
 * save fills the gaps. Section 8 asks for safe migration, and the cheapest safe
 * migration is a schema that never needs one.
 */
@Serializable
data class GameSaveDto(
    val version: Int = CURRENT_SAVE_VERSION,
    val themeMode: String = "SYSTEM",
    /** Accessibility (§7): flat colour instead of image windows while solving. */
    val solidFillMode: Boolean = false,
    /** A short system click when a cell is marked. No custom audio assets. */
    val soundEnabled: Boolean = true,
    /** A short haptic tick when a cell is marked. */
    val hapticsEnabled: Boolean = true,
    /**
     * The player's *wish* about ads. Only honoured for an ad-free owner --
     * see [adFreeOwned] and [toPreferences], which is the one place the
     * two are combined. Off means off everywhere: there is exactly one
     * banner and one between-levels video to hide, not a per-screen setting.
     */
    val adsEnabled: Boolean = true,
    /**
     * Whether the one-time ad-free purchase is owned.
     *
     * An entitlement, not a preference: it is never cleared by a progress
     * reset, and a store sync can set it or clear it. Additive: an older
     * save reads as not owned.
     */
    val adFreeOwned: Boolean = false,
    /** The last game-day the ad-free daily coin stipend was claimed, or -1. */
    val patronStipendEpochDay: Long = -1,
    /**
     * When the ad-free time earned from rewarded ads runs out, as milliseconds
     * on the device's monotonic clock (`SystemClock.elapsedRealtime()`) of the
     * boot named by [adFreePassBootCount]. Zero means none. Read it through
     * [passDeadline], never raw.
     *
     * Monotonic, not the calendar, so changing the phone's date or time zone
     * does nothing to it -- a wall-clock deadline let anyone wind the clock
     * back and skip ads. It keeps passing while the app is closed or killed
     * (it is a stored deadline, not a running timer), and ends at a reboot,
     * when the clock it was measured on is gone. Additive: an older save reads
     * as none.
     */
    val adFreePassUntilElapsedMs: Long = 0,
    /** Which boot [adFreePassUntilElapsedMs] belongs to, from [com.clevercorner.relic.data.save.DeviceClock]. */
    val adFreePassBootCount: Int = 0,
    val activeExpeditionId: String? = null,
    /**
     * The purse: earned by restoring plots and the sources in
     * [com.clevercorner.relic.domain.model.CoinSource], spent opening an
     * expedition out of turn. See `CoinEconomy` for every number that
     * moves it.
     *
     * Not seeded beyond [welcomeBonusGranted] -- and that one bonus is
     * deliberately far below the cheapest expedition price, so a brand
     * new install still cannot buy its way past the one expedition that
     * teaches the game. A handful of coins to explore the wallet screen
     * with is not the same thing as a free skip.
     */
    val coins: Int = 0,
    /** Every coin ever earned. Never decreases -- spending moves [coins], not this. */
    val lifetimeCoinsEarned: Int = 0,
    /** Every coin ever spent. Mirrors [lifetimeCoinsEarned] on the other side of the ledger. */
    val lifetimeCoinsSpent: Int = 0,
    /** Whether the one-time new-player bonus has already been granted. */
    val welcomeBonusGranted: Boolean = false,
    /**
     * This install's shareable code.
     *
     * Generated once, the first time it is needed, and kept forever after
     * -- see `SaveRepository.ensureReferralCode()`. Blank until then
     * rather than generated at save-creation time, so a player who never
     * opens the wallet screen never pays the (tiny) cost of having one.
     */
    val referralCode: String = "",
    /** Whether this install has already redeemed someone else's code. */
    val referralRedeemed: Boolean = false,
    /**
     * Consecutive game-days the daily featured plot has been claimed on.
     * Game-day is the device clock's local date -- see the honesty note
     * on `SaveRepository.claimDailyReward()` for what that does and does
     * not guarantee.
     */
    val dailyStreakCount: Int = 0,
    /** The last game-day (`LocalDate.toEpochDay()`) a daily reward was claimed, or -1. */
    val dailyStreakLastEpochDay: Long = -1,
    /** How many rewarded-ad views have paid out today, for [com.clevercorner.relic.domain.model.CoinEconomy.RewardedAdDailyCap]. */
    val adRewardsToday: Int = 0,
    /** The game-day [adRewardsToday] is counting, so it resets the day it turns over. */
    val adRewardsEpochDay: Long = -1,
    /**
     * A bounded window onto recent earns and spends, newest first.
     *
     * Capped at [MAX_TRANSACTIONS] rather than kept forever: this backs a
     * "recent activity" list on the wallet screen, not an audit trail an
     * offline single-save game has no authority to certify anyway. See
     * the class doc for why there is no server-side ledger to defer to.
     */
    val recentTransactions: List<TransactionDto> = emptyList(),
    /**
     * Expeditions opened with coins, as ids.
     *
     * Stored, unlike the rest of the unlock rule, because a purchase is
     * the one part of it that cannot be re-derived from progress: it is
     * something the player *did*, not something the save implies. A list
     * rather than a set only because that is what JSON has; it is read
     * back as a set.
     */
    val purchasedExpeditions: List<String> = emptyList(),
    val expeditions: Map<String, ExpeditionSaveDto> = emptyMap(),
    /** Daily Dig sessions and records. Additive: an older save reads as empty. */
    val daily: DailySaveDto = DailySaveDto(),
    /** When the store review sheet may be shown. Additive: an older save reads as fresh. */
    val review: ReviewState = ReviewState(),
    /** Local reminders: the switch and the pacing. Additive: an older save reads as fresh. */
    val nudges: NudgeState = NudgeState(),
    /**
     * Levels and digs finished since the last between-levels ad, or since
     * install. Persisted so a player who only ever plays three levels a
     * sitting is still, eventually, shown the fourth. Additive: an older
     * save reads as zero.
     */
    val levelsSinceInterstitial: Int = 0,
    /**
     * Levels and digs finished over the lifetime of this install.
     *
     * Only the between-levels ad reads it, for one purpose: a brand new
     * player gets a run of levels with no interstitial at all. The first
     * session decides whether somebody comes back, and an ad placed into it
     * costs far more in retention than the impression is worth. Additive:
     * an older save reads as zero, so an existing player is briefly treated
     * as new, which errs in their favour.
     */
    val lifetimeLevelsCleared: Int = 0,
    /** Between-levels ads shown on [interstitialEpochDay], for the daily cap. */
    val interstitialsToday: Int = 0,
    /** The game-day [interstitialsToday] counts, or -1 if never. */
    val interstitialEpochDay: Long = -1,
)

/**
 * One line of coin activity, for the wallet's recent-activity list.
 *
 * This is the local, offline stand-in for the reference spec's
 * server-authoritative transaction ledger. It cannot do what that ledger
 * does -- there is no server here to be the source of truth, no
 * cross-device reconciliation, nothing a support team could audit after
 * the fact. What it *can* do, honestly: give the player a readable record
 * of where their own coins came from and went, on this one device, and
 * give the atomic `updateData` blocks that write it a natural place to
 * prove to themselves (and to anyone reading the code later) that an earn
 * or a spend actually happened exactly once.
 */
@Serializable
data class TransactionDto(
    val id: String,
    /** "EARN" or "SPEND". A String, not the domain enum -- this is wire format. */
    val type: String,
    /** The `CoinSource` name this moved against. */
    val source: String,
    /** Always positive; [type] carries the direction. */
    val amount: Int,
    val atEpochMillis: Long,
)

@Serializable
data class ExpeditionSaveDto(
    /** Plot indices, via `MapGrid.indexOf`. */
    val restoredPlots: List<Int> = emptyList(),
    val selectedPlot: Int? = null,
    /**
     * In-progress boards, keyed by **puzzle id** rather than plot index.
     *
     * Puzzle ids are content-stable: if a map is ever re-authored so plot 7
     * holds a different puzzle, index-keyed marks would silently reattach to
     * the wrong board. Id-keyed marks simply go unused, which is recoverable.
     */
    val boards: Map<String, BoardSaveDto> = emptyMap(),
)

@Serializable
data class BoardSaveDto(
    /** `PuzzleMarks.encode()`: one character per cell, row-major. */
    val marks: String,
    val hintsUsed: Int = 0,
)

const val CURRENT_SAVE_VERSION = 1

/** How many recent transactions the wallet keeps around to show. */
const val MAX_TRANSACTIONS = 30

/**
 * The one JSON configuration the save is read and written with.
 *
 * Shared with [SaveRecovery], which has to parse the same bytes back out of
 * the mirror file. Two configurations that drifted apart would mean a mirror
 * this app wrote and could not read.
 */
internal val SaveJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal fun decodeSave(bytes: ByteArray): GameSaveDto =
    SaveJson.decodeFromString<GameSaveDto>(bytes.decodeToString())

internal fun encodeSave(save: GameSaveDto): ByteArray =
    SaveJson.encodeToString(save).encodeToByteArray()

/**
 * DataStore serializer for the save.
 *
 * DataStore writes to a temporary file and renames it, so a save is either
 * fully present or not present at all. That is the guarantee the "validate,
 * save, *then* animate the reveal" rule in section 5 rests on: killing the app
 * mid-animation can lose the animation, never the progress.
 *
 * An unreadable save throws [CorruptionException], and that is the one
 * decision in this file worth arguing about. Returning defaults here was
 * simpler and *looked* safer, but it silently handed the player a brand new
 * game: every restored plot, every coin and the ad-free entitlement gone,
 * nothing said, and the empty save written back over the evidence on the
 * very next tap.
 *
 * Throwing hands the problem to [SaveRecovery] instead, which quarantines
 * the unreadable file, tries the mirror, and reports what happened. The
 * "never crash-loop on launch" rule still holds -- the corruption handler
 * always returns something -- it just no longer lies about it.
 */
object GameSaveSerializer : Serializer<GameSaveDto> {

    override val defaultValue: GameSaveDto = GameSaveDto()

    override suspend fun readFrom(input: InputStream): GameSaveDto = try {
        decodeSave(input.readBytes())
    } catch (error: Exception) {
        throw CorruptionException("Save file could not be read", error)
    }

    override suspend fun writeTo(t: GameSaveDto, output: OutputStream) {
        output.write(encodeSave(t))
    }
}
