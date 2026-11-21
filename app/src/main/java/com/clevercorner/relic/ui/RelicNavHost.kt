package com.clevercorner.relic.ui

import android.os.Bundle
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import com.clevercorner.relic.ui.settings.AboutScreen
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
        container.chrome.prewarm(ChromeAssets.beyondHome(dark))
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
    // Home and Map are the two painted screens: sky behind the clock, art
    // behind the gesture bar. Puzzle joined them for the same reason --
    // its own gradient ground is the thing that should show behind both
    // bars, not a hard-edged stop where this screen's own padding used to
    // start. All three inset their own controls and everything else gets
    // the insets applied for it here.
    //
    // ### Why this is now a property of the *destination* and not of state
    //
    // This used to be read from `currentRoute`, which flips the moment
    // `navigate()` is called -- i.e. at the *start* of the transition, not
    // the end. Toggling `safeDrawingPadding()` on the shared Column below
    // therefore shifted **both** the outgoing and incoming screens down by
    // the status bar height while they were still animating. That was the
    // "glitch" half of the reported symptom, and it was entirely this.
    //
    // Reading it from the route *inside* each destination's own scope means
    // the padding belongs to the screen rather than to the host, so it
    // cannot change underneath a screen that is still on its way out.
    //
    // Settings and the Wallet also bleed (their painted header runs behind
    // the clock) but are deliberately *not* listed here: this set is what the
    // ad rail below uses to decide whether to apply the gesture-bar inset,
    // and those two never carry an ad and clear the bar themselves.
    val bleedsPastSystemBars: (String?) -> Boolean = { route ->
        route == Routes.HOME || route == Routes.MAP || route == Routes.PUZZLE || route == Routes.DAILY_DIG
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

    // Painted *before* the insets are applied, so the strip behind the
    // status bar is the app's own paper rather than the bare window. Going
    // edge to edge means nothing fills that strip for you.
    Column(modifier.background(RelicTheme.colors.background)) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.weight(1f),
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
                val activity = LocalContext.current.findActivity()
                // Picks up a sign-in that happened outside the app since launch.
                LaunchedEffect(activity) { activity?.let(container.playGames::checkSignedIn) }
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
                    adsEnabled = preferences.adsEnabled,
                    onAdsEnabledChange = { enabled ->
                        scope.launch { container.saves.setAdsEnabled(enabled) }
                        analytics.log(Events.settingChanged("ads", enabled))
                    },
                    coins = catalogState.coins,
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    playGamesStatus = playGamesStatus,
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
                AboutScreen(onBack = goBack, onHome = homeAction())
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
                    adsVisible = container.currentPreferences().adsEnabled,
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

        // One ad slot for the whole app, pinned to the bottom. Previously
        // each screen carried its own copy; five placements meant five
        // chances to drift apart, and §9's "never block a saved reveal" is
        // easier to honour when the slot lives outside the screens entirely.
        //
        // Only [AdRoutes] show it -- see there for why.
        //
        // `adsEnabled` off means this whole Box is never composed, not just
        // the AdView inside it -- so there is no empty 50dp+padding gap left
        // behind. The column above reclaims that space the same way it does
        // on Home already, rather than the toggle swapping one placeholder
        // for another.
        //
        // ### Why Home no longer removes the Box, only empties it
        //
        // The slot used to be gated on `currentRoute != Routes.HOME`, so
        // every Home -> anywhere navigation *constructed* an `AdView` and
        // fired a `loadAd`, and every anywhere -> Home navigation destroyed
        // it again. `AdView` is a heavyweight interop node; building and
        // tearing one down on the main thread in the same frame window as a
        // screen transition was a large part of why navigation stuttered.
        //
        // It is also why the page jumped: adding or removing a ~62dp row
        // changes the `weight(1f)` above it, so *both* screens re-measured
        // mid-animation.
        //
        // Now the Box is composed for the whole life of the app whenever
        // ads are on, keeping one `AdView` alive across every navigation,
        // and any other screen simply collapses it to zero height. Same
        // pixels on screen, none of the churn.
        //
        // Read here rather than at the top of this composable, so the
        // `NavHost` builder above captures no preference values and is not
        // rebuilt every time one changes.
        if (container.currentPreferences().adsEnabled) {
            val showsAd = currentRoute in AdRoutes
            // The rail's colour follows the screen above it, and it is
            // animated rather than switched: `currentRoute` flips at the
            // start of a navigation, so a hard swap repainted the strip a
            // frame before the screen that justifies it had arrived.
            val adRail by animateColorAsState(
                targetValue = when (currentRoute) {
                    Routes.MAP -> RelicTheme.colors.heroSurfaceDeep
                    else -> RelicTheme.colors.background
                },
                label = "adRail",
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    // Before the inset, so the colour reaches behind the
                    // gesture bar as well.
                    .background(adRail)
                    // The painted screens have had no inset applied, so the
                    // banner would sit under the gesture bar. Applied here
                    // rather than widening a screen's own padding, because
                    // the banner is this scope's object, not the screen's.
                    .then(
                        if (bleedsPastSystemBars(currentRoute)) {
                            Modifier.navigationBarsPadding()
                        } else {
                            Modifier
                        }
                    )
                    // Zero everywhere but [AdRoutes]. The AdView inside keeps
                    // its instance and its loaded fill; it is simply given
                    // no room to draw in, which costs nothing and survives
                    // the trip back.
                    .height(if (showsAd) AdSlotHeight else 0.dp)
                    .clipToBounds()
            ) {
                AdBanner(Modifier.align(Alignment.Center))
            }
        }
    }
}

/**
 * The only screens that carry the banner: a dig in progress (the map), a
 * puzzle being solved and the Daily Dig board. Everywhere else -- Home, Settings, the Wallet, the
 * Museum -- is somewhere the player is choosing or reading, and an ad there
 * costs goodwill for no attention worth selling.
 *
 * Both are painted screens that already inset their own controls, which is
 * what lets the rail apply the gesture-bar inset itself.
 */
private val AdRoutes = setOf(Routes.MAP, Routes.PUZZLE, Routes.DAILY_DIG)

/**
 * The ad rail's height: the 50dp banner plus the 6dp of breathing room it
 * used to get from vertical padding.
 *
 * A fixed height rather than padding around an intrinsic one, because the
 * slot has to be able to collapse to zero on Home without the AdView inside
 * it being removed from the composition. See the call site.
 */
private val AdSlotHeight = 62.dp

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
