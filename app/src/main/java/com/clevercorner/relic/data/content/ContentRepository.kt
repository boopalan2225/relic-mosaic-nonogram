package com.clevercorner.relic.data.content

import android.content.res.AssetManager
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.domain.model.CategoryGroup
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Everything installed and playable, grouped for the Collection screen. */
data class Catalog(
    val boardSize: Int,
    val groups: List<CategoryGroup>,
) {
    val expeditions: List<Expedition> get() = groups.flatMap(CategoryGroup::expeditions)

    fun expedition(id: String): Expedition = expeditions.firstOrNull { it.id == id }
        ?: throw IllegalArgumentException("No installed expedition '$id'")

    val totalPuzzles: Int get() = expeditions.sumOf(Expedition::plotCount)

    /**
     * Every expedition in the same category as [expeditionId], in catalogue
     * order and **including** the expedition itself.
     *
     * Including it is deliberate: the map's filmstrip draws the whole
     * category with the current dig highlighted in place, so "the others"
     * would only force the caller to rebuild the row it actually wants.
     * Unknown ids give an empty list rather than a guess.
     */
    fun siblingsOf(expeditionId: String): List<Expedition> =
        groupOf(expeditionId)?.expeditions.orEmpty()

    /** The category group holding [expeditionId], or null if nothing does. */
    private fun groupOf(expeditionId: String): CategoryGroup? =
        groups.firstOrNull { group -> group.expeditions.any { it.id == expeditionId } }
}

/**
 * Reads bundled content off disk and hands back domain objects.
 *
 * Unlike artwork, this is all small — the full six-expedition bank is well
 * under 100 KiB of JSON — so it is parsed once and kept. The careful memory
 * accounting belongs in `ArtImageCache`, where the megabytes actually are.
 *
 * Only expeditions with a puzzle bank appear in the manifest, so "installed"
 * and "listed" are the same thing. That is what makes downloadable packs a
 * content change later rather than a code change.
 */
class ContentRepository(
    private val assets: AssetManager,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    private val catalogLock = Mutex()
    private var catalog: Catalog? = null

    private val bankLock = Mutex()
    private val banks = mutableMapOf<String, Map<String, PuzzleSolution>>()

    suspend fun catalog(): Catalog = catalogLock.withLock {
        catalog ?: loadCatalog().also { catalog = it }
    }

    /**
     * The solution for one puzzle.
     *
     * Loads that expedition's whole bank on first touch. A bank is about 13 KiB
     * and the player is about to work through all of it, so per-puzzle file
     * reads would be churn for no benefit.
     */
    suspend fun solution(expeditionId: String, puzzleId: String): PuzzleSolution {
        val bank = bankLock.withLock {
            banks[expeditionId] ?: loadBank(expeditionId).also { banks[expeditionId] = it }
        }
        return bank[puzzleId]
            ?: throw IllegalArgumentException("No puzzle '$puzzleId' in '$expeditionId'")
    }

    private suspend fun loadCatalog(): Catalog = withContext(io) {
        val dto = json.decodeFromString<ManifestDto>(readAsset(MANIFEST_PATH))
        val expeditionsById = dto.expeditions.associate { it.id to it.toDomain() }

        val groups = dto.categories.map { category ->
            CategoryGroup(
                category = ArtCategory.fromId(category.id),
                expeditions = category.expeditionIds.map { id ->
                    expeditionsById[id]
                        ?: throw IllegalStateException(
                            "Category '${category.id}' lists '$id', which the manifest " +
                                "does not define"
                        )
                },
            )
        }
        Catalog(boardSize = dto.boardSize, groups = groups)
    }

    private suspend fun loadBank(expeditionId: String): Map<String, PuzzleSolution> =
        withContext(io) {
            val dto = json.decodeFromString<PuzzleBankDto>(
                readAsset("$PUZZLE_DIR/$expeditionId.json")
            )
            check(dto.expeditionId == expeditionId) {
                "Bank file for '$expeditionId' declares '${dto.expeditionId}'"
            }
            dto.puzzles.associate { puzzle ->
                puzzle.id to PuzzleSolution.fromRowStrings(puzzle.rows)
            }
        }

    private fun readAsset(path: String): String =
        assets.open(path).bufferedReader().use { it.readText() }

    private companion object {
        const val MANIFEST_PATH = "content/manifest.json"
        const val PUZZLE_DIR = "content/puzzles"
    }
}

/**
 * Maps the wire shape onto the domain.
 *
 * `Expedition`'s constructor enforces the aspect gate and the one-puzzle-per-plot
 * rule, so a malformed manifest fails here, at load, with a message naming the
 * expedition — rather than three screens later as a picture that is subtly off.
 */
private fun ExpeditionDto.toDomain(): Expedition = Expedition(
    id = id,
    version = version,
    title = title,
    category = ArtCategory.fromId(category),
    art = ArtAsset(
        id = art.id,
        path = art.path,
        thumbnailPath = art.thumbnailPath,
        size = SourceSize(art.width, art.height),
    ),
    grid = MapGrid(columns = mapColumns, rows = mapRows),
    starterPlot = PlotCoord(column = starterPlot.column, row = starterPlot.row),
    puzzleIds = puzzleIds,
    note = note,
    provenance = provenance,
)
