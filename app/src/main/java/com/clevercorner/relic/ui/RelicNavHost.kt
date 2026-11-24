package com.clevercorner.relic.ui

import android.os.Bundle
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.analytics.AnalyticsEvent
import com.clevercorner.relic.analytics.Events
import com.clevercorner.relic.ui.catalog.ArchiveScreen
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.CategoriesScreen
import com.clevercorner.relic.ui.catalog.CategoryExpeditionsScreen
import com.clevercorner.relic.ui.daily.DailyDigScreen
import com.clevercorner.relic.ui.daily.DailyDigViewModel
import com.clevercorner.relic.ui.daily.DailyCalendarScreen
import com.clevercorner.relic.ui.daily.DailyCalendarViewModel
import com.clevercorner.relic.ui.catalog.ExpeditionCompleteScreen
import com.clevercorner.relic.ui.catalog.MuseumScreen
import com.clevercorner.relic.data.art.ChromeAssets
import com.clevercorner.relic.data.art.LocalChromeCache
import com.clevercorner.relic.data.save.Preferences
import com.clevercorner.relic.ui.common.AdBanner
import com.clevercorner.relic.ui.common.rememberAdBannerHeight
import com.clevercorner.relic.ui.common.LocalAdsEnabled
import com.clevercorner.relic.ui.adfree.LocalAdFreeUpsell
import com.clevercorner.relic.ui.common.LocalAmbientMotionAllowed
import com.clevercorner.relic.ui.common.findActivity
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.coins.CoinsScreen
import com.clevercorner.relic.ui.coins.CoinsViewModel
import com.clevercorner.relic.ui.home.HomeScreen
import com.clevercorner.relic.ui.map.ExpeditionMapScreen
import com.clevercorner.relic.ui.map.ExpeditionMapViewModel
import com.clevercorner.relic.ui.puzzle.PuzzleScreen
import com.clevercorner.relic.ui.puzzle.PuzzleViewModel
import com.clevercorner.relic.nudge.rememberRemindersToggle
import com.clevercorner.relic.ui.settings.AboutScreen
import com.clevercorner.relic.ui.settings.LegalScreen
import com.clevercorner.relic.ui.settings.PrivacyPolicy
import com.clevercorner.relic.ui.settings.TermsOfService
import com.clevercorner.relic.ui.tutorial.TutorialScreen
import com.clevercorner.relic.ui.settings.DebugExpeditionState
import com.clevercorner.relic.ui.settings.SettingsProgress
import com.clevercorner.relic.ui.settings.SettingsScreen
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val CATEGORY = "category/{categoryId}"
    const val MUSEUM = "museum"
    const val COINS = "coins"
    const val DAILY_DIG = "daily_dig"
    const val DAILY_CALENDAR = "daily_calendar"
    const val ARCHIVE = "archive"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    const val TERMS = "terms"
    const val TUTORIAL = "tutorial"
    const val MAP = "map/{expeditionId}"
    const val PUZZLE = "puzzle/{expeditionId}/{plotIndex}"
    const val EXHIBIT = "exhibit/{expeditionId}"
    const val COMPLETE = "complete/{expeditionId}"

    fun category(id: String) = "category/$id"
    fun map(id: String) = "map/$id"
    fun puzzle(id: String, plotIndex: Int) = "puzzle/$id/$plotIndex"
    fun exhibit(id: String) = "exhibit/$id"
    fun complete(id: String) = "complete/$id"
}

private const val RESTORED_KEY = "relic.plotRestored"
private const val ARG_EXPEDITION = "expeditionId"
private const val ARG_PLOT = "plotIndex"
private const val ARG_CATEGORY = "categoryId"

