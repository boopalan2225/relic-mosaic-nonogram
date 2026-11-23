package com.clevercorner.relic.data.studio

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The wire format of the remote list: a JSON array, one object per app.
 *
 *     [
 *       {
 *         "package":  "com.clevercorner.arrowescape",
 *         "name":     "Arrow Escape: Tap & Solve",
 *         "pitch":    "Tap an arrow and it flies off the board.",
 *         "icon":     "https://example.com/arrow-escape.png",
 *         "released": "2026-12-01"
 *       }
 *     ]
 *
 * `icon` and `released` are optional. Unknown keys are ignored, so a newer
 * list can carry fields an older Relic has never heard of.
 */
@Serializable
internal class StudioAppDto(
    @SerialName("package") val packageName: String = "",
    val name: String = "",
    val pitch: String = "",
    val icon: String? = null,
    val released: String? = null,
)

private val json = Json { ignoreUnknownKeys = true }

/**
 * A Java-style id, with at least two parts. The id is dropped into a store
 * link, so anything else -- spaces, slashes, a query string -- is refused
 * rather than escaped.
 */
private val PackageId = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

/**
 * Reads the remote list.
 *
 * Returns `null` for "nothing usable here" -- blank, not JSON, not an array
 * -- so the caller can keep what it already had. A well-formed `[]` is
 * different: it is an answer ("list nothing") and comes back as an empty
 * list. Individual entries that are malformed are dropped; one bad entry
 * never takes the good ones with it.
 *
 * [bundledIcons] (package -> drawable) lets a listed app that has no `icon`
 * of its own still use the one that ships in Relic.
 */
internal fun parseStudioApps(raw: String, bundledIcons: Map<String, Int> = emptyMap()): List<StudioApp>? {
    if (raw.isBlank()) return null
    val entries = runCatching { json.decodeFromString<List<StudioAppDto>>(raw) }.getOrNull() ?: return null
    return entries.mapNotNull { it.toStudioApp(bundledIcons) }
}

private fun StudioAppDto.toStudioApp(bundledIcons: Map<String, Int>): StudioApp? {
    val id = packageName.trim()
    if (!PackageId.matches(id) || name.isBlank() || pitch.isBlank()) return null
    return StudioApp(
        packageName = id,
        name = name.trim(),
        pitch = pitch.trim(),
        // https only: an icon is fetched on the player's behalf, over the open network.
        iconUrl = icon?.trim()?.takeIf { it.startsWith("https://") },
        iconRes = bundledIcons[id],
        released = released?.trim()?.takeIf { it.isNotEmpty() },
    )
}
