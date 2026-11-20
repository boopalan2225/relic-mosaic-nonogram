package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.dp

/**
 * The one header layout: [leading] pinned left, [trailing] pinned right, and
 * [center] sitting in the exact middle of the row.
 *
 * "Exact" is the point. A `Row` with a weighted title only centres it
 * between whatever happens to be on either side, so a Back button and a
 * wider coin purse shove the title off-centre. Here both sides are
 * measured and the centre slot is held clear of the *wider* one, so the
 * title is centred on the screen whatever chrome the screen carries -- no
 * "reserve a matching spacer" arithmetic at the call sites.
 *
 * Every header in the app goes through this, plain or painted, so the
 * placement rule lives in exactly one place.
 */
@Composable
fun CenteredHeaderRow(
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    center: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box(Modifier.layoutId(Slot.LEADING)) { leading() }
            Box(Modifier.layoutId(Slot.CENTER)) { center() }
            Box(Modifier.layoutId(Slot.TRAILING)) { trailing() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val gap = HeaderGap.roundToPx()

        fun slot(which: Slot) = measurables.first { it.layoutId == which }

        val leadingPlaceable = slot(Slot.LEADING).measure(loose)
        val trailingPlaceable = slot(Slot.TRAILING).measure(loose)
        val side = maxOf(leadingPlaceable.width, trailingPlaceable.width)
        val centerRoom = (constraints.maxWidth - 2 * (side + gap)).coerceAtLeast(0)
        val centerPlaceable = slot(Slot.CENTER).measure(loose.copy(maxWidth = centerRoom))

        val height = maxOf(
            constraints.minHeight,
            leadingPlaceable.height,
            centerPlaceable.height,
            trailingPlaceable.height,
        )
        layout(constraints.maxWidth, height) {
            leadingPlaceable.placeRelative(0, (height - leadingPlaceable.height) / 2)
            trailingPlaceable.placeRelative(
                constraints.maxWidth - trailingPlaceable.width,
                (height - trailingPlaceable.height) / 2,
            )
            centerPlaceable.placeRelative(
                (constraints.maxWidth - centerPlaceable.width) / 2,
                (height - centerPlaceable.height) / 2,
            )
        }
    }
}

private enum class Slot { LEADING, CENTER, TRAILING }

/** Minimum breathing room between the title and the chrome beside it. */
private val HeaderGap = 8.dp