/**
 * The whole flow.
 *
 * ```
 * Home (current expedition) -> Map -> Puzzle -> Map -> Complete -> Museum
 * Home -> "Daily Dig" door
 * Home -> "Museum" door -> Exhibit
 * Settings is reached from a gear icon on Home, Museum, Map and Puzzle.
 * ```
 *
 * **There is no bottom tab bar.** It was four tabs deep for an app with one
 * real loop; the two destinations worth promoting are now the two painted
 * doors on Home, and everything else is a drill-down that the system back
 * gesture and a single Home control can get out of.
 *
 * **Every screen below Home draws a back control**, and the system back
 * gesture does the same thing. That is not a duplicate: under gesture
 * navigation the system's version is invisible, and an edge swipe is not a
 * gesture everyone can make. See
 * [com.clevercorner.relic.ui.common.BackButton], which also records why the
 * earlier "back is the gesture's job, no screen draws its own" rule was
 * wrong.
 *
 * **Home is only drawn where Back would not already go there.** It exists
 * to escape a deep drill in one tap, so on a screen opened directly from
 * Home it would be a second button doing the first one's job. [homeAction]
 * decides this per screen from the actual back stack rather than from a
 * hand-maintained list of which screens are "deep".
 */
@Composable
fun RelicNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    // A theme change shows the other theme's artwork, which startup
    // deliberately did not decode (see `ChromeAssets`). Prewarm it here, off
    // the main thread, so only the screen on display at the moment of the
    // switch pays a decode -- not every screen visited after it. On first
    // composition this is a no-op: every id is already resident.
    val dark = RelicTheme.isDark
    LaunchedEffect(dark) {
        container.chrome.prewarm(ChromeAssets.home(dark))
        container.chrome.prewarm(ChromeAssets.beyondHome(dark), background = true)
    }

    // Provided at the root so the chrome cache outlives every screen in the
    // graph. Anything scoped lower would be thrown away on navigation,
    // which is the exact behaviour `ChromeImageCache` exists to replace.
    CompositionLocalProvider(LocalChromeCache provides container.chrome) {
        RelicNavGraph(container, modifier)
    }
}

