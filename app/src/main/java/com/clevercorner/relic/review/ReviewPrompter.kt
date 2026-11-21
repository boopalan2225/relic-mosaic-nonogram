package com.clevercorner.relic.review

import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.data.save.ReviewRepository
import com.clevercorner.relic.data.save.ReviewState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps the win streak current and raises a flag when [ReviewPolicy] says the
 * moment is right.
 *
 * Sits between gameplay and the Android review API so neither the expedition
 * board nor the Daily Dig grows its own copy of the rules, and so the rules
 * themselves stay in a pure object. Both entry points are fire-and-forget:
 * gameplay never waits on a disk write for the sake of a rating prompt.
 */
class ReviewPrompter(
    private val repository: ReviewRepository,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
) {
    private val _requested = MutableStateFlow(false)

    /** True while a review flow is waiting for the UI to launch it. */
    val requested: StateFlow<Boolean> = _requested.asStateFlow()

    /** A level or dig was finished. [happy] is [ReviewPolicy.isHappyWin]'s verdict. */
    fun onFinished(happy: Boolean) {
        scope.launch {
            var after = ReviewState()
            var asked = false
            repository.update { state ->
                val next = if (happy) ReviewPolicy.afterHappyWin(state) else ReviewPolicy.afterRoughWin(state)
                after = next
                asked = ReviewPolicy.shouldAsk(next)
                if (asked) ReviewPolicy.afterAsk(next) else next
            }
            if (asked) {
                analytics.log(Events.reviewPromptRequested(after.levelsCleared, after.winStreak))
                _requested.value = true
            }
        }
    }

    /** Hearts ran out, the level was restarted, or the player walked away from it. */
    fun onFrustrated() {
        scope.launch { repository.update(ReviewPolicy::afterFrustration) }
    }

    /**
     * The UI has launched the flow (or tried to). Lowers the flag either way:
     * Play reports "success" even when it chose to show nothing, by design,
     * so there is nothing more to learn and nothing to retry.
     */
    fun onRequestHandled(launched: Boolean) {
        _requested.value = false
        analytics.log(if (launched) Events.reviewPromptLaunched() else Events.reviewPromptFailed())
    }
}
