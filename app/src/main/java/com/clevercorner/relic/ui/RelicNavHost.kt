package com.clevercorner.relic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.CollectionScreen
import com.clevercorner.relic.ui.catalog.ExhibitScreen
import com.clevercorner.relic.ui.catalog.ExpeditionCompleteScreen
import com.clevercorner.relic.ui.catalog.MuseumScreen
import com.clevercorner.relic.ui.home.HomeScreen
import com.clevercorner.relic.ui.map.ExpeditionMapScreen
import com.clevercorner.relic.ui.map.ExpeditionMapViewModel
import com.clevercorner.relic.ui.puzzle.PuzzleScreen
import com.clevercorner.relic.ui.puzzle.PuzzleViewModel
import com.clevercorner.relic.ui.settings.SettingsScreen
import com.clevercorner.relic.ui.theme.ThemeMode
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val COLLECTION = "collection"
    const val MUSEUM = "museum"
    const val SETTINGS = "settings"
    const val MAP = "map/{expeditionId}"
    const val PUZZLE = "puzzle/{expeditionId}/{plotIndex}"
    const val EXHIBIT = "exhibit/{expeditionId}"
    const val COMPLETE = "complete/{expeditionId}"

    fun map(id: String) = "map/$id"
    fun puzzle(id: String, plotIndex: Int) = "puzzle/$id/$plotIndex"
    fun exhibit(id: String) = "exhibit/$id"
    fun complete(id: String) = "complete/$id"
}

private const val RESTORED_KEY = "relic.plotRestored"
private const val ARG_EXPEDITION = "expeditionId"
private const val ARG_PLOT = "plotIndex"

/**
 * The whole flow.
 *
 * ```
 * Home -> Map -> Puzzle -> (restored) -> Map -> Expedition Complete -> Museum
 * Home -> Collection / Museum -> Exhibit
 * Home -> Settings
 * ```
 *
 * Section 3: no return to Home between puzzles. Finishing a plot pops back to
 * the map with the next one already selected.
 */
@Composable
fun RelicNavHost(
    container: AppContainer,
    themeMode: ThemeMode,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = catalogViewModel(container),
                onContinue = { navController.navigate(Routes.map(it)) },
                onCollection = { navController.navigate(Routes.COLLECTION) },
                onMuseum = { navController.navigate(Routes.MUSEUM) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(Routes.COLLECTION) {
            CollectionScreen(
                viewModel = catalogViewModel(container),
                onOpenExpedition = { navController.navigate(Routes.map(it)) },
                onBack = navController::popBackStack,
            )
        }

        composable(Routes.MUSEUM) {
            MuseumScreen(
                viewModel = catalogViewModel(container),
                onOpenExhibit = { navController.navigate(Routes.exhibit(it)) },
                onBack = navController::popBackStack,
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = { mode ->
                    scope.launch { container.saves.setThemeMode(mode) }
                },
                onBack = navController::popBackStack,
            )
        }

        composable(
            route = Routes.EXHIBIT,
            arguments = listOf(navArgument(ARG_EXPEDITION) { type = NavType.StringType }),
        ) { entry ->
            ExhibitScreen(
                viewModel = catalogViewModel(container),
                expeditionId = entry.expeditionId(),
                onBack = navController::popBackStack,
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
                onBack = navController::popBackStack,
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
