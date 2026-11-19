package com.clevercorner.relic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.catalog.ArchiveScreen
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.CategoriesScreen
import com.clevercorner.relic.ui.catalog.CategoryExpeditionsScreen
import com.clevercorner.relic.ui.catalog.DailyDigScreen
import com.clevercorner.relic.ui.catalog.ExhibitScreen
import com.clevercorner.relic.ui.catalog.ExpeditionCompleteScreen
import com.clevercorner.relic.ui.catalog.MuseumScreen
import com.clevercorner.relic.ui.common.AdBanner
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
import com.clevercorner.relic.ui.theme.ThemeMode
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val CATEGORY = "category/{categoryId}"
    const val MUSEUM = "museum"
    const val COINS = "coins"
    const val DAILY_DIG = "daily_dig"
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
    themeMode: ThemeMode,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Home and Map are the two painted screens: sky behind the clock, art
    // behind the gesture bar. Puzzle joined them for the same reason --
    // its own gradient ground is the thing that should show behind both
    // bars, not a hard-edged stop where this screen's own padding used to
    // start. All three inset their own controls and everything else gets
    // the insets applied for it here.
    val bleedsPastSystemBars =
        currentRoute == Routes.HOME || currentRoute == Routes.MAP || currentRoute == Routes.PUZZLE

    // What the screen above the banner ends on.
    //
    // The ad rail is a strip of this scope's own colour sitting under
    // somebody else's screen, and an empty banner -- no fill, or a slow
    // one -- leaves that strip visible as a band of flat colour across the
    // foot of the app. On most routes nobody notices, because those screens
    // also end on `background`. The map ends on parchment, so the same
    // strip read as a navy gap under a teal sheet: the "weird gap at the
    // bottom" that was first blamed on the map's own layout and is in fact
    // entirely this Box.
    //
    // The slot keeps its reserved height either way -- space is reserved on
    // purpose so an arriving ad never shoves the page -- it just stops
    // announcing itself when it is empty.
    val adRail = when (currentRoute) {
        Routes.MAP -> RelicTheme.colors.heroSurfaceDeep
        else -> RelicTheme.colors.background
    }

    // Collected once up here rather than inside the Settings-only block
    // below: the one ad slot at the bottom of this same composable needs it
    // on every route, not just when Settings happens to be open.
    val adsEnabled by container.saves.adsEnabled.collectAsStateWithLifecycle(initialValue = true)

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
    Column(
        modifier
            .background(RelicTheme.colors.background)
            .then(if (bleedsPastSystemBars) Modifier else Modifier.safeDrawingPadding())
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.weight(1f),
        ) {
            composable(Routes.HOME) {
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

            composable(Routes.CATEGORIES) {
                CategoriesScreen(
                    viewModel = catalogViewModel(container),
                    onOpenCategory = { navController.navigate(Routes.category(it.id)) },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            composable(
                route = Routes.CATEGORY,
                arguments = listOf(navArgument(ARG_CATEGORY) { type = NavType.StringType }),
            ) { entry ->
                val categoryId = requireNotNull(entry.arguments?.getString(ARG_CATEGORY))
                CategoryExpeditionsScreen(
                    viewModel = catalogViewModel(container),
                    category = ArtCategory.fromId(categoryId),
                    onOpenExpedition = { navController.navigate(Routes.map(it)) },
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            composable(Routes.MUSEUM) {
                MuseumScreen(
                    viewModel = catalogViewModel(container),
                    onOpenExhibit = { navController.navigate(Routes.exhibit(it)) },
                    onOpenMap = { navController.navigate(Routes.map(it)) },
                    onOpenCoins = { navController.navigate(Routes.COINS) },
                    onBack = goBack,
                    onHome = homeAction(),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(Routes.DAILY_DIG) {
                DailyDigScreen(
                    viewModel = viewModel(factory = CoinsViewModel.factory(container)),
                    onOpenFeaturedPlot = { expeditionId, plotIndex ->
                        navController.navigate(Routes.puzzle(expeditionId, plotIndex))
                    },
                    onOpenWallet = { navController.navigate(Routes.COINS) },
                    onBack = goBack,
                    onHome = homeAction(),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(Routes.ARCHIVE) {
                ArchiveScreen(
                    viewModel = catalogViewModel(container),
                    onBack = goBack,
                    onHome = homeAction(),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(Routes.SETTINGS) {
                val solidFill by container.saves.solidFillMode
                    .collectAsStateWithLifecycle(initialValue = false)
                val soundEnabled by container.saves.soundEnabled
                    .collectAsStateWithLifecycle(initialValue = true)
                val hapticsEnabled by container.saves.hapticsEnabled
                    .collectAsStateWithLifecycle(initialValue = true)
                val catalogState by catalogViewModel(container).state.collectAsStateWithLifecycle()
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        scope.launch { container.saves.setThemeMode(mode) }
                    },
                    solidFillMode = solidFill,
                    onSolidFillModeChange = { enabled ->
                        scope.launch { container.saves.setSolidFillMode(enabled) }
                    },
                    soundEnabled = soundEnabled,
                    onSoundEnabledChange = { enabled ->
                        scope.launch { container.saves.setSoundEnabled(enabled) }
                    },
                    hapticsEnabled = hapticsEnabled,
                    onHapticsEnabledChange = { enabled ->
                        scope.launch { container.saves.setHapticsEnabled(enabled) }
                    },
                    adsEnabled = adsEnabled,
                    onAdsEnabledChange = { enabled ->
                        scope.launch { container.saves.setAdsEnabled(enabled) }
                    },
                    coins = catalogState.coins,
                    onOpenCoins = { navController.navigate(Routes.COINS) },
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

            composable(Routes.COINS) {
                CoinsScreen(
                    viewModel = viewModel(factory = CoinsViewModel.factory(container)),
                    onOpenDailyFeature = { expeditionId, plotIndex ->
                        navController.navigate(Routes.puzzle(expeditionId, plotIndex))
                    },
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            composable(Routes.ABOUT) {
                AboutScreen(onBack = goBack, onHome = homeAction())
            }

            composable(
                route = Routes.EXHIBIT,
                arguments = listOf(navArgument(ARG_EXPEDITION) { type = NavType.StringType }),
            ) { entry ->
                ExhibitScreen(
                    viewModel = catalogViewModel(container),
                    expeditionId = entry.expeditionId(),
                    onBack = goBack,
                    onHome = homeAction(),
                )
            }

            composable(
                route = Routes.MAP,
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
                    onHome = homeAction(),
                    adsVisible = adsEnabled,
                )
            }

            composable(
                route = Routes.PUZZLE,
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
                    reservesNavigationBarSpace = !adsEnabled,
                    onBackToMap = {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(RESTORED_KEY, true)
                        navController.popBackStack()
                    },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(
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
        // Home is the one exception: it is the shop window, it is a painting
        // edge to edge, and a banner across the bottom of it is not a trade
        // worth making.
        //
        // `adsEnabled` off means this whole Box is never composed, not just
        // the AdView inside it -- so there is no empty 50dp+padding gap left
        // behind. The column above reclaims that space the same way it does
        // on Home already, rather than the toggle swapping one placeholder
        // for another.
        if (currentRoute != Routes.HOME && adsEnabled) {
            Box(
                Modifier
                    .fillMaxWidth()
                    // Before the inset, so the colour reaches behind the
                    // gesture bar as well. See [adRail].
                    .background(adRail)
                    // Map paints past the system bars, so the column above
                    // has had no inset applied and the banner would sit
                    // under the gesture bar. Applied here rather than
                    // widening the screen's own padding, because the banner
                    // is this scope's object, not the screen's.
                    .then(
                        if (bleedsPastSystemBars) Modifier.navigationBarsPadding() else Modifier
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                AdBanner(Modifier.align(Alignment.Center))
            }
        }
    }
}

/**
 * One catalog ViewModel per destination that needs one.
 *
 * Each gets its own instance scoped to its back stack entry. The underlying
 * store is shared and the data is tiny, so this costs a join rather than a
 * reload, and it avoids the lifetime puzzles of hoisting one to the activity.
 */
@Composable
private fun catalogViewModel(container: AppContainer): CatalogViewModel =
    viewModel(factory = CatalogViewModel.factory(container))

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
