package com.smartcard.ai.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.di.AppContainer
import com.smartcard.ai.ocr.OcrProcessResult
import com.smartcard.ai.ui.screens.cards.CardsScreen
import com.smartcard.ai.ui.screens.cards.CardsViewModel
import com.smartcard.ai.ui.screens.detail.CardDetailScreen
import com.smartcard.ai.ui.screens.detail.CardDetailViewModel
import com.smartcard.ai.ui.screens.home.HomeScreen
import com.smartcard.ai.ui.screens.home.HomeViewModel
import com.smartcard.ai.ui.screens.scan.ScanScreen
import com.smartcard.ai.ui.screens.scan.ScanViewModel
import com.smartcard.ai.ui.screens.search.SearchScreen
import com.smartcard.ai.ui.screens.search.SearchViewModel
import com.smartcard.ai.ui.screens.settings.SettingsScreen
import com.smartcard.ai.ui.screens.settings.SettingsViewModel
import com.smartcard.ai.ui.screens.verify.VerifyScreen
import com.smartcard.ai.ui.screens.verify.VerifyViewModel

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Home : Screen("home", "Home", Icons.Default.Home)
    object Cards : Screen("cards", "Cards", Icons.Default.Folder)
    object Scan : Screen("scan", "Scan", Icons.Default.CameraAlt)
    object Search : Screen("search", "Search", Icons.Default.Search)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun NavGraph(
    container: AppContainer,
    navController: NavHostController = rememberNavController()
) {
    val items = listOf(
        Screen.Home,
        Screen.Cards,
        Screen.Scan,
        Screen.Search,
        Screen.Settings
    )

    // Scope shared state to the activity and individual cards to their navigation entry.
    val homeViewModel = viewModel<HomeViewModel> { HomeViewModel(container.repository) }
    fun newReview() = VerifyViewModel(container.repository, container.followUpNotificationManager, container.ocrEngine.imageProcessor)
    val cardsViewModel = viewModel<CardsViewModel> { CardsViewModel(container.repository, container.exportManager) }
    val searchViewModel = viewModel<SearchViewModel> { SearchViewModel(container.repository) }
    val settingsViewModel = viewModel<SettingsViewModel> { SettingsViewModel(container.repository, container.securityManager, container.exportManager) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            if (currentRoute in items.map { it.route } || currentRoute?.startsWith("cards?") == true) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    items.forEach { screen ->
                        val selected = currentRoute?.startsWith(screen.route) == true
                        val size by animateFloatAsState(if (selected) 1.08f else 1f, tween(180), label = "Tab emphasis")
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = null,
                                modifier = Modifier.graphicsLayer { scaleX = size; scaleY = size }) },
                            label = { Text(screen.title) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            ),
                            selected = selected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            enterTransition = {
                val from = items.indexOfFirst { initialState.destination.route?.startsWith(it.route) == true }
                val to = items.indexOfFirst { targetState.destination.route?.startsWith(it.route) == true }
                val direction = if (to in 0 until from) -1 else 1
                fadeIn(tween(200, 40)) + slideInHorizontally(tween(260)) { direction * it / 14 }
            },
            exitTransition = { fadeOut(tween(140)) + scaleOut(tween(160), targetScale = .985f) },
            popEnterTransition = { fadeIn(tween(175, 30)) + scaleIn(tween(220), initialScale = .985f) },
            popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(190)) { it / 14 } },
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    viewModel = homeViewModel,
                    onNavigateToScan = { isQuickScan -> navController.navigate("scan?isQuickScan=$isQuickScan") },
                    onNavigateToCards = { category ->
                        val catParam = category?.name ?: ""
                        navController.navigate("cards?category=$catParam")
                    },
                    onNavigateToDetail = { id -> navController.navigate("detail/$id") },
                    onNavigateToSearch = { navController.navigate(Screen.Search.route) }
                )
            }

            composable(
                route = "cards?category={category}",
                arguments = listOf(navArgument("category") { defaultValue = "" })
            ) { backStackEntry ->
                val categoryStr = backStackEntry.arguments?.getString("category") ?: ""
                val category = if (categoryStr.isNotEmpty()) CardCategory.fromString(categoryStr) else null
                CardsScreen(
                    viewModel = cardsViewModel,
                    initialCategory = category,
                    onNavigateToDetail = { id -> navController.navigate("detail/$id") },
                    onNavigateToScan = { navController.navigate("scan?isQuickScan=false") }
                )
            }

            composable(
                route = "scan?isQuickScan={isQuickScan}",
                arguments = listOf(navArgument("isQuickScan") { defaultValue = false; type = NavType.BoolType })
            ) { backStackEntry ->
                val isQuickScan = backStackEntry.arguments?.getBoolean("isQuickScan") ?: false
                val review = viewModel<VerifyViewModel>(backStackEntry) { newReview() }
                ScanScreen(
                    viewModel = viewModel<ScanViewModel>(backStackEntry) { ScanViewModel(container.ocrEngine) },
                    isQuickScan = isQuickScan,
                    onCardProcessed = { result: OcrProcessResult, quickScan: Boolean ->
                        review.setInitialOcrResult(result)
                        navController.navigate("verify?isQuickScan=$quickScan")
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "verify?isQuickScan={isQuickScan}",
                arguments = listOf(navArgument("isQuickScan") { defaultValue = false; type = NavType.BoolType })
            ) { backStackEntry ->
                val isQuickScan = backStackEntry.arguments?.getBoolean("isQuickScan") ?: false
                val scanEntry = remember(backStackEntry) { navController.previousBackStackEntry }
                VerifyScreen(
                    viewModel = viewModel<VerifyViewModel>(scanEntry ?: backStackEntry) { newReview() },
                    isQuickScan = isQuickScan,
                    onSaveSuccess = { savedCardId, quickScan ->
                        if (quickScan) {
                            // If quick scan mode is active, loop back to camera to scan next card
                            navController.navigate("scan?isQuickScan=true") {
                                popUpTo("scan?isQuickScan=true") { inclusive = true }
                            }
                        } else {
                            navController.navigate("detail/$savedCardId") {
                                popUpTo(Screen.Home.route)
                            }
                        }
                    },
                    onRescanRequested = { navController.popBackStack() }
                )
            }

            composable(
                route = "detail/{cardId}",
                arguments = listOf(navArgument("cardId") { type = NavType.LongType })
            ) { backStackEntry ->
                val cardId = backStackEntry.arguments?.getLong("cardId") ?: 0L
                CardDetailScreen(
                    cardId = cardId,
                    viewModel = viewModel<CardDetailViewModel>(backStackEntry) {
                        CardDetailViewModel(container.repository, container.exportManager, container.followUpNotificationManager)
                    },
                    onNavigateBack = { navController.popBackStack() },
                    onEditRequested = { id -> navController.navigate("verify?isQuickScan=false") }
                )
            }

            composable(Screen.Search.route) {
                SearchScreen(
                    viewModel = searchViewModel,
                    onNavigateToDetail = { id -> navController.navigate("detail/$id") },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(viewModel = settingsViewModel)
            }
        }
    }
}
