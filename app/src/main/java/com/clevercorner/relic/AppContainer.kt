package com.clevercorner.relic

import androidx.compose.runtime.Stable
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.art.ChromeAssets
import com.clevercorner.relic.data.art.ChromeImageCache
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.games.PlayGamesSignIn
import com.clevercorner.relic.data.save.GameSaveDto
import com.clevercorner.relic.data.save.GameSaveSerializer
import com.clevercorner.relic.data.save.DailySaveRepository
import com.clevercorner.relic.data.save.SaveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The object graph, assembled by hand.
 *
 * Four singletons and no cycles. A dependency-injection framework would add a
 * compiler plugin and a layer of indirection to solve a problem this app does
 * not have yet. If the graph ever grows teeth, revisit — until then, you can
 * read the whole thing in one screen.
 */
/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class AppContainer(context: Context) {

    private val applicationContext = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The app's long-lived IO scope, for work that must outlive any screen.
     *
     * Exposed so `RelicApplication` can get the ads SDK's synchronous init
     * off the main thread without inventing a second scope to do it in.
     */
    val background: CoroutineScope get() = scope

    private val saveStore: DataStore<GameSaveDto> = DataStoreFactory.create(
        serializer = GameSaveSerializer,
        scope = scope,
        produceFile = { applicationContext.dataStoreFile(SAVE_FILE) },
    )

    val content = ContentRepository(applicationContext.assets)

    val artwork = ArtImageCache(applicationContext.assets)

    val chrome = ChromeImageCache(applicationContext.resources)

    val saves = SaveRepository(saveStore)

    val dailySaves = DailySaveRepository(saveStore)

    val playGames = PlayGamesSignIn()

    init {
        // Decode the frames, headers and plaques now, on the IO scope,
        // rather than on the main thread during the first frame of the
        // first navigation that needs them. See [ChromeImageCache].
        //
        // Fire-and-forget: nothing waits on it, and a `get` that overtakes
        // the prewarm simply decodes that one asset itself.
        scope.launch { chrome.prewarm(ChromeAssets.PREWARM) }
    }

    private companion object {
        const val SAVE_FILE = "relic_save.json"
    }
}
