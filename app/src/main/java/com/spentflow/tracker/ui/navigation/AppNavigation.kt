package com.spentflow.tracker.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spentflow.tracker.ui.screens.analytics.AnalyticsScreen
import com.spentflow.tracker.ui.screens.analytics.AnalyticsViewModel
import com.spentflow.tracker.ui.screens.dashboard.DashboardScreen
import com.spentflow.tracker.ui.screens.dashboard.DashboardViewModel
import com.spentflow.tracker.ui.screens.expenses.AddEditExpenseScreen
import com.spentflow.tracker.ui.screens.expenses.ExpenseListScreen
import com.spentflow.tracker.ui.screens.expenses.ExpenseViewModel
import com.spentflow.tracker.ui.screens.reports.CreateReportScreen
import com.spentflow.tracker.ui.screens.reports.ReportDetailScreen
import com.spentflow.tracker.ui.screens.reports.ReportListScreen
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.settings.SettingsScreen
import com.spentflow.tracker.ui.screens.settings.SettingsViewModel
import com.spentflow.tracker.ui.screens.trips.TripDetailScreen
import com.spentflow.tracker.ui.screens.trips.TripListScreen
import com.spentflow.tracker.ui.screens.trips.TripViewModel

data class BottomNavItem(
    val title: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem("Dashboard", Screen.Dashboard.route, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    BottomNavItem("Expenses", Screen.ExpenseList.route, Icons.Filled.Receipt, Icons.Outlined.Receipt),
    BottomNavItem("Trips", Screen.TripList.route, Icons.Filled.FlightTakeoff, Icons.Outlined.FlightTakeoff),
    BottomNavItem("Reports", Screen.ReportList.route, Icons.Filled.Description, Icons.Outlined.Description),
    BottomNavItem("Analytics", Screen.Analytics.route, Icons.Filled.Analytics, Icons.Outlined.Analytics),
    BottomNavItem("Settings", Screen.Settings.route, Icons.Filled.Settings, Icons.Outlined.Settings)
)

private val BOTTOM_BAR_ROUTES = setOf(
    Screen.Dashboard.route,
    Screen.ExpenseList.route,
    Screen.TripList.route,
    Screen.ReportList.route,
    Screen.Analytics.route,
    Screen.Settings.route
)

@Composable
fun AppNavigation(
    dashboardViewModel: DashboardViewModel,
    expenseViewModel: ExpenseViewModel,
    reportViewModel: ReportViewModel,
    tripViewModel: TripViewModel,
    analyticsViewModel: AnalyticsViewModel,
    settingsViewModel: SettingsViewModel,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in BOTTOM_BAR_ROUTES

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.title
                                )
                            },
                            label = { Text(item.title) }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(paddingValues)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onNavigateToAddExpense = { expenseId, reportId ->
                        expenseViewModel.setPendingOcrResult(null)
                        navController.navigate(Screen.AddEditExpense.createRoute(expenseId, reportId, null))
                    },
                    onNavigateToExpenseList = { navigateToTab(Screen.ExpenseList.route) },
                    onNavigateToReportList = { navigateToTab(Screen.ReportList.route) },
                    onNavigateToReportDetail = { reportId ->
                        navController.navigate(Screen.ReportDetail.createRoute(reportId))
                    },
                    onNavigateToCreateReport = { navController.navigate(Screen.CreateReport.route) },
                    onReceiptScannedAutoFill = { ocrResult ->
                        expenseViewModel.setPendingOcrResult(ocrResult)
                        navController.navigate(Screen.AddEditExpense.createRoute(null, null, null))
                    }
                )
            }

            composable(Screen.ExpenseList.route) {
                ExpenseListScreen(
                    viewModel = expenseViewModel,
                    onNavigateToAddExpense = { expenseId, reportId ->
                        expenseViewModel.setPendingOcrResult(null)
                        navController.navigate(Screen.AddEditExpense.createRoute(expenseId, reportId, null))
                    },
                    onReceiptScannedAutoFill = { ocrResult ->
                        expenseViewModel.setPendingOcrResult(ocrResult)
                        navController.navigate(Screen.AddEditExpense.createRoute(null, null, null))
                    }
                )
            }

            composable(Screen.TripList.route) {
                TripListScreen(
                    viewModel = tripViewModel,
                    onNavigateToTripDetail = { tripId ->
                        navController.navigate(Screen.TripDetail.createRoute(tripId))
                    }
                )
            }

            composable(
                route = Screen.TripDetail.route,
                arguments = listOf(navArgument("tripId") { type = NavType.LongType })
            ) { backStackEntry ->
                val tripId = backStackEntry.arguments?.getLong("tripId")
                if (tripId == null || tripId <= 0L) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                    return@composable
                }
                TripDetailScreen(
                    tripId = tripId,
                    viewModel = tripViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToAddExpenseToTrip = { tId ->
                        expenseViewModel.setPendingOcrResult(null)
                        navController.navigate(Screen.AddEditExpense.createRoute(null, null, tId))
                    },
                    onNavigateToEditExpense = { expenseId ->
                        expenseViewModel.setPendingOcrResult(null)
                        navController.navigate(Screen.AddEditExpense.createRoute(expenseId, null, null))
                    },
                    onNavigateToReportDetail = { reportId ->
                        navController.navigate(Screen.ReportDetail.createRoute(reportId))
                    }
                )
            }

            composable(
                route = Screen.AddEditExpense.route,
                arguments = listOf(
                    navArgument("expenseId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("reportId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("tripId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { backStackEntry ->
                val expenseIdArg = backStackEntry.arguments?.getLong("expenseId")
                val reportIdArg = backStackEntry.arguments?.getLong("reportId")
                val tripIdArg = backStackEntry.arguments?.getLong("tripId")

                val expenseId = if (expenseIdArg != null && expenseIdArg > 0) expenseIdArg else null
                val reportId = if (reportIdArg != null && reportIdArg > 0) reportIdArg else null
                val tripId = if (tripIdArg != null && tripIdArg > 0) tripIdArg else null

                AddEditExpenseScreen(
                    expenseId = expenseId,
                    prefilledReportId = reportId,
                    prefilledTripId = tripId,
                    viewModel = expenseViewModel,
                    tripViewModel = tripViewModel,
                    reportViewModel = reportViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.ReportList.route) {
                ReportListScreen(
                    viewModel = reportViewModel,
                    onNavigateToReportDetail = { reportId ->
                        navController.navigate(Screen.ReportDetail.createRoute(reportId))
                    },
                    onNavigateToCreateReport = { navController.navigate(Screen.CreateReport.route) }
                )
            }

            composable(
                route = Screen.ReportDetail.route,
                arguments = listOf(navArgument("reportId") { type = NavType.LongType })
            ) { backStackEntry ->
                val reportId = backStackEntry.arguments?.getLong("reportId")
                if (reportId == null || reportId <= 0L) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                    return@composable
                }
                ReportDetailScreen(
                    reportId = reportId,
                    viewModel = reportViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToAddExpenseToReport = { rId ->
                        expenseViewModel.setPendingOcrResult(null)
                        navController.navigate(Screen.AddEditExpense.createRoute(null, rId, null))
                    },
                    onNavigateToEditExpense = { expenseId ->
                        expenseViewModel.setPendingOcrResult(null)
                        navController.navigate(Screen.AddEditExpense.createRoute(expenseId, null, null))
                    }
                )
            }

            composable(Screen.CreateReport.route) {
                CreateReportScreen(
                    reportViewModel = reportViewModel,
                    expenseViewModel = expenseViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onReportCreated = { newReportId ->
                        navController.navigate(Screen.ReportDetail.createRoute(newReportId)) {
                            popUpTo(Screen.CreateReport.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Analytics.route) {
                AnalyticsScreen(viewModel = analyticsViewModel)
            }

            composable(Screen.Settings.route) {
                SettingsScreen(viewModel = settingsViewModel)
            }
        }
    }
}
