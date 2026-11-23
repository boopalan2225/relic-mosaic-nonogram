package com.clevercorner.relic.nudge

import android.content.Context
import com.clevercorner.relic.crash.CrashReporter
import com.clevercorner.relic.data.save.DailySaveRepository
import com.clevercorner.relic.data.save.NudgeRepository
import com.clevercorner.relic.data.save.NudgeState
import com.clevercorner.relic.domain.daily.dailyStreak
import com.clevercorner.relic.domain.nudge.ExpeditionFacts
import com.clevercorner.relic.domain.nudge.NudgeFacts
import com.clevercorner.relic.domain.nudge.NudgeKind
import com.clevercorner.relic.domain.nudge.NudgePolicy
import com.clevercorner.relic.ui.catalog.CatalogStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.time.Instant
import java.time.ZonedDateTime

/**
 * Local reminders, end to end, with no server and no network.
 *
 * The whole mechanism is one alarm:
 *
 *  - the player **leaves** the app: record it, and set an alarm for the hour
 *    of day they usually play ([NudgePolicy.nextCheck]);
 *  - the player **comes back**: cancel the alarm and withdraw any unread
 *    reminder. While the app is open there is nothing pending at all;
 *  - the alarm **fires**: look at the game as it is *now*, ask
 *    [NudgePolicy.decide], and either show one reminder or stay silent, then
 *    set the next alarm unless the comeback ladder is spent.
 *
 * Deciding at fire time rather than at schedule time is what keeps the words
 * true: the streak, the expedition and the day are all read fresh.
 *
 * The foreground and background hooks touch the alarm *synchronously* and
 * persist asynchronously. Two coroutines racing to cancel and schedule could
 * land in the wrong order and leave the app with no alarm; two cheap
 * system calls on the main thread cannot.
 *
 * @param isEnabled the player's switch, read synchronously; see `AppContainer.preferences`.
 */
