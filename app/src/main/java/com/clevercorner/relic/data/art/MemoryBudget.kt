package com.clevercorner.relic.data.art

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.getSystemService

/**
 * How much memory this device can reasonably be asked to spend on pictures.
 *
 * The caches used to carry one hardcoded budget, which quietly assumed every
 * phone is the reviewer's phone. A 512 MB Android Go device and a 16 GB
 * flagship were asked to hold exactly the same 4 MiB of thumbnails on top of
 * a 6.3 MiB artwork -- a rounding error on one and a meaningful share of the
 * whole heap on the other. The device that suffers is also the one whose
 * owner is least able to replace it.
 *
 * [ActivityManager.getMemoryClass] is the number to use: it is the per-app
 * heap limit in MB that this device actually enforces, not the total RAM
 * fitted. A share of the thing being rationed beats a guess at the thing
 * that implies it.
 */
internal fun Context.thumbnailBudgetBytes(): Int {
    val manager = getSystemService<ActivityManager>() ?: return DefaultBudgetBytes
    // Go devices and anything the platform considers memory-constrained get
    // the floor, whatever their heap limit happens to claim.
    if (manager.isLowRamDevice) return MinimumBudgetBytes

    val heapBytes = manager.memoryClass.toLong() * 1024L * 1024L
    val share = (heapBytes * BudgetShareNumerator / BudgetShareDenominator).toInt()
    return share.coerceIn(MinimumBudgetBytes, MaximumBudgetBytes)
}

/**
 * An eighth of the app's heap allowance.
 *
 * Thumbnails are a convenience cache, not the app's reason for existing:
 * the board, the save and the full artwork all have a stronger claim. An
 * eighth is generous enough that scrolling the Museum never re-decodes, and
 * small enough that it is never the reason an allocation fails.
 */
private const val BudgetShareNumerator = 1L
private const val BudgetShareDenominator = 8L

/** Roughly a screenful of cards. Below this the cache stops being a cache. */
private const val MinimumBudgetBytes = 2 * 1024 * 1024

/** Past this, more cache buys nothing: there are only 14 expeditions to show. */
private const val MaximumBudgetBytes = 12 * 1024 * 1024

/** Used only when there is no `ActivityManager` to ask, which is previews. */
private const val DefaultBudgetBytes = 4 * 1024 * 1024
