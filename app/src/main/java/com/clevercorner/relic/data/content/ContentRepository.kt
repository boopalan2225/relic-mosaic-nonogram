package com.clevercorner.relic.data.content

import android.content.res.AssetManager
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.domain.model.CategoryGroup
import com.clevercorner.relic.domain.model.DailyArtifact
import com.clevercorner.relic.domain.model.DailyAssemblage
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
     * A short, catalogue-order shelf for the map's "where next" row:
     * [expeditionId] always first -- however deep it actually sits in the
     * manifest, the current dig is the one card that must never scroll out
     * of reach -- followed by up to [limit] - 1 others in catalogue order.
     *
     * Deliberately not "every expedition in this category" any more: most
     * categories only hold one or two, so that row was never going to grow
     * past a couple of cards no matter how big the catalogue got. This
     * shelf draws from the *whole* catalogue instead, and deliberately
     * stops at [limit] rather than listing everything -- the Museum is
     * where "everything" already lives; this is a few doors over, not the
     * whole building. Unknown ids throw, same as [expedition].
     */
    fun shelfFor(expeditionId: String, limit: Int): List<Expedition> {
        val current = expedition(expeditionId)
        val others = expeditions.filterNot { it.id == expeditionId }
        return (listOf(current) + others).take(limit)
    }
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

    private val assemblageLock = Mutex()
    private var assemblage: DailyAssemblage? = null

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

    /**
     * The Daily Dig assemblage, or `null` if none is installed.
     *
     * **`null` is a first-class answer, not an error.** The same rule the
     * monthly mural will live under: a build with no daily content must
     * degrade to a screen that says so, never to a crash. A missing
     * assemblage is the normal state of a build that has not shipped one
     * yet, and the caller is expected to cope rather than the loader to
     * pretend otherwise.
     *
     * One assemblage for now, because one is what exists. When there are
     * twelve this grows a month parameter and every caller keeps working,
     * precisely because they already handle the absent case.
     */
    suspend fun dailyAssemblage(): DailyAssemblage? = assemblageLock.withLock {
        assemblage ?: loadAssemblage()?.also { assemblage = it }
    }

    private suspend fun loadAssemblage(): DailyAssemblage? = withContext(io) {
        val raw = runCatching { readAsset(DAILY_PATH) }.getOrNull() ?: return@withContext null
        val dto = json.decodeFromString<DailyAssemblageDto>(raw)
        DailyAssemblage(
            site = dto.site,
            artifacts = dto.artifacts.map { artifact ->
                DailyArtifact(
                    id = artifact.id,
                    name = artifact.name,
                    note = artifact.note,
                    // Throws on a malformed grid, deliberately. A missing
                    // file is a shipping decision; a corrupt one is a bug,
                    // and it should be loud at load rather than drawn as a
                    // subtly wrong silhouette.
                    solution = PuzzleSolution.fromRowStrings(artifact.rows),
                )
            },
        )
    }

    private fun readAsset(path: String): String =
        assets.open(path).bufferedReader().use { it.readText() }

    private companion object {
        const val MANIFEST_PATH = "content/manifest.json"
        const val PUZZLE_DIR = "content/puzzles"
        const val DAILY_PATH = "content/daily_harbour.json"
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
