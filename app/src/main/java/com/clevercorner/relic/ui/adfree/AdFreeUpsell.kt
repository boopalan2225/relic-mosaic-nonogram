package com.clevercorner.relic.ui.adfree

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.clevercorner.relic.analytics.AnalyticsTracker
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.data.purchase.PurchaseGateway
import com.clevercorner.relic.data.purchase.PurchaseResult
import com.clevercorner.relic.data.save.AdFreeRepository
import com.clevercorner.relic.data.save.DeviceClock
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.AdPack
import com.clevercorner.relic.domain.model.ClockReading
import com.clevercorner.relic.domain.model.PassDeadline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the paywall is in its life. */
enum class UpsellPhase { IDLE, PURCHASING, UNAVAILABLE }

/**
 * The ad-free paywall's state, and the one door every "go ad-free" button
 * walks through.
 *
 * App-wide, like the rewarded-ad controller: the Settings card, the switch,
 * the timer pills and the two refill dialogs all want to open the *same*
 * paywall, and none of them should need to know how a purchase works. They
 * call [open]; this does the rest -- for both roads: the permanent purchase
 * and ad-free time earned by watching ads.
 *
 * ### One instance per ownership state
 *
 * [ProvideAdFreeUpsell] builds a new one whenever [owned] flips. That is
 * deliberate: the moment the purchase lands, the old instance -- and with it
 * the open paywall -- is simply gone, with no "close it now" code to forget.
 *
 * @param scope outlives any screen, so a granted purchase is always written
 *   even if the player leaves or rotates mid-flow.
 */
@Stable
class AdFreeUpsell(
    val owned: Boolean,
    private val repository: AdFreeRepository,
    private val gateway: PurchaseGateway,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
    private val clock: DeviceClock,
    /**
     * The Activity to host Play's purchase sheet on, read at the moment of
     * purchase rather than held: this object outlives configuration changes
     * and a captured Activity would be a leak with a stale window.
     */
    private val host: () -> Activity? = { null },
) {
    /** Where the paywall was opened from, or `null` while it is closed. */
    var origin: String? by mutableStateOf(null)
        private set

    var phase: UpsellPhase by mutableStateOf(UpsellPhase.IDLE)
        private set

    /** Opened because ad-free time just ran out, so the copy says so. */
    var timeIsUp: Boolean by mutableStateOf(false)
        private set

    /** The pack being watched ad by ad, or `null` when none is under way. */
    var pack: AdPack? by mutableStateOf(null)
        private set

    /** Ads of [pack] already watched. */
    var packAdsWatched: Int by mutableIntStateOf(0)
        private set

    /** When banked ad-free time runs out. Kept current by [ProvideAdFreeUpsell]. */
    internal var passDeadline: PassDeadline by mutableStateOf(PassDeadline.NONE)

    /**
     * The clock as of its last [tick], not as of this instant: a state that
     * changed every frame would recompose everything that reads the time left.
     * It moves every [TickMillis] while time is banked, which is as fresh as
     * a "minutes left" label needs to be.
     */
    private var now: ClockReading by mutableStateOf(clock.read())

    /** Catches the displayed time up with the clock. */
    internal fun tick() {
        now = clock.read()
    }

    /** Ad-free seconds left, as of the last tick. Zero when none. */
    val passSecondsLeft: Int get() = passDeadline.secondsLeft(now)

    /** The store's price for this player, or `null` until it has said. */
    val priceLabel: String? get() = gateway.priceLabel

    val isOpen: Boolean get() = origin != null

    /** Whether [candidate] still fits under the cap, as of the last tick. */
    fun canTake(candidate: AdPack): Boolean = passDeadline.canTake(candidate, now)

    /** Something can still be earned: the smallest pack fits, or one is half-watched. */
    val canEarn: Boolean get() = pack != null || canTake(AdFreePerks.Packs.first())

    /** Opens the paywall. A no-op for someone who already owns it. */
    fun open(origin: String) {
        if (owned || isOpen) return
        this.origin = origin
        timeIsUp = false
        phase = UpsellPhase.IDLE
        resetPack()
        analytics.log(Events.adFreePaywallShown(origin))
    }

    /** The banked time has just run out: the best moment to offer the permanent version. */
    internal fun openTimeIsUp() {
        if (owned || isOpen) return
        analytics.log(Events.adFreePassExpired())
        open(TIME_IS_UP_ORIGIN)
        timeIsUp = true
    }

    /** Closes it -- but never mid-purchase, when "closed" would be a lie. */
    fun dismiss() {
        if (phase == UpsellPhase.PURCHASING) return
        origin = null
        timeIsUp = false
        phase = UpsellPhase.IDLE
        // Whatever was earned stays banked; only the *progress* towards a
        // pack's bonus is dropped.
        resetPack()
    }

    fun buy() {
        val from = origin ?: return
        if (phase == UpsellPhase.PURCHASING) return
        val activity = host()
        if (activity == null) {
            // No window to put the store sheet on. Nothing was charged.
            phase = UpsellPhase.UNAVAILABLE
            return
        }
        phase = UpsellPhase.PURCHASING
        scope.launch {
            val result = try {
                gateway.buyAdFree(activity)
            } catch (cancelled: CancellationException) {
                withContext(Dispatchers.Main.immediate) { phase = UpsellPhase.IDLE }
                throw cancelled
            } catch (_: Throwable) {
                PurchaseResult.UNAVAILABLE
            }
            analytics.log(Events.adFreePurchaseResult(from, result.name.lowercase()))
            when (result) {
                // Closing is left to ownership flipping; see the class doc.
                PurchaseResult.PURCHASED -> repository.grant()
                PurchaseResult.CANCELLED -> withContext(Dispatchers.Main.immediate) {
                    phase = UpsellPhase.IDLE
                }
                PurchaseResult.UNAVAILABLE -> withContext(Dispatchers.Main.immediate) {
                    phase = UpsellPhase.UNAVAILABLE
                }
            }
        }
    }

    /** Commits to [chosen], so the paywall can show "ad 2 of 3" between the ads. */
    fun startPack(chosen: AdPack) {
        if (phase == UpsellPhase.PURCHASING) return
        pack = chosen
        packAdsWatched = 0
    }

    /**
     * One ad of the pack was watched to the end. Called from a *verified*
     * ad completion only.
     *
     * Every ad banks [AdFreePerks.PassMinutesPerAd] straight away; the one
     * that finishes the pack adds its bonus. So the pack in progress can be
     * abandoned at any point without losing what was already earned, and the
     * paywall stays open so a player can chain the next ad.
     */
    fun onAdWatched() {
        val from = origin ?: return
        val current = pack ?: AdFreePerks.Packs.first()
        val watched = packAdsWatched + 1
        val finished = watched >= current.ads
        val minutes = AdFreePerks.PassMinutesPerAd + if (finished) current.bonusMinutes else 0
        if (finished) resetPack() else packAdsWatched = watched
        scope.launch {
            if (repository.grantPassMinutes(minutes)) analytics.log(Events.adFreePassEarned(from, minutes))
        }
    }

    private fun resetPack() {
        pack = null
        packAdsWatched = 0
    }

    internal companion object {
        const val TIME_IS_UP_ORIGIN = "time_is_up"

        /** How often the displayed time left catches up with the clock. */
        const val TickMillis = 15_000L
    }
}

