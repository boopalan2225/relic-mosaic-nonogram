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
    /** `restoration`, `sealed_discovery` or `lost_records`. */
    val kind: String,
    val compositionId: String,
    val title: String,
    val narrative: String,
    val completionNote: String,
    /** Row-major, `'1'` filled and `'0'` empty. */
    val rows: List<String>,
    /** Exactly one of the three payloads below is present, matching [kind]. */
    val restoration: RestorationDto? = null,
    val sealed: SealedDto? = null,
    val lost: LostDto? = null,
)

@Serializable
data class RestorationDto(
    /** One string per row: `'#'` sketched fill, `'x'` sketched cross, `'.'` no claim. */
    val sketchRows: List<String>,
)

@Serializable
data class SealedDto(
    /** One string per row, one region key per cell. */
    val regionRows: List<String>,
    val initialOpen: List<String>,
    val releases: List<ReleaseDto>,
)

@Serializable
data class ReleaseDto(
    /** `row` or `column`. */
    val axis: String,
    val index: Int,
    val region: String,
)

@Serializable
data class LostDto(
    val hiddenRows: List<Int> = emptyList(),
    val hiddenColumns: List<Int> = emptyList(),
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
