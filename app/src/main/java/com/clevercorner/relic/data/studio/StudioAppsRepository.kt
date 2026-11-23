package com.clevercorner.relic.data.studio

import android.content.Context
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The studio's other apps, for Settings.
 *
 * Google Play has no public way to ask "what else does this developer
 * publish?", and scraping store pages is brittle and against Google's terms,
 * so the list is ours to edit instead: one Remote Config parameter
 * ([RemoteStudioList.KEY]) holding the JSON described in [StudioAppDto].
 * Publishing a new app is a console edit, not a Relic release.
 *
 * Three layers, so Settings always has something sensible to show:
 *  1. the list bundled in the app, until anything better is known;
 *  2. the last list Remote Config activated, read instantly at start-up
 *     (it persists across launches, so offline is fine);
 *  3. a fresh fetch, which replaces layer 2 when it lands.
 *
 * [remote] is null when Firebase is off (the placeholder
 * `google-services.json`), and the bundled list is then the whole story.
 */
class StudioAppsRepository internal constructor(
    private val bundled: List<StudioApp>,
    private val ownPackage: String,
    private val remote: RemoteStudioList?,
) {
    private val bundledIcons: Map<String, Int> =
        bundled.mapNotNull { app -> app.iconRes?.let { app.packageName to it } }.toMap()

    private val _apps = MutableStateFlow(current())

    /** The list to show, already curated. Empty only when there is genuinely nothing to promote. */
    val apps: StateFlow<List<StudioApp>> = _apps.asStateFlow()

    /** Asks for a fresh list. Cheap to call: Remote Config rate-limits itself. */
    fun refresh() {
        remote?.refresh { _apps.value = current() }
    }

    private fun current(): List<StudioApp> {
        val fetched = remote?.cached()?.let { parseStudioApps(it, bundledIcons) }
        return (fetched ?: bundled).curated(ownPackage)
    }
}

/** The one thing [StudioAppsRepository] needs from the network, so Firebase stays at the edge. */
internal interface RemoteStudioList {
    /** The last activated list, or blank if there has never been one. Instant, no network. */
    fun cached(): String

    /** Fetch and activate, then [onDone] -- on success or failure alike. */
    fun refresh(onDone: () -> Unit)

    companion object {
        /** The Remote Config parameter that holds the list. */
        const val KEY = "studio_apps"
    }
}

internal class FirebaseStudioList : RemoteStudioList {

    private val config = FirebaseRemoteConfig.getInstance().apply {
        setConfigSettingsAsync(
            FirebaseRemoteConfigSettings.Builder()
                // Twice a day is plenty for "what did we publish lately"; debug refetches freely.
                .setMinimumFetchIntervalInSeconds(if (BuildConfig.DEBUG) 0 else TWELVE_HOURS)
                .build(),
        )
        setDefaultsAsync(mapOf(RemoteStudioList.KEY to ""))
    }

    override fun cached(): String = config.getString(RemoteStudioList.KEY)

    override fun refresh(onDone: () -> Unit) {
        config.fetchAndActivate().addOnCompleteListener { onDone() }
    }

    private companion object {
        const val TWELVE_HOURS = 12L * 60 * 60
    }
}

/**
 * What ships inside the app: the apps that existed when this version was
 * built, with their icons, so the very first launch -- offline, before any
 * fetch -- is already complete.
 */
internal fun bundledStudioApps(context: Context): List<StudioApp> = listOf(
    StudioApp(
        packageName = "com.clevercorner.arrowescape",
        name = context.getString(R.string.studio_arrow_escape_name),
        pitch = context.getString(R.string.studio_arrow_escape_pitch),
        iconRes = R.drawable.promo_arrow_escape,
    ),
)
