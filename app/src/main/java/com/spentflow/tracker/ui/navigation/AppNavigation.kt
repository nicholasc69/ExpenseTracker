package com.spentflow.tracker.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spentflow.tracker.ui.adaptive.AdaptiveNavigationMode
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.ReceiptScannerModal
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
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.EmeraldPrimary

/**
 * Descriptor for a top-level destination displayed in the bottom navigation bar or navigation rail.
 *
 * @property title User-visible label for the destination.
 * @property route Navigation route string matching a [Screen] entry.
 * @property selectedIcon Filled icon displayed when this destination is active.
 * @property unselectedIcon Outlined icon displayed when this destination is inactive.
 */
data class BottomNavItem(
    val title: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * Full 6-item list of top-level navigation destinations displayed in the [NavigationRail]
 * on Medium and Expanded displays.
 */
val bottomNavItems = listOf(
    BottomNavItem("Dashboard", Screen.Dashboard.route, AppIcons.Dashboard, AppIcons.DashboardOutlined),
    BottomNavItem("Expenses", Screen.ExpenseList.route, AppIcons.Receipt, AppIcons.ReceiptOutlined),
    BottomNavItem("Trips", Screen.TripList.route, AppIcons.FlightTakeoff, AppIcons.FlightTakeoffOutlined),
    BottomNavItem("Reports", Screen.ReportList.route, AppIcons.Description, AppIcons.DescriptionOutlined),
    BottomNavItem("Analytics", Screen.Analytics.route, AppIcons.Analytics, AppIcons.AnalyticsOutlined),
    BottomNavItem("Settings", Screen.Settings.route, Icons.Filled.Settings, Icons.Outlined.Settings)
)

/**
 * 5 primary destinations shown in the bottom NavigationBar on Compact displays
 * (e.g. Samsung Galaxy Z Fold 8 5.5" 16:10 cover screen) so labels never truncate.
 * Settings remains accessible via top-header action icons on Compact and as the 6th item in NavigationRail when unfolded.
 */
val compactBottomNavItems = bottomNavItems.filterNot { it.route == Screen.Settings.route }

/** Routes that display the leading [NavigationRail] when in rail navigation mode. */
private val TOP_LEVEL_ROUTES = setOf(
    Screen.Dashboard.route,
    Screen.ExpenseList.route,
    Screen.TripList.route,
    Screen.ReportList.route,
    Screen.Analytics.route,
    Screen.Settings.route
)

/** Routes that display the 5-tab [NavigationBar] when in compact navigation mode. */
private val COMPACT_BOTTOM_BAR_ROUTES = TOP_LEVEL_ROUTES - Screen.Settings.route

/**
 * Root navigation container for SpentFlow, wiring all [Screen] routes with adaptive navigation chrome.
 *
 * Adapts automatically to [LocalAdaptiveLayoutInfo]:
 * - Uses a 5-tab bottom [NavigationBar] on compact screens and a 6-item leading [NavigationRail] on
 *   medium/expanded screens.
 * - Preserves selected Trip, Report, and Expense IDs across fold/unfold transitions and promotes
 *   standalone detail routes into their two-pane list-detail hosts when unfolding.
 *
 * @param dashboardViewModel ViewModel supplying dashboard summary and quick-action state.
 * @param expenseViewModel ViewModel managing expenses, editing, and pending OCR auto-fill results.
 * @param reportViewModel ViewModel managing expense reports and report details.
 * @param tripViewModel ViewModel managing business trips and trip details.
 * @param analyticsViewModel ViewModel supplying spending analytics and charts.
 * @param settingsViewModel ViewModel managing app preferences, export, and backup settings.
 * @param navController Navigation controller managing the [NavHost] back stack.
 */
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
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Fold/unfold continuity selection IDs for two-pane list-detail views
    var selectedTripId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedReportId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedExpenseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showRailScannerModal by rememberSaveable { mutableStateOf(false) }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Seamless Cover -> Unfolded transition: if viewing a standalone TripDetail or ReportDetail
    // on the cover screen and unfolding into Two-Pane mode, promote that ID into the two-pane host.
    LaunchedEffect(adaptiveInfo.useTwoPaneListDetail, currentRoute, navBackStackEntry) {
        if (!adaptiveInfo.useTwoPaneListDetail) return@LaunchedEffect
        when (currentRoute) {
            Screen.TripDetail.route -> {
                val activeTripId = navBackStackEntry?.arguments?.getLong("tripId")
                if (activeTripId != null && activeTripId > 0L) {
                    selectedTripId = activeTripId
                    val poppedToList = navController.previousBackStackEntry?.destination?.route == Screen.TripList.route
                    if (poppedToList) {
                        navController.popBackStack()
                    } else {
                        navController.popBackStack()
                        navigateToTab(Screen.TripList.route)
                    }
                }
            }
            Screen.ReportDetail.route -> {
                val activeReportId = navBackStackEntry?.arguments?.getLong("reportId")
                if (activeReportId != null && activeReportId > 0L) {
                    selectedReportId = activeReportId
                    val poppedToList = navController.previousBackStackEntry?.destination?.route == Screen.ReportList.route
                    if (poppedToList) {
                        navController.popBackStack()
                    } else {
                        navController.popBackStack()
                        navigateToTab(Screen.ReportList.route)
                    }
                }
            }
        }
    }

    val useRail = adaptiveInfo.navigationMode == AdaptiveNavigationMode.NAVIGATION_RAIL
    val showRail = useRail && currentRoute in TOP_LEVEL_ROUTES
    val showCompactBottomBar = !useRail && currentRoute in COMPACT_BOTTOM_BAR_ROUTES

    // Keep a single movable NavHost instance so folding/unfolding preserves live composition & scroll state
    val movableNavHost = remember(
        navController,
        dashboardViewModel,
        expenseViewModel,
        reportViewModel,
        tripViewModel,
        analyticsViewModel,
        settingsViewModel
    ) {
        movableContentOf<Modifier> { navHostModifier ->
            val liveAdaptiveInfo = LocalAdaptiveLayoutInfo.current
            val liveCompactSettingsAction: (() -> Unit)? =
                if (liveAdaptiveInfo.navigationMode == AdaptiveNavigationMode.BOTTOM_BAR_COMPACT) {
                    { navController.navigate(Screen.Settings.route) { launchSingleTop = true } }
                } else {
                    null
                }

            NavHost(
                navController = navController,
                startDestination = Screen.Dashboard.route,
                modifier = navHostModifier
            ) {
                composable(Screen.Dashboard.route) {
                    DashboardScreen(
                        viewModel = dashboardViewModel,
                        onNavigateToAddExpense = { expenseId, reportId ->
                            expenseViewModel.setPendingOcrResult(null)
                            if (liveAdaptiveInfo.useTwoPaneListDetail && reportId == null) {
                                selectedExpenseId = expenseId
                                navigateToTab(Screen.ExpenseList.route)
                            } else {
                                navController.navigate(Screen.AddEditExpense.createRoute(expenseId, reportId, null))
                            }
                        },
                        onNavigateToExpenseList = { navigateToTab(Screen.ExpenseList.route) },
                        onNavigateToReportList = { navigateToTab(Screen.ReportList.route) },
                        onNavigateToReportDetail = { reportId ->
                            selectedReportId = reportId
                            if (liveAdaptiveInfo.useTwoPaneListDetail) {
                                navigateToTab(Screen.ReportList.route)
                            } else {
                                navController.navigate(Screen.ReportDetail.createRoute(reportId))
                            }
                        },
                        onNavigateToCreateReport = { navController.navigate(Screen.CreateReport.route) },
                        onReceiptScannedAutoFill = { ocrResult ->
                            expenseViewModel.setPendingOcrResult(ocrResult)
                            navController.navigate(Screen.AddEditExpense.createRoute(null, null, null))
                        },
                        onNavigateToSettings = liveCompactSettingsAction
                    )
                }

                composable(Screen.ExpenseList.route) {
                    ExpenseListScreen(
                        viewModel = expenseViewModel,
                        onNavigateToAddExpense = { expenseId, reportId ->
                            expenseViewModel.setPendingOcrResult(null)
                            if (liveAdaptiveInfo.useTwoPaneListDetail && reportId == null) {
                                selectedExpenseId = expenseId
                            } else {
                                navController.navigate(Screen.AddEditExpense.createRoute(expenseId, reportId, null))
                            }
                        },
                        onReceiptScannedAutoFill = { ocrResult ->
                            expenseViewModel.setPendingOcrResult(ocrResult)
                            if (liveAdaptiveInfo.useTwoPaneListDetail) {
                                selectedExpenseId = null
                            } else {
                                navController.navigate(Screen.AddEditExpense.createRoute(null, null, null))
                            }
                        },
                        selectedExpenseId = selectedExpenseId,
                        onSelectExpense = { id -> selectedExpenseId = id },
                        tripViewModel = tripViewModel,
                        reportViewModel = reportViewModel,
                        onNavigateToSettings = liveCompactSettingsAction
                    )
                }

                composable(Screen.TripList.route) {
                    TripListScreen(
                        viewModel = tripViewModel,
                        onNavigateToTripDetail = { tripId ->
                            selectedTripId = tripId
                            if (!liveAdaptiveInfo.useTwoPaneListDetail) {
                                navController.navigate(Screen.TripDetail.createRoute(tripId))
                            }
                        },
                        selectedTripId = selectedTripId,
                        onSelectTrip = { tripId -> selectedTripId = tripId },
                        onNavigateToAddExpenseToTrip = { tId ->
                            expenseViewModel.setPendingOcrResult(null)
                            navController.navigate(Screen.AddEditExpense.createRoute(null, null, tId))
                        },
                        onNavigateToEditExpense = { expenseId ->
                            expenseViewModel.setPendingOcrResult(null)
                            navController.navigate(Screen.AddEditExpense.createRoute(expenseId, null, null))
                        },
                        onNavigateToReportDetail = { reportId ->
                            selectedReportId = reportId
                            if (liveAdaptiveInfo.useTwoPaneListDetail) {
                                navigateToTab(Screen.ReportList.route)
                            } else {
                                navController.navigate(Screen.ReportDetail.createRoute(reportId))
                            }
                        },
                        onNavigateToSettings = liveCompactSettingsAction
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
                            selectedReportId = reportId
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
                            selectedReportId = reportId
                            if (!liveAdaptiveInfo.useTwoPaneListDetail) {
                                navController.navigate(Screen.ReportDetail.createRoute(reportId))
                            }
                        },
                        onNavigateToCreateReport = { navController.navigate(Screen.CreateReport.route) },
                        selectedReportId = selectedReportId,
                        onSelectReport = { reportId -> selectedReportId = reportId },
                        onNavigateToAddExpenseToReport = { rId ->
                            expenseViewModel.setPendingOcrResult(null)
                            navController.navigate(Screen.AddEditExpense.createRoute(null, rId, null))
                        },
                        onNavigateToEditExpense = { expenseId ->
                            expenseViewModel.setPendingOcrResult(null)
                            navController.navigate(Screen.AddEditExpense.createRoute(expenseId, null, null))
                        },
                        onNavigateToSettings = liveCompactSettingsAction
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
                            selectedReportId = newReportId
                            if (liveAdaptiveInfo.useTwoPaneListDetail) {
                                navController.popBackStack(Screen.CreateReport.route, inclusive = true)
                                navigateToTab(Screen.ReportList.route)
                            } else {
                                navController.navigate(Screen.ReportDetail.createRoute(newReportId)) {
                                    popUpTo(Screen.CreateReport.route) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(Screen.Analytics.route) {
                    AnalyticsScreen(
                        viewModel = analyticsViewModel,
                        onNavigateToSettings = liveCompactSettingsAction
                    )
                }

                composable(Screen.Settings.route) {
                    val canGoBackOnCompact = liveAdaptiveInfo.navigationMode == AdaptiveNavigationMode.BOTTOM_BAR_COMPACT &&
                        navController.previousBackStackEntry != null
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onNavigateBack = if (canGoBackOnCompact) {
                            { navController.popBackStack() }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    if (showRailScannerModal) {
        ReceiptScannerModal(
            onDismiss = { showRailScannerModal = false },
            onReceiptScanned = { ocrResult ->
                showRailScannerModal = false
                expenseViewModel.setPendingOcrResult(ocrResult)
                if (adaptiveInfo.useTwoPaneListDetail) {
                    selectedExpenseId = null
                    navigateToTab(Screen.ExpenseList.route)
                } else {
                    navController.navigate(Screen.AddEditExpense.createRoute(null, null, null))
                }
            }
        )
    }

    val safeBarAndCutoutInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

    if (useRail) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(safeBarAndCutoutInsets)
            ) {
                if (showRail) {
                    val railScrollState = rememberScrollState()
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets(0),
                        header = {
                            if (adaptiveInfo.isCompactHeight) {
                                SmallFloatingActionButton(
                                    onClick = { showRailScannerModal = true },
                                    containerColor = EmeraldPrimary,
                                    contentColor = Color.Black,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.AutoAwesome,
                                        contentDescription = "SmartScan"
                                    )
                                }
                            } else {
                                FloatingActionButton(
                                    onClick = { showRailScannerModal = true },
                                    containerColor = EmeraldPrimary,
                                    contentColor = Color.Black,
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.AutoAwesome,
                                        contentDescription = "SmartScan"
                                    )
                                }
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(railScrollState),
                            verticalArrangement = if (adaptiveInfo.isCompactHeight) {
                                Arrangement.spacedBy(2.dp, Alignment.Top)
                            } else {
                                Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            bottomNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.title
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    movableNavHost(Modifier.fillMaxSize())
                }
            }
        }
    } else {
        Scaffold(
            contentWindowInsets = safeBarAndCutoutInsets,
            bottomBar = {
                if (showCompactBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        compactBottomNavItems.forEach { item ->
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
                                label = {
                                    Text(
                                        text = item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { paddingValues ->
            movableNavHost(
                Modifier
                    .padding(paddingValues)
                    .consumeWindowInsets(paddingValues)
            )
        }
    }
}
