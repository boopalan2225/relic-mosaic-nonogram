package com.clevercorner.relic.data.save

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Collapses a burst of saves into one write.
 *
 * ## The problem it solves
 *
 * Both boards used to write on every single mark. Each write re-serialises
 * the *whole* save document -- every expedition's progress, every saved
 * board, the transaction ledger, every preference -- then fsyncs it and
 * renames it into place. A player dragging across a row could fire a dozen
 * of those in a second, and the document only gets bigger as they progress.
 * That is flash wear, battery and I/O contention bought with nothing: the
 * authoritative board already lives in memory, and the only moments that
 * genuinely must be durable are "the player left" and "the player finished",
 * both of which [flush] and the completion path handle explicitly.
 *
 * ## How it behaves
 *
 * Trailing edge, newest wins. [post] records the value and starts a quiet
 * period; anything posted during that window replaces it. When the window
 * closes, exactly one write happens, with the newest value.
 *
 * ## The two scopes, which is the part worth reading
 *
 * [scope] is the screen's (`viewModelScope`) and is cancelled the instant
 * the player navigates away -- which is precisely when an unwritten save
 * matters most. So [flush] deliberately writes on [flushScope], the
 * application-lifetime scope, where nothing is about to cancel it. A
 * debouncer that loses the last write is worse than no debouncer at all.
 */
class ThrottledSaver<T : Any>(
    private val scope: CoroutineScope,
    private val flushScope: CoroutineScope,
    private val quietPeriodMs: Long = DEFAULT_QUIET_PERIOD_MS,
    private val write: suspend (T) -> Unit,
) {

    private val pending = MutableStateFlow<T?>(null)

    init {
        scope.launch {
            while (isActive) {
                // Park until there is something to do; no polling.
                pending.filterNotNull().first()
                delay(quietPeriodMs)
                // Claim it. Null means flush() got there first, in which
                // case writing again would put older bytes over newer ones.
                val value = pending.getAndUpdate { null } ?: continue
                runCatching { write(value) }
            }
        }
    }

    /** Record [value] as the thing to save when the dust settles. */
    fun post(value: T) {
        pending.value = value
    }

    /**
     * Write anything outstanding now, on the application scope.
     *
     * Safe to call when nothing is pending, and safe to call from
     * `onCleared()` -- which is the whole reason it exists.
     */
    fun flush() {
        val value = pending.getAndUpdate { null } ?: return
        flushScope.launch { write(value) }
    }

    /**
     * Throw away anything outstanding.
     *
     * For when a later, more authoritative write has already superseded it:
     * completing a puzzle stores the result and discards the working board,
     * so a queued copy of that board must not land afterwards and resurrect it.
     */
    fun cancelPending() {
        pending.value = null
    }

    private companion object {
        /**
         * Long enough to swallow a drag, short enough that a player who
         * kills the app from the recents screen mid-thought loses at most a
         * couple of marks.
         */
        const val DEFAULT_QUIET_PERIOD_MS = 400L
    }
}
