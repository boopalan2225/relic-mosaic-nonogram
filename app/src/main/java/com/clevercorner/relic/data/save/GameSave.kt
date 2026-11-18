package com.clevercorner.relic.data.save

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
     * The one ad slot in the app (see
     * [com.clevercorner.relic.ui.common.AdBanner]). Off means off
     * everywhere -- there is exactly one banner to hide, not a per-screen
     * setting.
     */
    val adsEnabled: Boolean = true,
    val activeExpeditionId: String? = null,
    /**
     * The purse: earned by restoring plots, spent opening an expedition
     * out of turn. See `CoinEconomy` for every number that moves it.
     *
     * Starts empty rather than seeded. A handful of free coins on install
     * would let a brand-new player skip the one expedition that teaches
     * the game, which is a strange thing to be given for free.
     */
    val coins: Int = 0,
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

/**
 * DataStore serializer for the save.
 *
 * DataStore writes to a temporary file and renames it, so a save is either
 * fully present or not present at all. That is the guarantee the "validate,
 * save, *then* animate the reveal" rule in section 5 rests on: killing the app
 * mid-animation can lose the animation, never the progress.
 *
 * A corrupt or unreadable save yields defaults rather than throwing. Losing
 * progress is bad; a launch crash loop with no way back is worse.
 */
object GameSaveSerializer : Serializer<GameSaveDto> {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val defaultValue: GameSaveDto = GameSaveDto()

    override suspend fun readFrom(input: InputStream): GameSaveDto = try {
        json.decodeFromString<GameSaveDto>(input.readBytes().decodeToString())
    } catch (_: Exception) {
        defaultValue
    }

    override suspend fun writeTo(t: GameSaveDto, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}
