package com.zaiki.trippawl.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zaiki.trippawl.ui.components.ZaikiAuroraBackground
import com.zaiki.trippawl.ui.components.ZaikiNavPill
import com.zaiki.trippawl.ui.dashboard.DashboardScreen
import com.zaiki.trippawl.ui.dashboard.DashboardViewModel
import com.zaiki.trippawl.ui.glass.GlassBackdrop
import com.zaiki.trippawl.ui.glass.LocalScreenBackdrop
import com.zaiki.trippawl.ui.glass.ScrollEdge
import com.zaiki.trippawl.ui.glass.ScrollEdgeSide
import com.zaiki.trippawl.ui.glass.glassSource
import com.zaiki.trippawl.ui.glass.rememberGlassSource
import com.zaiki.trippawl.ui.history.TripHistoryScreen
import com.zaiki.trippawl.ui.history.TripHistoryViewModel
import com.zaiki.trippawl.ui.logtrip.LogTripBottomSheet
import com.zaiki.trippawl.ui.logtrip.LogTripScreen
import com.zaiki.trippawl.ui.logtrip.LogTripViewModel
import com.zaiki.trippawl.ui.riders.RiderSummaryScreen
import com.zaiki.trippawl.ui.riders.RiderSummaryViewModel
import com.zaiki.trippawl.ui.settings.SettingsScreen
import com.zaiki.trippawl.ui.settings.SettingsViewModel
import com.zaiki.trippawl.ui.theme.ZaikiDimens

private data class ActiveTripSheetRequest(
    val tripId: Long? = null,
    val requestKey: Long = System.currentTimeMillis()
) {
    companion object {
        /** Keeps the sheet open through a rotation. */
        val Saver = listSaver<ActiveTripSheetRequest?, Long>(
            save = { request -> request?.let { listOf(it.tripId ?: 0L, it.requestKey) }.orEmpty() },
            restore = { saved ->
                if (saved.isEmpty()) {
                    null
                } else {
                    ActiveTripSheetRequest(tripId = saved[0].takeIf { it > 0L }, requestKey = saved[1])
                }
            }
        )
    }
}

/**
 * Root Jetpack Compose Navigation host wrapped in the Zaiki Aurora background
 * with the floating liquid glass [ZaikiNavPill] and slide-up [LogTripBottomSheet].
 */
@Composable
fun TripPawlNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomPill = currentRoute != null && !currentRoute.startsWith(Screen.LogTrip.BASE_ROUTE)

    // State controlling the slide-up Log / Edit Trip Bottom Sheet
    var activeTripSheet by rememberSaveable(stateSaver = ActiveTripSheetRequest.Saver) {
        mutableStateOf(null)
    }

    val openLogNewTripSheet: () -> Unit = {
        activeTripSheet = ActiveTripSheetRequest(tripId = null)
    }
    val openEditTripSheet: (Long) -> Unit = { tripId ->
        activeTripSheet = ActiveTripSheetRequest(tripId = tripId)
    }

    val navigateToTab: (String) -> Unit = { targetRoute ->
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val pageTransition = rememberPageTransition()
    val screenSource = rememberGlassSource()
    val screenBackdrop = remember(screenSource) { GlassBackdrop(listOf(screenSource)) }

    CompositionLocalProvider(LocalScreenBackdrop provides screenBackdrop) {
        Box(modifier = modifier.fillMaxSize()) {
            // 1. Aurora Background + Screen Content, recorded for the glass that floats above them
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassSource(screenSource)
            ) {
                ZaikiAuroraBackground(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Dashboard.route,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = pageTransition::enter,
                        exitTransition = pageTransition::exit
                    ) {
                        composable(route = Screen.Dashboard.route) {
                            val viewModel: DashboardViewModel = hiltViewModel()
                            DashboardScreen(
                                viewModel = viewModel,
                                onLogNewTripClick = openLogNewTripSheet,
                                onEditTripClick = openEditTripSheet,
                                onViewAllTripsClick = {
                                    navigateToTab(Screen.TripHistory.route)
                                },
                                onViewRidersClick = {
                                    navigateToTab(Screen.RiderSummary.route)
                                }
                            )
                        }

                        composable(
                            route = Screen.LogTrip.route,
                            arguments = listOf(
                                navArgument("tripId") {
                                    type = NavType.LongType
                                    defaultValue = 0L
                                }
                            )
                        ) {
                            val viewModel: LogTripViewModel = hiltViewModel()
                            LogTripScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            )
                        }

                        composable(route = Screen.TripHistory.route) {
                            val viewModel: TripHistoryViewModel = hiltViewModel()
                            TripHistoryScreen(
                                viewModel = viewModel,
                                onEditTrip = openEditTripSheet,
                                onLogNewTripClick = openLogNewTripSheet
                            )
                        }

                        composable(route = Screen.RiderSummary.route) {
                            val viewModel: RiderSummaryViewModel = hiltViewModel()
                            RiderSummaryScreen(
                                viewModel = viewModel,
                                onLogNewTripClick = openLogNewTripSheet,
                                onEditTripClick = openEditTripSheet
                            )
                        }

                        composable(route = Screen.Settings.route) {
                            val viewModel: SettingsViewModel = hiltViewModel()
                            SettingsScreen(viewModel = viewModel)
                        }
                    }
                }
            }

            // 2. Floating Liquid Glass Navigation Bar, with the page blurring away at both screen edges
            if (showBottomPill) {
                ScrollEdge(
                    backdrop = screenBackdrop,
                    side = ScrollEdgeSide.Top,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = ZaikiDimens.ScrollEdgeTop)))
                )
                ScrollEdge(
                    backdrop = screenBackdrop,
                    side = ScrollEdgeSide.Bottom,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsBottomHeight(
                            WindowInsets.navigationBars.add(WindowInsets(bottom = ZaikiDimens.ScrollEdgeBottom))
                        )
                )
                ZaikiNavPill(
                    items = Screen.bottomNavItems,
                    currentRoute = currentRoute,
                    onNavigate = navigateToTab,
                    backdrop = screenBackdrop,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }

            // 3. Slide-Up Log / Edit Trip Bottom Sheet (similar to Rider Detail / Edit Rider sheet)
            val sheetRequest = activeTripSheet
            if (sheetRequest != null) {
                val logTripViewModel: LogTripViewModel = hiltViewModel()
                LogTripBottomSheet(
                    tripId = sheetRequest.tripId,
                    requestKey = sheetRequest.requestKey,
                    viewModel = logTripViewModel,
                    onDismiss = { activeTripSheet = null }
                )
            }
        }
    }
}
