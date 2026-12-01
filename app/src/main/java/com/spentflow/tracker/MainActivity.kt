package com.spentflow.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import com.spentflow.tracker.ui.AppViewModelFactory
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.adaptive.rememberAdaptiveLayoutInfo
import com.spentflow.tracker.ui.navigation.AppNavigation
import com.spentflow.tracker.ui.screens.analytics.AnalyticsViewModel
import com.spentflow.tracker.ui.screens.dashboard.DashboardViewModel
import com.spentflow.tracker.ui.screens.expenses.ExpenseViewModel
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.settings.SettingsViewModel
import com.spentflow.tracker.ui.screens.trips.TripViewModel
import com.spentflow.tracker.ui.theme.ExpenseTrackerTheme

class MainActivity : ComponentActivity() {

    private val viewModelFactory by lazy {
        AppViewModelFactory(application as ExpenseTrackerApp)
    }

    private val dashboardViewModel: DashboardViewModel by viewModels { viewModelFactory }
    private val expenseViewModel: ExpenseViewModel by viewModels { viewModelFactory }
    private val reportViewModel: ReportViewModel by viewModels { viewModelFactory }
    private val tripViewModel: TripViewModel by viewModels { viewModelFactory }
    private val analyticsViewModel: AnalyticsViewModel by viewModels { viewModelFactory }
    private val settingsViewModel: SettingsViewModel by viewModels { viewModelFactory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val adaptiveLayoutInfo = rememberAdaptiveLayoutInfo(activity = this)
            ExpenseTrackerTheme {
                CompositionLocalProvider(LocalAdaptiveLayoutInfo provides adaptiveLayoutInfo) {
                    AppNavigation(
                        dashboardViewModel = dashboardViewModel,
                        expenseViewModel = expenseViewModel,
                        reportViewModel = reportViewModel,
                        tripViewModel = tripViewModel,
                        analyticsViewModel = analyticsViewModel,
                        settingsViewModel = settingsViewModel
                    )
                }
            }
        }
    }
}
