package com.clevercorner.relic

import android.os.Bundle
import android.os.SystemClock
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.nudge.ReminderPermissionEffect
import com.clevercorner.relic.ui.RelicNavHost
import com.clevercorner.relic.ui.adfree.ProvideAdFreeUpsell
import com.clevercorner.relic.ui.common.ProvideFeedback
import com.clevercorner.relic.ui.common.ProvideWallet
import com.clevercorner.relic.ui.common.SaveRecoveryNotice
import com.clevercorner.relic.ui.common.EnsureAdsSdkStarted
import com.clevercorner.relic.ui.common.ProvideInterstitialAds
import com.clevercorner.relic.ui.common.ProvideRewardedAds
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.update.ProvideAppUpdates
import com.clevercorner.relic.review.ReviewPromptEffect
import kotlinx.coroutines.flow.StateFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super.onCreate, as the splash library requires.
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Transparent system bars. Home paints a sky behind the status bar
        // and a stone pathway behind the gesture bar; a scrim at either end
        // would cut the scene off with a grey stripe.
        enableEdgeToEdge()

        val container = (application as RelicApplication).container
        splash.keepOnScreenUntil(container.homeReady)
        splash.popAndFade()
        container.playGames.checkSignedIn(this)
        // Before the first ad request and before the first report: outside
        // the EEA and the UK this shows nothing and resolves immediately.
        container.consent.gather(this)
        // The reminder alarm exists only while the app is away: cancelled on
        // entry, set on exit. onStart/onStop rather than onResume/onPause so a
        // permission dialog or a system sheet does not count as leaving.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                container.nudges.onForeground()
                // Whenever the app comes to the front: also how an update that
                // finished downloading while it was away becomes "ready".
                container.appUpdates.refresh()
                // And how a purchase made elsewhere, a refund, or a restore
                // onto a new device all arrive. Play is the authority; this
                // is the app asking it. Costs nothing when nothing changed.
                container.entitlements?.sync()
            }
            override fun onStop(owner: LifecycleOwner) = container.nudges.onBackground()
        })

        setContent {
            // Null only until the save file has been read once -- time the
            // splash is still covering. Composing nothing until then is what
            // lets every screen below trust its preferences on frame one,
            // instead of rendering a guessed theme or ad slot and flipping.
            val preferences by container.preferences.collectAsStateWithLifecycle()
            val adsPermitted by container.consent.canRequestAds.collectAsStateWithLifecycle()
            val current = preferences
            if (current != null) {
                // From here on the app paints every pixel itself, so the window's
                // own background is a full-screen layer drawn and then covered on
                // every frame: pure overdraw, and on a mid-range GPU a measurable
                // part of every frame's cost. It is still there for the splash and
                // the first frame (that is what it is for); it is removed once there
                // is real content over it. Keyed on Unit: once, not per recomposition.
                LaunchedEffect(Unit) { window.setBackgroundDrawable(null) }
                RelicTheme(themeMode = current.themeMode) {
                    SystemBarIcons(dark = RelicTheme.isDark)
                    EnsureAdsSdkStarted(permitted = adsPermitted)

                    // One rewarded-ad controller for the whole app, stocked in
                    // the background, so a dialog opens with its ad already
                    // in hand instead of fetching it in front of the player.
                    // It is always on for the player, but not ahead of consent.
                    // The interstitial is the same idea for the break between
                    // levels, and is the one that follows the ad-free state;
                    // both report to one pacer so they never stack.
                    ProvideRewardedAds(
                        permitted = adsPermitted,
                        analytics = container.telemetry.analytics,
                        pacer = container.interstitials,
                    ) {
                        ProvideInterstitialAds(
                            enabled = current.adsEnabled && adsPermitted,
                            analytics = container.telemetry.analytics,
                            pacer = container.interstitials,
                            // Never stack an ad on the rating sheet.
                            reviewPending = { container.reviews.requested.value },
                        ) {
                            // No Scaffold. Every screen below either insets itself or
                            // deliberately bleeds past the bars -- see RelicNavHost.
                            // The wallet and the ad-free paywall sit inside both ad
                            // providers: every refill dialog and every "go ad-free"
                            // button shares one instance of each.
                            ProvideWallet(
                                repository = container.wallet,
                                analytics = container.telemetry.analytics,
                            ) {
                                ProvideAdFreeUpsell(
                                    owned = current.adFreeOwned,
                                    passActive = current.passActive,
                                    repository = container.adFree,
                                    gateway = container.purchases,
                                    analytics = container.telemetry.analytics,
                                    scope = container.background,
                                    clock = container.clock,
                                ) {
                                    ProvideFeedback {
                                        ProvideAppUpdates(container.appUpdates) {
                                            RelicNavHost(container = container, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Once, at the root: a win on either board can raise it.
                    ReviewPromptEffect(container.reviews)
                    // Also once, at the root: the save is read before any
                    // screen exists, so the apology cannot belong to one.
                    SaveRecoveryNotice(container.saveRecovery)
                    // Once per cold start, never mid-play.
                    ReminderPermissionEffect(container.nudges)
                }
            }
        }
    }
}

/**
 * Holds the splash until [ready], so the player goes from the splash straight
 * to a finished Home rather than to a spinner and a page assembling itself.
 *
 * The condition is re-evaluated before every frame the system would draw.
 * [SplashCeilingMillis] guarantees it can never hang: if startup is somehow
 * slow or failing, Home's own loading and error states take over, exactly as
 * they did before there was a gate at all. On a configuration change [ready]
 * is already true, so a rotation never shows the splash again.
 */
private fun SplashScreen.keepOnScreenUntil(ready: StateFlow<Boolean>) {
    val shownAt = SystemClock.uptimeMillis()
    setKeepOnScreenCondition {
        !ready.value && SystemClock.uptimeMillis() - shownAt < SplashCeilingMillis
    }
}

/** The longest the splash may wait for Home. Generous for a cold start; never a hang. */
private const val SplashCeilingMillis = 1_500L

/**
 * The hand-over from splash to Home: the medallion swells a little as the
 * whole splash fades, so the app opens *into* Home rather than cutting to it.
 *
 * Home is already drawn underneath (the splash is held until it is), so this
 * is only a veil lifting -- it adds no wait. A view animator rather than a
 * hand-rolled clock, so the system's "remove animations" setting turns it
 * into a plain cut for the people who asked for that.
 *
 * `remove()` is mandatory: once an exit listener is set the system no longer
 * dismisses the splash itself, and a forgotten call leaves it up for good.
 */
private fun SplashScreen.popAndFade() {
    setOnExitAnimationListener { splash ->
        splash.iconView.animate()
            .scaleX(SplashPopScale)
            .scaleY(SplashPopScale)
            .setDuration(SplashExitMillis)
            .setInterpolator(DecelerateInterpolator())
            .start()
        splash.view.animate()
            .alpha(0f)
            .setDuration(SplashExitMillis)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { splash.remove() }
            .start()
    }
}

/** How long the splash takes to lift. Short: it is a flourish, not a feature. */
private const val SplashExitMillis = 320L

/** How far the medallion swells while it fades. Enough to feel, not enough to read as a zoom. */
private const val SplashPopScale = 1.2f

/**
 * Tints the status and gesture bar glyphs to suit the resolved theme.
 *
 * Driven by Relic's own theme rather than the system's, because the user can
 * force Light while the phone is in Dark. Both bars sit on the app's own
 * painting, so the clock follows the paint, not the OS.
 */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return

    SideEffect {
        val window = (view.context as android.app.Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
