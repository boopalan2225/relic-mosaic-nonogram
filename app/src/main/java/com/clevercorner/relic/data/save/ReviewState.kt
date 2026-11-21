package com.clevercorner.relic.data.save

import kotlinx.serialization.Serializable

/**
 * Everything remembered about asking for a store review.
 *
 * Four small numbers, on purpose: anything richer (timestamps per ask,
 * sentiment) would be data we are not allowed to act on anyway. See
 * `ReviewPolicy` for why. Lives in `data.save` because it is part of the save
 * file, and so rides on the same R8 serializer rules as the rest of it.
 */
@Serializable
data class ReviewState(
    /** Levels in a row that ended well. Any rough patch sends it back to zero. */
    val winStreak: Int = 0,
    /** Every level or dig finished, happily or not: how long they have really played. */
    val levelsCleared: Int = 0,
    /** How many times the review sheet has been requested. */
    val timesAsked: Int = 0,
    /** [levelsCleared] at the last request, so a "no thanks" buys real quiet. */
    val levelsAtLastAsk: Int = 0,
)
