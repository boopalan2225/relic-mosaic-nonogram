package com.clevercorner.relic.review

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.ui.common.findActivity
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Shows the store review flow. One method, so a fake is one line. */
fun interface ReviewLauncher {
    /** [onFinished] runs however the flow ends; `true` when Play accepted the request. */
    fun launch(activity: Activity, onFinished: (requestSucceeded: Boolean) -> Unit)
}

/**
 * The real thing: Play's in-app review sheet.
 *
 * Play quietly shows nothing when the player has already reviewed or the
 * quota is spent, and reports success anyway -- by design, so apps cannot
 * detect and pester. A genuine error is simply dropped: sending the player
 * off to the store listing unasked would be exactly the nag this feature
 * exists to avoid.
 */
class PlayReviewLauncher : ReviewLauncher {

    override fun launch(activity: Activity, onFinished: (requestSucceeded: Boolean) -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) {
            onFinished(false)
            return
        }
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { request ->
                if (!request.isSuccessful || activity.isFinishing || activity.isDestroyed) {
                    onFinished(false)
                    return@addOnCompleteListener
                }
                runCatching {
                    manager.launchReviewFlow(activity, request.result)
                        .addOnCompleteListener { onFinished(true) }
                }.onFailure { onFinished(false) }
            }
        }.onFailure { onFinished(false) }
    }
}

/**
 * How long the celebration gets before the sheet slides over it. Long enough
 * for the reveal to land, short enough that the player has not yet moved on.
 */
private const val CELEBRATION_GRACE_MS = 1_400L

/**
 * Watches [prompter] and shows the review flow when it asks.
 *
 * Placed once at the root, not on each game screen: the request is raised by
 * a win on either board, and the Activity lookup, timing and "only once"
 * bookkeeping belong in one place. It also waits for the app to be in the
 * foreground, so a win that lands as the player switches away does not
 * spend the quota on a sheet nobody sees.
 */
@Composable
fun ReviewPromptEffect(
    prompter: ReviewPrompter,
    launcher: ReviewLauncher = remember { PlayReviewLauncher() },
) {
    val requested by prompter.requested.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(requested) {
        if (!requested || activity == null) return@LaunchedEffect
        delay(CELEBRATION_GRACE_MS)
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        launcher.launch(activity, prompter::onRequestHandled)
    }
}
