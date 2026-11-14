package com.clevercorner.relic.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.catalog.ArchiveScreen
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.CategoriesScreen
import com.clevercorner.relic.ui.catalog.CategoryExpeditionsScreen
import com.clevercorner.relic.ui.catalog.DailyDigScreen
import com.clevercorner.relic.ui.catalog.ExhibitScreen
import com.clevercorner.relic.ui.catalog.ExpeditionCompleteScreen
import com.clevercorner.relic.ui.catalog.MuseumScreen
import com.clevercorner.relic.ui.common.AdBannerPlaceholder
import com.clevercorner.relic.ui.common.BookGlyph
import com.clevercorner.relic.ui.common.CalendarGlyph
import com.clevercorner.relic.ui.common.CompassGlyph
import com.clevercorner.relic.ui.common.TempleGlyph
import com.clevercorner.relic.ui.home.HomeScreen
import com.clevercorner.relic.ui.map.ExpeditionMapScreen
import com.clevercorner.relic.ui.map.ExpeditionMapViewModel
import com.clevercorner.relic.ui.puzzle.PuzzleScreen
import com.clevercorner.relic.ui.puzzle.PuzzleViewModel
import com.clevercorner.relic.ui.settings.SettingsScreen
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.theme.ThemeMode
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val CATEGORY = "category/{categoryId}"
    const val MUSEUM = "museum"
    const val DAILY_DIG = "daily_dig"
    const val ARCHIVE = "archive"
    const val SETTINGS = "settings"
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

/** The four tabs, in display order, each tied to its destination route. */
private enum class RelicTab(val route: String, val labelRes: Int) {
    EXPEDITIONS(Routes.HOME, R.string.nav_expeditions),
    MUSEUM(Routes.MUSEUM, R.string.nav_museum),
    DAILY_DIG(Routes.DAILY_DIG, R.string.nav_daily_dig),
    ARCHIVE(Routes.ARCHIVE, R.string.nav_archive),
}

private const val RESTORED_KEY = "relic.plotRestored"
private const val ARG_EXPEDITION = "expeditionId"
private const val ARG_PLOT = "plotIndex"
private const val ARG_CATEGORY = "categoryId"

/**
 * The whole flow.
 *
 * ```
 * [Expeditions tab] Home (current expedition + showcase) -> Map -> Puzzle -> Map -> Complete -> Museum
 *                   Home -> "Expeditions" shortcut -> Categories -> Category's expeditions -> Map
 * [Museum tab]      Museum -> Exhibit
 * [Daily Dig tab]   Daily Dig (placeholder)
 * [Archive tab]     Archive
 * Settings is reached from a gear icon on every tab and from Map/Puzzle, not from the tab bar.
 * ```
 *
 * Home replaced the earlier category-first landing screen: the concept is now
 * expedition-first, with the category browser one tap away rather than being
 * the front door. The bottom bar only appears on the four tab roots; drilling
 * into a category, a map, a puzzle, an exhibit or settings hides it.
 *
 * **Back is the system gesture's job, everywhere.** No screen draws its own
 * back chevron. Screens below a tab root instead get a single Home control
 * (see [com.clevercorner.relic.ui.common.HomeButton]) wired to [goHome] --
 * one tap out of an arbitrarily deep drill, which is the thing the gesture
 * genuinely cannot do.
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
    val showBottomBar = RelicTab.entries.any { it.route == currentRoute }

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

    Scaffold(
        modifier = modifier,
        bottomBar = {
            // One ad slot for the whole app, pinned below the tab bar exactly
            // as the concept shows it. Previously each screen carried its own
            // copy; five placements meant five chances to drift apart, and
            // §9's "never block a saved reveal" is easier to honour when the
            // slot lives outside the screens entirely.
            Column {
                if (showBottomBar) {
                    RelicBottomBar(currentRoute = currentRoute, onSelect = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }
                AdBannerPlaceholder(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = catalogViewModel(container),
                    onOpenExpedition = { navController.navigate(Routes.map(it)) },
                    onViewInMuseum = { navController.navigate(Routes.exhibit(it)) },
                    onBrowseCategories = { navController.navigate(Routes.CATEGORIES) },
                    onMuseum = { navController.navigate(Routes.MUSEUM) },
                    onArchive = { navController.navigate(Routes.ARCHIVE) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(Routes.CATEGORIES) {
                CategoriesScreen(
                    viewModel = catalogViewModel(container),
                    onOpenCategory = { navController.navigate(Routes.category(it.id)) },
                    onHome = goHome,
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
                    onHome = goHome,
                )
            }

            composable(Routes.MUSEUM) {
                MuseumScreen(
                    viewModel = catalogViewModel(container),
                    onOpenExhibit = { navController.navigate(Routes.exhibit(it)) },
                    onOpenMap = { navController.navigate(Routes.map(it)) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(Routes.DAILY_DIG) {
                DailyDigScreen(onSettings = { navController.navigate(Routes.SETTINGS) })
            }

            composable(Routes.ARCHIVE) {
                ArchiveScreen(
                    viewModel = catalogViewModel(container),
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }

            composable(Routes.SETTINGS) {
                val solidFill by container.saves.solidFillMode
                    .collectAsStateWithLifecycle(initialValue = false)
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        scope.launch { container.saves.setThemeMode(mode) }
                    },
                    solidFillMode = solidFill,
                    onSolidFillModeChange = { enabled ->
                        scope.launch { container.saves.setSolidFillMode(enabled) }
                    },
                    onHome = goHome,
                )
            }

            composable(
                route = Routes.EXHIBIT,
                arguments = listOf(navArgument(ARG_EXPEDITION) { type = NavType.StringType }),
            ) { entry ->
                ExhibitScreen(
                    viewModel = catalogViewModel(container),
                    expeditionId = entry.expeditionId(),
                    onHome = goHome,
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
                    onHome = goHome,
                    onSettings = { navController.navigate(Routes.SETTINGS) },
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
                    onBackToMap = {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(RESTORED_KEY, true)
                        navController.popBackStack()
                    },
                    onHome = goHome,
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
                    onHome = goHome,
                )
            }
        }
    }
}

@Composable
private fun RelicBottomBar(currentRoute: String?, onSelect: (RelicTab) -> Unit) {
    val colors = RelicTheme.colors
    NavigationBar(containerColor = colors.surface) {
        RelicTab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                alwaysShowLabel = true,
                icon = {
                    val tint = if (selected) colors.wordmark else colors.textSecondary
                    // A little larger than the 18dp default used everywhere
                    // else (headers, badges): the tab bar is the one place in
                    // the app an icon has to read correctly at arm's length
                    // with no neighbouring label-as-fallback, per the concept.
                    val navIconSize = 26.dp
                    when (tab) {
                        RelicTab.EXPEDITIONS -> CompassGlyph(tint, size = navIconSize)
                        RelicTab.MUSEUM -> TempleGlyph(tint, size = navIconSize)
                        RelicTab.DAILY_DIG -> CalendarGlyph(tint, size = navIconSize)
                        RelicTab.ARCHIVE -> BookGlyph(tint, size = navIconSize)
                    }
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedTextColor = colors.wordmark,
                    unselectedTextColor = colors.textSecondary,
                    indicatorColor = colors.gold.copy(alpha = 0.28f),
                ),
            )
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

private fun NavBackStackEntry.plotIndex(): Int =
    requireNotNull(arguments?.getInt(ARG_PLOT)) { "Route is missing $ARG_PLOT" }