/** The app-wide paywall. The default is inert, so a preview or a test needs no setup. */
val LocalAdFreeUpsell = staticCompositionLocalOf<AdFreeUpsell?> { null }

/**
 * Provides the paywall to everything below it, hosts the dialog itself once
 * at the root -- so a button deep inside a refill dialog can open it on top
 * without owning any of it -- and keeps the ad-free clock honest.
 *
 * @param passActive whether time is banked right now. Only decides whether
 *   the display ticks; the expiry watcher runs for every non-owner.
 */
@Composable
fun ProvideAdFreeUpsell(
    owned: Boolean,
    passActive: Boolean,
    repository: AdFreeRepository,
    gateway: PurchaseGateway,
    analytics: AnalyticsTracker,
    scope: CoroutineScope,
    clock: DeviceClock,
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current
    val upsell = remember(owned, activity) {
        AdFreeUpsell(owned, repository, gateway, analytics, scope, clock) { activity }
    }
    LaunchedEffect(upsell) {
        repository.passDeadline.collect {
            upsell.passDeadline = it
            upsell.tick()
        }
    }
    PassClockTick(active = passActive && !owned, upsell = upsell)
    // An owner's leftover time is left alone: nothing to protect, and it is
    // there if the purchase is ever lost.
    if (!owned) PassExpiryWatcher(repository = repository, clock = clock, onTimeIsUp = upsell::openTimeIsUp)

    CompositionLocalProvider(LocalAdFreeUpsell provides upsell) {
        content()
        if (upsell.isOpen) AdFreePaywallDialog(upsell)
    }
}

/**
 * Keeps [AdFreeUpsell.nowMs] close to the real clock while time is banked and
 * the app is on screen, so "42m left" counts down. Nothing runs while the app
 * is in the background -- the *time* keeps burning there, but there is nobody
 * to show it to.
 */
@Composable
private fun PassClockTick(active: Boolean, upsell: AdFreeUpsell) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(active, lifecycle) {
        if (!active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                upsell.tick()
                delay(AdFreeUpsell.TickMillis)
            }
        }
    }
}

/**
 * Notices the moment banked time runs out, and says so once.
 *
 * The time is a deadline on the device's monotonic clock, so it runs out
 * whether or not the app is open -- ad-free time is a head start to play with,
 * not a coupon to leave in a drawer -- and moving the phone's date does not
 * move it. That means two ways to find it spent:
 *
 * - **In the app, as it happens:** waits until the moment, clears the time
 *   (which is the write that brings the banner back) and raises the time-up
 *   prompt, the best moment to offer the permanent version.
 * - **Already over on return:** clears it quietly. That covers a pass that ran
 *   out while the app was away *and* one left over from before a reboot. A
 *   paywall thrown at someone opening the game after a break is a bad
 *   welcome; the banner coming back says everything the prompt would.
 *
 * Re-checks the clock at least every [RecheckMillis] rather than trusting one
 * long sleep: coroutine delays do not count time the device spends in deep
 * sleep, the monotonic clock does.
 */
@Composable
private fun PassExpiryWatcher(repository: AdFreeRepository, clock: DeviceClock, onTimeIsUp: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            repository.passDeadline.collectLatest { deadline ->
                if (!deadline.isStored) return@collectLatest
                var watchedItRunOut = false
                while (true) {
                    val left = deadline.msLeft(clock.read())
                    if (left <= 0L) {
                        // Clearing the time is a write, and that write makes
                        // `passDeadline` emit "none" -- which cancels *this very
                        // block* via collectLatest before it has resumed. Left
                        // cancellable, the prompt was silently skipped. Settling
                        // and saying so are one uninterruptible step.
                        withContext(NonCancellable) {
                            if (repository.settleExpired() && watchedItRunOut) onTimeIsUp()
                        }
                        return@collectLatest
                    }
                    watchedItRunOut = true
                    delay(minOf(left, RecheckMillis))
                }
            }
        }
    }
}

private const val RecheckMillis = 60_000L

/** The pass minutes banked, rounded up so "1 second left" never reads "0 min". */
fun passMinutesLeft(seconds: Int): Int = (seconds + 59) / 60