@Composable
private fun RelicNavGraph(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val analytics = container.telemetry.analytics

    // Compose navigation is one Activity, so Firebase's automatic screen
    // tracking would see exactly one screen forever. This is the whole of
    // the replacement: every destination, tracked in one place, which is
    // what makes "where do players go, and in what order" answerable.
    //
    // A listener rather than an effect keyed on the back stack entry state:
    // that state settles over a couple of frames at startup and logged Home
    // twice. The listener fires once per real navigation, and Map -> Puzzle ->
    // Map still counts the second Map visit.
    DisposableEffect(navController, analytics) {
        val listener = NavController.OnDestinationChangedListener { _, destination, arguments ->
            analytics.log(screenView(destination, arguments))
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    // Navigation is motion too. Everything decorative in this app already
    // honours the system "remove animations" switch (see `Motion.kt`); the
    // transitions between screens were the one place still ignoring it.
    val animate = rememberMotionEnabled()

    // Pop everything back to the start destination rather than pushing a
    // second Home on top of the stack -- otherwise "Home" would grow the back
    // stack, and the gesture would walk the player back down into the drill
    // they just escaped.
    val goHome: () -> Unit = {
        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
            launchSingleTop = true
        }
    }

    val goBack: () -> Unit = { navController.popBackStack() }

    // Home earns its 44dp only when it would do something Back does not.
    // Read from the live back stack, so Settings shows it when reached from
    // a puzzle three levels down and hides it when reached from Home --
    // the same screen, honestly labelled either way.
    val homeAction: () -> (() -> Unit)? = {
        goHome.takeIf {
            navController.previousBackStackEntry?.destination?.route != Routes.HOME
        }
    }

    // No `background` here, on purpose. It used to paint the app's paper under
    // everything "before the insets are applied", but every destination is a
    // `fillMaxSize` opaque box *inside* this one (see the screen shell below),
    // so it already covers the strips behind the system bars -- this fill was
    // drawn on every frame and then painted over, which is pure overdraw. The
    // ad rail paints its own opaque colour, so nothing shows through there.
    Box(modifier) {
        // The Settings switch, read in this scope and not the `NavHost`
        // builder's, so that builder captures no preference values and is
        // not rebuilt every time one changes.
        val adsEnabled = LocalAdsEnabled.current

        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            // Always the whole window, never shrunk to make room for the ad
            // rail: see the rail below and [screen].
            modifier = Modifier.fillMaxSize(),
            enterTransition = if (animate) ScreenTransitions.enter else ScreenTransitions.None.enter,
            exitTransition = if (animate) ScreenTransitions.exit else ScreenTransitions.None.exit,
            popEnterTransition =
                if (animate) ScreenTransitions.popEnter else ScreenTransitions.None.enter,
            popExitTransition =
                if (animate) ScreenTransitions.popExit else ScreenTransitions.None.exit,
        ) {
            screen(Routes.HOME, bleeds = true) {
                HomeScreen(
                    viewModel = catalogViewModel(container),
                    onOpenExpedition = { navController.navigate(Routes.map(it)) },
                    onViewInMuseum = { navController.navigate(Routes.exhibit(it)) },
                    onDailyDig = { navController.navigate(Routes.DAILY_DIG) },
                    onMuseum = { navController.navigate(Routes.MUSEUM) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                )
            }

            screen(Routes.CATEGORIES) {
                CategoriesScreen(
                    viewModel = catalogViewModel(container),
                    onOpenCategory = { navController.navigate(Routes.category(it.id)) },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            screen(
                route = Routes.CATEGORY,
                arguments = listOf(navArgument(ARG_CATEGORY) { type = NavType.StringType }),
            ) { entry ->
                val categoryId = requireNotNull(entry.arguments?.getString(ARG_CATEGORY))
                CategoryExpeditionsScreen(
                    viewModel = catalogViewModel(container),
                    categoryId = categoryId,
                    onOpenExpedition = { navController.navigate(Routes.map(it)) },
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            screen(Routes.MUSEUM) {
                MuseumScreen(
                    viewModel = catalogViewModel(container),
                    onOpenMap = { navController.navigate(Routes.map(it)) },
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    onBack = goBack,
                    onHome = homeAction(),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            screen(Routes.DAILY_DIG, bleeds = true) {
                DailyDigScreen(
                    viewModel = viewModel(factory = DailyDigViewModel.factory(container)),
                    artwork = container.artwork,
                    // Same contract as the puzzle screen: the ad rail below
                    // carries the gesture-bar clearance when it is there.
                    reservesNavigationBarSpace = !container.currentPreferences().adsEnabled,
                    onBack = goBack,
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onCalendar = { navController.navigate(Routes.DAILY_CALENDAR) },
                )
            }

            screen(Routes.DAILY_CALENDAR) {
                DailyCalendarScreen(
                    viewModel = viewModel(factory = DailyCalendarViewModel.factory(container)),
                    artwork = container.artwork,
                    onBack = goBack,
                )
            }

            screen(Routes.ARCHIVE) {
                ArchiveScreen(
                    viewModel = catalogViewModel(container),
                    onBack = goBack,
                    onHome = homeAction(),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            screen(Routes.SETTINGS, bleeds = true) {
                val preferences = container.currentPreferences()
                val catalogState by catalogViewModel(container).state.collectAsStateWithLifecycle()
                val playGamesStatus by container.playGames.status.collectAsStateWithLifecycle()
                val studioApps by container.studioApps.apps.collectAsStateWithLifecycle()
                val upsell = LocalAdFreeUpsell.current
                val activity = LocalContext.current.findActivity()
                val privacyOptionsRequired by container.consent.privacyOptionsRequired
                    .collectAsStateWithLifecycle()
                // Picks up a sign-in that happened outside the app since launch.
                LaunchedEffect(activity) { activity?.let(container.playGames::checkSignedIn) }
                val reminders = rememberRemindersToggle(
                    reminders = container.nudges,
                    enabled = preferences.remindersEnabled,
                    onEnabledChange = { enabled ->
                        scope.launch { container.nudges.setEnabled(enabled) }
                        analytics.log(Events.settingChanged("reminders", enabled))
                    },
                )
                var reminderPreviewStep by remember { mutableIntStateOf(0) }
                SettingsScreen(
                    themeMode = preferences.themeMode,
                    onThemeModeChange = { mode ->
                        scope.launch { container.saves.setThemeMode(mode) }
                        analytics.log(Events.settingChanged("theme", mode.name.lowercase()))
                    },
                    solidFillMode = preferences.solidFillMode,
                    onSolidFillModeChange = { enabled ->
                        scope.launch { container.saves.setSolidFillMode(enabled) }
                        analytics.log(Events.settingChanged("solid_fill", enabled))
                    },
                    soundEnabled = preferences.soundEnabled,
                    onSoundEnabledChange = { enabled ->
                        scope.launch { container.saves.setSoundEnabled(enabled) }
                        analytics.log(Events.settingChanged("sound", enabled))
                    },
                    hapticsEnabled = preferences.hapticsEnabled,
                    onHapticsEnabledChange = { enabled ->
                        scope.launch { container.saves.setHapticsEnabled(enabled) }
                        analytics.log(Events.settingChanged("haptics", enabled))
                    },
                    reminders = reminders,
                    onDebugPreviewReminder = { container.nudges.debugPreview(reminderPreviewStep++) },
                    adsEnabled = preferences.adsEnabled,
                    adFreeOwned = preferences.adFreeOwned,
                    adFreePassSecondsLeft = upsell?.passSecondsLeft ?: 0,
                    onAdFreeChange = { on ->
                        // The switch is the owner's. Anyone else -- asking for
                        // ad-free, or for ads back during banked time -- is shown
                        // the options instead of a flip that would do nothing,
                        // and the switch stays where it was.
                        if (preferences.adFreeOwned) {
                            scope.launch { container.saves.setAdsEnabled(!on) }
                            analytics.log(Events.settingChanged("ads", !on))
                        } else {
                            upsell?.open(SettingsUpsellOrigin)
                        }
                    },
                    onDebugShortPass = {
                        scope.launch { container.adFree.debugSetPassSeconds(DebugShortPassSeconds) }
                    },
                    onDebugToggleAdFree = {
                        scope.launch {
                            if (preferences.adFreeOwned) container.adFree.revoke() else container.adFree.grant()
                        }
                    },
                    coins = catalogState.coins,
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    playGamesStatus = playGamesStatus,
                    studioApps = studioApps,
                    onPlayGamesSignIn = { activity?.let(container.playGames::signIn) },
                    progress = SettingsProgress(
                        expeditionsCompleted = catalogState.recovered.size,
                        totalExpeditions = catalogState.summaries.size,
                        plotsRestored = catalogState.totalRestored,
                        totalPlots = catalogState.totalPuzzles,
                        currentExpeditionTitle = catalogState.current
                            ?.takeUnless { it.isComplete }
                            ?.expedition?.title,
                    ),
                    onAbout = { navController.navigate(Routes.ABOUT) },
                    onPrivacy = { navController.navigate(Routes.PRIVACY) },
                    privacyOptionsRequired = privacyOptionsRequired,
                    onPrivacyOptions = { activity?.let(container.consent::showPrivacyOptions) },
                    onTerms = { navController.navigate(Routes.TERMS) },
                    onHowToPlay = { navController.navigate(Routes.TUTORIAL) },
                    onResetProgress = {
                        scope.launch { container.saves.resetProgress() }
                    },
                    onGrantCoins = {
                        scope.launch { container.saves.grantCoins(DebugCoinGrant) }
                    },
                    debugExpeditions = catalogState.summaries.map { summary ->
                        DebugExpeditionState(
                            expeditionId = summary.expedition.id,
                            title = summary.expedition.title,
                            restored = summary.restored,
                            total = summary.total,
                            isUnlocked = summary.isUnlocked,
                            isComplete = summary.isComplete,
                        )
                    },
                    onDebugStepProgress = { expeditionId, delta ->
                        val summary = catalogState.summaries.firstOrNull { it.expedition.id == expeditionId }
                        if (summary != null) {
                            scope.launch {
                                container.saves.debugSetRestoredPlotCount(
                                    summary.expedition,
                                    summary.restored + delta,
                                )
                            }
                        }
                    },
                    onDebugSetComplete = { expeditionId ->
                        val summary = catalogState.summaries.firstOrNull { it.expedition.id == expeditionId }
                        if (summary != null) {
                            scope.launch {
                                container.saves.debugSetRestoredPlotCount(summary.expedition, summary.total)
                            }
                        }
                    },
                    onDebugSetPurchased = { expeditionId, purchased ->
                        scope.launch { container.saves.debugSetPurchased(expeditionId, purchased) }
                    },
                    onDebugClearExpedition = { expeditionId ->
                        scope.launch { container.saves.debugClearExpedition(expeditionId) }
                    },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            screen(Routes.COINS, bleeds = true) {
                CoinsScreen(
                    viewModel = viewModel(factory = CoinsViewModel.factory(container)),
                    onOpenDailyFeature = { expeditionId, plotIndex ->
                        navController.navigate(Routes.puzzle(expeditionId, plotIndex))
                    },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            screen(Routes.ABOUT) {
                AboutScreen(
                    viewModel = catalogViewModel(container),
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            screen(Routes.PRIVACY) {
                LegalScreen(PrivacyPolicy, onBack = goBack, onHome = homeAction())
            }

            screen(Routes.TERMS) {
                LegalScreen(TermsOfService, onBack = goBack, onHome = homeAction())
            }

            screen(Routes.TUTORIAL) {
                TutorialScreen(onBack = goBack, onHome = homeAction())
            }

            screen(
                route = Routes.EXHIBIT,
                arguments = listOf(navArgument(ARG_EXPEDITION) { type = NavType.StringType }),
            ) { entry ->
                // An exhibit is the museum with its gallery already open on
                // that artwork, so "View in museum" lands on the right card.
                MuseumScreen(
                    viewModel = catalogViewModel(container),
                    onOpenMap = { navController.navigate(Routes.map(it)) },
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    onBack = goBack,
                    onHome = homeAction(),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    initialExhibitId = entry.expeditionId(),
                )
            }

            screen(
                route = Routes.MAP,
                bleeds = true,
                arguments = listOf(navArgument(ARG_EXPEDITION) { type = NavType.StringType }),
            ) { entry ->
                val expeditionId = entry.expeditionId()
                val viewModel: ExpeditionMapViewModel = viewModel(
                    key = expeditionId,
                    factory = ExpeditionMapViewModel.factory(container, expeditionId),
                )
                val state by viewModel.state.collectAsStateWithLifecycle()

                // Coming back from a solved puzzle: the map loaded its progress
                // once, so it is told to look again.
                LaunchedEffect(entry) {
                    if (entry.savedStateHandle.remove<Boolean>(RESTORED_KEY) == true) {
                        viewModel.refreshProgress()
                    }
                }

                LaunchedEffect(state.isExpeditionComplete) {
                    if (state.isExpeditionComplete) {
                        navController.navigate(Routes.complete(expeditionId))
                    }
                }

                ExpeditionMapScreen(
                    viewModel = viewModel,
                    onDig = { plot ->
                        val grid = state.expedition?.grid ?: return@ExpeditionMapScreen
                        navController.navigate(Routes.puzzle(expeditionId, grid.indexOf(plot)))
                    },
                    // Sideways, never deeper. Without the pop, browsing five
                    // siblings leaves five maps on the stack and Back walks
                    // the player backwards through their own sightseeing.
                    onOpenExpedition = { id ->
                        navController.navigate(Routes.map(id)) {
                            popUpTo(Routes.MAP) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    // A locked sibling has nothing to dig; its card opens the
                    // Museum instead, where an uninstalled expedition already
                    // renders as "Locked" rather than dead-ending the tap.
                    onOpenMuseum = {
                        navController.navigate(Routes.MUSEUM) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onBack = goBack,
                )
            }

            screen(
                route = Routes.PUZZLE,
                bleeds = true,
                arguments = listOf(
                    navArgument(ARG_EXPEDITION) { type = NavType.StringType },
                    navArgument(ARG_PLOT) { type = NavType.IntType },
                ),
            ) { entry ->
                PuzzleScreen(
                    viewModel = viewModel(
                        key = "${entry.expeditionId()}/${entry.plotIndex()}",
                        factory = PuzzleViewModel.factory(
                            container, entry.expeditionId(), entry.plotIndex()
                        ),
                    ),
                    // The ad banner below is a sibling of this whole NavHost,
                    // not a child -- see the Box at the foot of this
                    // composable. The screen still needs to know whether it
                    // is there: with no ad, this screen's own toolbar is the
                    // last thing before the gesture bar and must clear it
                    // itself, and with one, the ad already carries that
                    // clearance and a second helping here would just be a
                    // blank gap sitting above the banner.
                    reservesNavigationBarSpace = !container.currentPreferences().adsEnabled,
                    onBackToMap = {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(RESTORED_KEY, true)
                        navController.popBackStack()
                    },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onHowToPlay = { navController.navigate(Routes.TUTORIAL) },
                )
            }

            screen(
                route = Routes.COMPLETE,
                arguments = listOf(navArgument(ARG_EXPEDITION) { type = NavType.StringType }),
            ) { entry ->
                ExpeditionCompleteScreen(
                    viewModel = catalogViewModel(container),
                    expeditionId = entry.expeditionId(),
                    onMuseum = {
                        navController.navigate(Routes.MUSEUM) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    onNextExpedition = { next ->
                        navController.navigate(Routes.map(next)) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    // No back here, and no conditional Home either: see
                    // [ExpeditionCompleteScreen]. Back would pop to the Map,
                    // which immediately navigates straight back to this
                    // screen, so the arrow would do nothing but flicker.
                    onHome = goHome,
                )
            }
        }

        // One ad slot for the whole app, pinned to the bottom of every
        // screen except [AdFreeRoutes]. One slot outside the screens is
        // easier to keep consistent than a copy per screen, and §9's "never
        // block a saved reveal" is easier to honour when no screen can
        // forget it.
        //
        // ### An overlay, never a row
        //
        // The rail used to be a row under a `weight(1f)` NavHost. `currentRoute`
        // flips at the *start* of a navigation, so leaving Home made the row
        // appear while Home was still sliding out: the NavHost shrank, Home
        // was re-measured mid-animation, and it flickered and resized. As an
        // overlay the rail cannot move anything. The room it needs is
        // reserved by each destination itself -- see [screen] -- so that
        // room travels with the screen instead of changing under it.
        //
        // It also fades over the length of a slide rather than popping in
        // over a Home that is still on screen.
        //
        // `adsEnabled` off means this whole Box is never composed, not just
        // the AdView inside it, and every screen clears the gesture bar as it
        // always did.
        //
        // One `AdView` stays alive across every navigation, even while the
        // rail is invisible: building and tearing one down on the main thread
        // in the same frame window as a screen transition made navigation
        // stutter.
        if (adsEnabled) {
            // Null only for the frame before the start destination is known;
            // treated as ad-free so Home never flashes a banner on launch.
            val showsAd = currentRoute != null && currentRoute !in AdFreeRoutes
            // The rail is as tall as the ad that will land in it. Both come
            // from one source (see rememberAdBannerHeight), so an adaptive
            // banner on a tablet is not clipped by a phone-sized constant.
            val slotHeight = rememberAdBannerHeight() + AdSlotPadding
            val fade by animateFloatAsState(
                targetValue = if (showsAd) 1f else 0f,
                animationSpec = if (animate) tween(ScreenTransitions.DurationMillis) else snap(),
                label = "adRailFade",
            )
            // The rail's colour follows the screen above it, and it is
            // animated rather than switched, for the same reason as the fade.
            val adRail by animateColorAsState(
                targetValue = when (currentRoute) {
                    Routes.MAP -> RelicTheme.colors.heroSurfaceDeep
                    else -> RelicTheme.colors.background
                },
                label = "adRail",
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = fade }
                    // Before the inset, so the colour reaches behind the
                    // gesture bar as well.
                    .background(adRail)
                    // Fully faded out means no room at all, so an invisible
                    // banner on Home can never be tapped by accident.
                    .then(
                        if (showsAd || fade > 0f) {
                            Modifier.navigationBarsPadding().height(slotHeight)
                        } else {
                            Modifier.height(0.dp)
                        }
                    )
                    .clipToBounds()
            ) {
                AdBanner(analytics = analytics, modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

/** The breathing room around the banner inside its rail. */
private val AdSlotPadding = 12.dp

/**
 * Screens with no ad of any kind: Home is where the player arrives and
 * chooses, and it stays clean; About is the studio's own page, and legal
 * text is no place for a banner. The one list that both the rail and
 * [screen]'s inset handling read, so they cannot disagree.
 *
 */
private val AdFreeRoutes = setOf(Routes.HOME, Routes.ABOUT, Routes.PRIVACY, Routes.TERMS)

/**
 * One destination, with its window insets applied as a property of the
 * screen rather than of whatever happens to be on top of the back stack.
 *
 * ### Why this exists
 *
 * The host used to apply `safeDrawingPadding()` to the Column *containing*
 * the `NavHost`, toggled by the current route. `currentRoute` changes at the
 * start of a navigation, so the padding appeared or vanished while the old
 * and new screens were still animating -- a 24-48dp jump on both of them,
 * mid-transition. It read as a glitch because it was one.
 *
 * Whether a screen paints under the system bars is a fact about that screen,
 * known before it is ever shown. So it is declared here, once, per
 * destination -- and nothing a *different* screen does can move it.
 *
 * @param bleeds true for the three painted screens -- Home's sky behind the
 *   clock, the Map's parchment and the Puzzle's gradient ground behind the
 *   gesture bar. They inset their own controls; everything else is inset
 *   wholesale here.
 */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    bleeds: Boolean = false,
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route = route, arguments = arguments) { entry ->
    // One width cap for every screen, applied here so no screen carries its
    // own copy. Without it a 1200dp tablet got a ~1170dp text column, a
    // ~1300dp-tall Home scenery (`FillWidth` on a 1199x1312 image -- taller
    // than the screen) and a map that claimed the whole viewport.
    // Capping the *column* rather than any one image keeps every
    // width-derived proportion intact: Home's content offsets are computed
    // from the scenery's natural height, so cropping that would misalign
    // them. Top-centre; on a phone narrower than the cap this is a no-op.
    val inset = if (bleeds) {
        // Paints under the bars, but must not put *content* under a side
        // cutout. Horizontal only, so portrait Home keeps its sky behind
        // the status bar.
        Modifier.windowInsetsPadding(
            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
        )
    } else {
        Modifier.safeDrawingPadding()
    }
    // The ad rail is an overlay on the bottom edge, so a screen that carries
    // it reserves that room itself: the gesture-bar inset plus the rail's own
    // height. `windowInsetsPadding` also consumes the inset, so a screen that
    // clears the bar itself (`safeDrawingPadding`, `navigationBarsPadding`, a
    // pathway spacer) pads by nothing more instead of leaving a blank gap
    // above the banner. A property of the destination, like [bleeds], not of
    // the current route, so it travels with the screen and cannot change
    // under one that is still sliding.
    val railBelow = LocalAdsEnabled.current && route !in AdFreeRoutes
    val railHeight = rememberAdBannerHeight() + AdSlotPadding
    val railReserve = if (railBelow) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = railHeight)
    } else {
        Modifier
    }

    // Opaque edge to edge. The screen's own background sits *inside* the
    // inset padding and the 640dp cap, so without this the system-bar strips
    // and the tablet gutters were transparent -- and during a slide the
    // screen underneath showed through them. `ScreenTransitions` relies on
    // every destination being fully opaque.
    Box(
        Modifier
            .fillMaxSize()
            .background(RelicTheme.colors.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .then(railReserve)
                .then(inset)
        ) {
            // Ambient decoration parks while this screen is sliding in or
            // out, so the transition has the GPU to itself. Read at the
            // enter/exit state level, which changes twice per navigation,
            // never per frame. See `LocalAmbientMotionAllowed`.
            val settled = transition.currentState == EnterExitState.Visible &&
                transition.targetState == EnterExitState.Visible
            CompositionLocalProvider(LocalAmbientMotionAllowed provides settled) {
                content(entry)
            }
        }
    }
}

/** Widest any screen gets before line lengths and artwork stop being sensible. */
private val ContentMaxWidth = 640.dp

/**
 * One catalog ViewModel per destination that needs one.
 *
 * Each is scoped to its back stack entry, but its state is the app-wide
 * `CatalogStore`'s, so a new instance composes with real data on its first
 * frame. The ViewModel itself only carries the screen's actions.
 */
@Composable
private fun catalogViewModel(container: AppContainer): CatalogViewModel =
    viewModel(factory = CatalogViewModel.factory(container))

/**
 * The player's current preferences, read synchronously from the app-wide
 * `StateFlow`.
 *
 * Never null here: `MainActivity` composes nothing until the save has been
 * read once, and the flow never goes back to null after that. Read inside
 * each destination rather than once at the top of the graph, so the `NavHost`
 * builder captures no preference values and is not rebuilt when one changes.
 */
@Composable
private fun AppContainer.currentPreferences(): Preferences =
    checkNotNull(preferences.collectAsStateWithLifecycle().value) {
        "Preferences read before the save was loaded; MainActivity must gate composition on them"
    }

private fun NavBackStackEntry.expeditionId(): String =
    requireNotNull(arguments?.getString(ARG_EXPEDITION)) { "Route is missing $ARG_EXPEDITION" }

/**
 * What one tap of the debug coin grant is worth.
 *
 * Enough to buy the dearest expedition in the catalogue outright, so a
 * tester can reach any corner of the unlock flow in one tap instead of
 * counting taps. Debug builds only -- the row that spends it is behind
 * `BuildConfig.DEBUG`.
 */
private const val DebugCoinGrant = 1000

/** Reported with the paywall-shown event, so the funnel can tell Settings from the refill dialogs. */
private const val SettingsUpsellOrigin = "settings"

/** What the debug "short pass" leaves: enough to see the time-up prompt without waiting. */
private const val DebugShortPassSeconds = 20

private fun NavBackStackEntry.plotIndex(): Int =
    requireNotNull(arguments?.getInt(ARG_PLOT)) { "Route is missing $ARG_PLOT" }

private fun screenView(destination: NavDestination, arguments: Bundle?): AnalyticsEvent =
    Events.screenView(
        // The route with its arguments cut off: `puzzle/{id}/{n}` is just
        // `puzzle`, so every visit to a kind of screen lands in one bucket
        // and the expedition id rides along as a parameter instead.
        name = destination.route?.substringBefore('/') ?: "unknown",
        expeditionId = arguments?.getString(ARG_EXPEDITION),
    )
