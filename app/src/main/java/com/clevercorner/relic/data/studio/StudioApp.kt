package com.clevercorner.relic.data.studio

import androidx.annotation.DrawableRes

/** The most other apps Settings ever lists. Three is a shelf; ten is a billboard. */
const val MAX_STUDIO_APPS = 3

/**
 * Another app by Clever Corner, as Settings shows it.
 *
 * Plain strings rather than resource ids, because most of these arrive from
 * the network and the few that ship inside the app are turned into strings
 * once, in [bundledStudioApps].
 *
 * An icon is, in order of preference, one bundled in the app ([iconRes]),
 * one fetched from [iconUrl], or neither -- the row then draws the app's
 * initial. [released] is an ISO date (`2026-12-01`); it only orders the list.
 */
class StudioApp(
    val packageName: String,
    val name: String,
    val pitch: String,
    val iconUrl: String? = null,
    @DrawableRes val iconRes: Int? = null,
    val released: String? = null,
)

/**
 * What Settings should actually show: never this app itself, one entry per
 * package, newest release first, at most [max].
 *
 * Undated entries sort last and keep the order they were listed in, so a
 * list with no dates at all reads exactly as written.
 *
 * [ownPackage] is the running app's id, which carries a suffix in debug
 * and benchmark builds (`com.clevercorner.relic.debug`), so a listed id
 * also matches when it is that id's prefix.
 */
internal fun List<StudioApp>.curated(ownPackage: String, max: Int = MAX_STUDIO_APPS): List<StudioApp> =
    filterNot { ownPackage == it.packageName || ownPackage.startsWith(it.packageName + ".") }
        .distinctBy { it.packageName }
        .sortedByDescending { it.released.orEmpty() }
        .take(max)
