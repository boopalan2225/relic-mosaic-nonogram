package com.clevercorner.relic

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.GameSaveDto
import com.clevercorner.relic.data.save.GameSaveSerializer
import com.clevercorner.relic.data.save.SaveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The object graph, assembled by hand.
 *
 * Four singletons and no cycles. A dependency-injection framework would add a
 * compiler plugin and a layer of indirection to solve a problem this app does
 * not have yet. If the graph ever grows teeth, revisit — until then, you can
 * read the whole thing in one screen.
 */
class AppContainer(context: Context) {

    private val applicationContext = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val saveStore: DataStore<GameSaveDto> = DataStoreFactory.create(
        serializer = GameSaveSerializer,
        scope = scope,
        produceFile = { applicationContext.dataStoreFile(SAVE_FILE) },
    )

    val content = ContentRepository(applicationContext.assets)

    val artwork = ArtImageCache(applicationContext.assets)

    val saves = SaveRepository(saveStore)

    private companion object {
        const val SAVE_FILE = "relic_save.json"
    }
}
