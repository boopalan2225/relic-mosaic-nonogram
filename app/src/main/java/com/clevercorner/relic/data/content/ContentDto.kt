package com.clevercorner.relic.data.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire shapes for the content in `assets/content/`, written by
 * `tools/puzzlegen/generate.py`.
 *
 * These are transport types and stop at the edge of the app. Screens and game
 * logic see the domain types instead, so the on-disk schema can change for
 * downloadable packs later without that rippling into gameplay code.
 *
 * Note what is absent: **clues**. The manifest stores only solutions, and the
 * app derives clues with `PuzzleSolution.deriveClues()`. Storing both would
 * invite them to disagree, and disagreeing clues are unsolvable in a way that
 * looks perfectly fine on screen.
 */

@Serializable
data class ManifestDto(
    val version: Int,
    val boardSize: Int,
    val categories: List<CategoryDto>,
    val expeditions: List<ExpeditionDto>,
)

@Serializable
data class CategoryDto(
    val id: String,
    val title: String,
    val description: String,
    /** Badge key. Optional: an absent or unknown key gets the default badge. */
    val glyph: String = "",
    val expeditionIds: List<String>,
)

@Serializable
data class ExpeditionDto(
    val id: String,
    val version: Int,
    val title: String,
    val category: String,
    val art: ArtAssetDto,
    @SerialName("mapColumns") val mapColumns: Int,
    @SerialName("mapRows") val mapRows: Int,
    val starterPlot: PlotDto,
    /** Empty for an expedition announced in the catalogue but not yet generated. */
    val puzzleIds: List<String> = emptyList(),
    val note: String,
    val provenance: String,
)

@Serializable
data class ArtAssetDto(
    val id: String,
    val path: String,
    val thumbnailPath: String,
    val width: Int,
    val height: Int,
)

@Serializable
data class PlotDto(
    val column: Int,
    val row: Int,
)

/** One expedition's puzzles, in `assets/content/puzzles/<expeditionId>.json`. */
@Serializable
data class PuzzleBankDto(
    val version: Int,
    val expeditionId: String,
    val boardSize: Int,
    val puzzles: List<PuzzleDto>,
)

@Serializable
data class PuzzleDto(
    val id: String,
    /** Row-major, `'1'` filled and `'0'` empty. One string per row. */
    val rows: List<String>,
    val difficulty: String,
)

/**
 * The Daily Dig bank, in `assets/content/daily/daily_bank.json`.
 *
 * Written by `tools/puzzlegen/daily.py`, which refuses to emit the file
 * unless every challenge is admitted: line-solvable from exactly what the
 * player can see, with its twist verified (see that tool's header). The app
 * re-checks structure on load, not solvability -- the build already knows.
 */
@Serializable
data class DailyBankDto(
    val schemaVersion: Int,
    val boardSize: Int,
    val compositions: List<DailyCompositionDto>,
    val challenges: List<DailyChallengeDto>,
    val schedule: DailyScheduleDto,
)

@Serializable
data class DailyCompositionDto(
    val id: String,
    /** An expedition artwork id: compositions reuse art, never duplicate it. */
    val artId: String,
    /** Normalised `[left, top, right, bottom]`, square in source pixels. */
    val crop: List<Float>,
    val subject: String,
    val note: String,
)

@Serializable
data class DailyChallengeDto(
    val id: String,
    val contentVersion: Int,
    val compositionId: String,
    val title: String,
    val narrative: String,
    val completionNote: String,
    /** Row-major, `'1'` filled and `'0'` empty. */
    val rows: List<String>,
    /** The twist. Its `type` discriminator is the challenge's kind. */
    val rules: DailyRulesDto,
)

/**
 * What makes a day different, one case per challenge kind. A new kind is a
 * new case here, one in the mapper and one in `ChallengeKindPresentation`.
 * An unknown `type` fails the whole bank load with a clear message rather
 * than drawing a half-understood board.
 */
@Serializable
sealed interface DailyRulesDto {
    @Serializable
    @SerialName("restoration")
    data class Restoration(
        /** One string per row: `'#'` sketched fill, `'x'` sketched cross, `'.'` no claim. */
        val sketchRows: List<String>,
    ) : DailyRulesDto

    @Serializable
    @SerialName("sealed_discovery")
    data class Sealed(
        /** One string per row, one region key per cell. */
        val regionRows: List<String>,
        val initialOpen: List<String>,
        val releases: List<ReleaseDto>,
    ) : DailyRulesDto

    @Serializable
    @SerialName("lost_records")
    data class Lost(
        val hiddenRows: List<Int> = emptyList(),
        val hiddenColumns: List<Int> = emptyList(),
    ) : DailyRulesDto

    /** The hidden column clues are derived from the axis, not stored twice. */
    @Serializable
    @SerialName("mirror_relic")
    data class Mirror(val axis: String) : DailyRulesDto

    /**
     * Only the false clue is stored; the true one is derived from `rows`.
     * `style` is `twin_ink`, `grand_total` or `smudged`, and has no default:
     * a bank written before the styles existed should fail loudly.
     */
    @Serializable
    @SerialName("corrupted_tablet")
    data class Corrupted(
        /** `row` or `column`. */
        val axis: String,
        val index: Int,
        val shown: List<Int>,
        val style: String,
        /** Twin Ink: whether the false reading is listed first. */
        val falseFirst: Boolean = true,
        /** Suspect Smudges: every smudged line, the false one among them. */
        val smudged: List<LineDto> = emptyList(),
    ) : DailyRulesDto
}

@Serializable
data class LineDto(
    /** `row` or `column`. */
    val axis: String,
    val index: Int,
)

@Serializable
data class ReleaseDto(
    /** `row` or `column`. */
    val axis: String,
    val index: Int,
    val region: String,
)

@Serializable
data class DailyScheduleDto(
    val version: Int,
    val epochs: List<ScheduleEpochDto>,
)

@Serializable
data class ScheduleEpochDto(
    /** ISO local date, e.g. `2026-11-16`. */
    val start: String,
    val challengeIds: List<String>,
)
