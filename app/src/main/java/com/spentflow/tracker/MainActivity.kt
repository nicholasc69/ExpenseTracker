package com.spentflow.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.spentflow.tracker.ui.navigation.AppNavigation
import com.spentflow.tracker.ui.screens.analytics.AnalyticsViewModel
import com.spentflow.tracker.ui.screens.dashboard.DashboardViewModel
import com.spentflow.tracker.ui.screens.expenses.ExpenseViewModel
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.settings.SettingsViewModel
import com.spentflow.tracker.ui.theme.ExpenseTrackerTheme

import com.spentflow.tracker.ui.screens.trips.TripViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ExpenseTrackerApp
        val expenseRepo = app.expenseRepository
        val reportRepo = app.reportRepository
        val tripRepo = app.tripRepository

        val backupManager = app.backupManager

        val dashboardViewModel = DashboardViewModel(expenseRepo, reportRepo, tripRepo)
        val expenseViewModel = ExpenseViewModel(expenseRepo, reportRepo)
        val reportViewModel = ReportViewModel(reportRepo, expenseRepo)
        val tripViewModel = TripViewModel(tripRepo, expenseRepo, reportRepo)
        val analyticsViewModel = AnalyticsViewModel(expenseRepo, tripRepo)
        val settingsViewModel = SettingsViewModel(expenseRepo, reportRepo, tripRepo, backupManager)

        setContent {
            ExpenseTrackerTheme {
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