class NudgeCoordinator(
    context: Context,
    private val repository: NudgeRepository,
    private val catalog: CatalogStore,
    private val dailySaves: DailySaveRepository,
    private val crashReporter: CrashReporter,
    private val scope: CoroutineScope,
    private val isEnabled: () -> Boolean,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private val appContext = context.applicationContext
    private val scheduler = NudgeScheduler(appContext)
    private val notifier = NudgeNotifier(appContext)

    /** The system will actually show a reminder right now. */
    fun notificationsAllowed(): Boolean = notifier.canPost()

    // ---- App lifecycle ---------------------------------------------------

    fun onForeground() {
        scheduler.cancel()
        notifier.dismiss()
        scope.launch { repository.recordActivity(clock.millis()) }
        // The permission can change while the app is away (system settings),
        // so every return to the front is a chance to notice a grant.
        syncNotificationPermission()
    }

    fun onBackground() {
        val now = zonedNow()
        if (isEnabled() && notifier.canPost()) scheduler.scheduleAt(NudgePolicy.nextCheck(now, now))
        scope.launch { repository.recordActivity(now.toInstant().toEpochMilli()) }
    }

    // ---- The player's switch and the permission --------------------------

    /**
     * Tells reminders what the system now says, so a *grant* switches them on.
     * Called on every return to the app, and right after a permission dialog
     * (which does not take the app to the background, so the first call alone
     * would miss it).
     */
    fun syncNotificationPermission() {
        scope.launch { repository.observeNotificationsAllowed(notifier.canPost()) }
    }

    suspend fun setEnabled(enabled: Boolean) {
        repository.setEnabled(enabled)
        if (!enabled) {
            scheduler.cancel()
            notifier.dismiss()
        }
    }

    /**
     * Whether it is time to ask for the notification permission.
     *
     * Only for someone who has restored a plot (they have a reason to come
     * back), who has not been asked, and who the system would otherwise
     * silence. Read once when the app opens rather than watched, so the
     * system dialog never lands on top of a celebration.
     */
    suspend fun shouldAskForPermission(): Boolean {
        val state = repository.state.first()
        if (!state.enabled || state.permissionAsked || notifier.canPost()) return false
        return catalog.state.first { !it.isLoading }.totalRestored > 0
    }

    suspend fun markPermissionAsked() = repository.markPermissionAsked()

    // ---- The alarm -------------------------------------------------------

    /** The alarm went off: maybe say something, then set the next one. */
    suspend fun onAlarm() {
        try {
            val state = repository.state.first()
            if (state.enabled) maybeNudge(state)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // A reminder that fails must not become a crash dialog for a player
            // who is not even in the app. Reported, then forgotten.
            crashReporter.recordException(failure)
        }
        scheduleNext()
    }

    /** After a reboot or an app update, which both clear every alarm. */
    suspend fun scheduleNext() {
        val state = repository.state.first()
        val worthWaking = state.enabled && notifier.canPost() &&
            state.lastActiveMillis > 0 && !NudgePolicy.isExhausted(state.lapseRungsSent)
        if (worthWaking) {
            scheduler.scheduleAt(NudgePolicy.nextCheck(state.lastActiveMillis.toZoned(), zonedNow()))
        }
    }

    private suspend fun maybeNudge(state: NudgeState) {
        val now = zonedNow()
        val facts = gatherFacts(state, now) ?: return
        val decision = NudgePolicy.decide(facts) ?: return
        val text = NudgeCopy.pick(decision.kind, state.nudgesSent)
        val args = NudgeArgs(facts.expedition?.title.orEmpty(), facts.streak)
        val shown = notifier.post(
            title = NudgeCopy.title(appContext, text, args),
            body = NudgeCopy.body(appContext, text, args),
        )
        if (shown) repository.recordSent(now.toInstant().toEpochMilli(), decision.lapseRung)
    }

    /** `null` when the game cannot be read, in which case saying nothing beats saying something wrong. */
    private suspend fun gatherFacts(state: NudgeState, now: ZonedDateTime): NudgeFacts? {
        val library = withTimeoutOrNull(CatalogWaitMillis) { catalog.state.first { !it.isLoading } }
        if (library == null || library.error != null) return null

        val completedDays = dailySaves.daily.first().records.mapTo(HashSet()) { it.scheduledEpochDay }
        val today = now.toLocalDate().toEpochDay()
        val current = library.current?.takeUnless { it.isComplete || !it.expedition.isPlayable }

        return NudgeFacts(
            now = now,
            lastActive = state.lastActiveMillis.takeIf { it > 0 }?.toZoned(),
            lastNudge = state.lastNudgeMillis.takeIf { it > 0 }?.toZoned(),
            lapseRungsSent = state.lapseRungsSent,
            streak = dailyStreak(completedDays, today).current,
            dailyDoneToday = today in completedDays,
            expedition = current?.let { ExpeditionFacts(it.expedition.title, it.restored, it.total) },
            plotsRestored = library.totalRestored,
        )
    }

    // ---- Debug -----------------------------------------------------------

    /**
     * Shows the [step]th line of the whole bank, in order: every kind, then
     * every variant, wrapping. For Settings' Developer Tools, so the copy can
     * be read on a real shade without waiting a week for the farewell.
     */
    fun debugPreview(step: Int) {
        val kinds = NudgeKind.entries
        val text = NudgeCopy.pick(kinds[step.mod(kinds.size)], step / kinds.size)
        val args = NudgeArgs(expeditionTitle = "Dolphins of the Courtyard", streak = 5)
        notifier.post(NudgeCopy.title(appContext, text, args), NudgeCopy.body(appContext, text, args))
    }

    private fun zonedNow(): ZonedDateTime = ZonedDateTime.now(clock)

    private fun Long.toZoned(): ZonedDateTime = Instant.ofEpochMilli(this).atZone(clock.zone)

    private companion object {
        /** Catalogue load is a few hundred milliseconds; a broadcast has about ten seconds in total. */
        const val CatalogWaitMillis = 5_000L
    }
}
