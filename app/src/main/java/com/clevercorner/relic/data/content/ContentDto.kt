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
