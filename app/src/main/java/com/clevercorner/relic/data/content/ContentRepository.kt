package com.clevercorner.relic.data.content

import android.content.res.AssetManager
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.domain.model.CategoryGroup
import com.clevercorner.relic.domain.daily.DailyBank
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

/**
 * Everything installed and playable.
 *
 * [expeditions] is the *play order*: what finishing one opens, what "Next
 * Expedition" offers, what each unlock costs, and the order the Museum draws
 * its cards. It is the manifest's own flat list, deliberately **not** the
 * categories flattened -- that would play every vessel back to back, then
 * every Roman floor. [groups] only shelves the same expeditions by category.
 */
data class Catalog(
    val boardSize: Int,
    val groups: List<CategoryGroup>,
    val expeditions: List<Expedition>,
) {

    /**
     * Built once rather than scanned per lookup. [expedition] sits on the
     * path to every map, puzzle and card, and a linear scan there is the
     * kind of thing that is free at 14 expeditions and quietly is not at
     * 140.
     */
    private val byId: Map<String, Expedition> = expeditions.associateBy(Expedition::id)

    fun expedition(id: String): Expedition = byId[id]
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
 * Unlike artwork, this is all small — a puzzle bank is about 10 KiB of JSON,
 * so the whole catalogue is parsed once and kept. The careful memory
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

    private val dailyLock = Mutex()
    private var dailyBank: DailyBank? = null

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
    suspend fun solution(expeditionId: String, puzzleId: String): PuzzleSolution =
        bank(expeditionId)[puzzleId]
            ?: throw IllegalArgumentException("No puzzle '$puzzleId' in '$expeditionId'")

    /**
     * Loads [expeditionId]'s puzzle bank ahead of need.
     *
     * The map calls this on arrival, so the puzzle the player opens from it
     * finds its solution already parsed instead of showing a loading state
     * for the parse.
     */
    suspend fun warmBank(expeditionId: String) {
        bank(expeditionId)
    }

    private suspend fun bank(expeditionId: String): Map<String, PuzzleSolution> =
        bankLock.withLock {
            banks[expeditionId] ?: loadBank(expeditionId).also { banks[expeditionId] = it }
        }

    private suspend fun loadCatalog(): Catalog = withContext(io) {
        val dto = decodeAsset<ManifestDto>(MANIFEST_PATH)
        val categoriesById = dto.categories.associate { it.id to it.toDomain() }
        val expeditionsById = dto.expeditions.associate { expedition ->
            val category = categoriesById[expedition.category]
                ?: throw IllegalStateException(
                    "Expedition '${expedition.id}' is in category '${expedition.category}', " +
                        "which the manifest does not define"
                )
            expedition.id to expedition.toDomain(category)
        }

        val groups = dto.categories.map { category ->
            CategoryGroup(
                category = categoriesById.getValue(category.id),
                expeditions = category.expeditionIds.map { id ->
                    expeditionsById[id]
                        ?: throw IllegalStateException(
                            "Category '${category.id}' lists '$id', which the manifest " +
                                "does not define"
                        )
                },
            )
        }
        Catalog(
            boardSize = dto.boardSize,
            groups = groups,
            expeditions = dto.expeditions.map { expeditionsById.getValue(it.id) },
        )
    }

    private suspend fun loadBank(expeditionId: String): Map<String, PuzzleSolution> =
        withContext(io) {
            val dto = decodeAsset<PuzzleBankDto>("$PUZZLE_DIR/$expeditionId.json")
            check(dto.expeditionId == expeditionId) {
                "Bank file for '$expeditionId' declares '${dto.expeditionId}'"
            }
            dto.puzzles.associate { puzzle ->
                puzzle.id to PuzzleSolution.fromRowStrings(puzzle.rows)
            }
        }

    /**
     * The Daily Dig bank, or a failure explaining why it is unavailable.
     *
     * A failure is a first-class answer, not a crash (section 23): a build
     * without a bank, or with one this version cannot read, degrades to a
     * calm unavailable screen with Retry. Only a successful load is cached,
     * so Retry genuinely retries.
     */
    suspend fun dailyBank(): Result<DailyBank> = dailyLock.withLock {
        dailyBank?.let { return@withLock Result.success(it) }
        runCatching { loadDailyBank() }.onSuccess { dailyBank = it }
    }

    private suspend fun loadDailyBank(): DailyBank {
        val artById = catalog().expeditions.associate { it.art.id to it.art }
        return withContext(io) { decodeAsset<DailyBankDto>(DAILY_PATH) }.toDomain(artById)
    }

    /**
     * Parses an asset straight off the stream.
     *
     * Deliberately not `readText()` then `decodeFromString`: that holds the
     * whole file as a `String` *and* as a `ByteArray` before parsing begins.
     * The daily bank is 236 KB, so that was most of a megabyte of garbage
     * created to read a file the parser could have consumed as it went.
     */
    @OptIn(ExperimentalSerializationApi::class)
    private inline fun <reified T> decodeAsset(path: String): T =
        assets.open(path).use { stream -> json.decodeFromStream<T>(stream) }

    private companion object {
        const val MANIFEST_PATH = "content/manifest.json"
        const val PUZZLE_DIR = "content/puzzles"
        const val DAILY_PATH = "content/daily/daily_bank.json"
    }
}

private fun CategoryDto.toDomain(): ArtCategory = ArtCategory(
    id = id,
    title = title,
    description = description,
    glyph = glyph,
)

/**
 * Maps the wire shape onto the domain.
 *
 * `Expedition`'s constructor enforces the aspect gate and the one-puzzle-per-plot
 * rule, so a malformed manifest fails here, at load, with a message naming the
 * expedition — rather than three screens later as a picture that is subtly off.
 */
private fun ExpeditionDto.toDomain(category: ArtCategory): Expedition = Expedition(
    id = id,
    version = version,
    title = title,
    category = category,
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
    lore = lore,
)
