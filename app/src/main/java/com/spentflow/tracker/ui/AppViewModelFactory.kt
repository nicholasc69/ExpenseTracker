package com.spentflow.tracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.spentflow.tracker.ExpenseTrackerApp
import com.spentflow.tracker.ui.screens.analytics.AnalyticsViewModel
import com.spentflow.tracker.ui.screens.dashboard.DashboardViewModel
import com.spentflow.tracker.ui.screens.expenses.ExpenseViewModel
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.settings.SettingsViewModel
import com.spentflow.tracker.ui.screens.trips.TripViewModel

/**
 * [ViewModelProvider.Factory] implementation that instantiates SpentFlow [ViewModel]s
 * using shared repositories and managers owned by [ExpenseTrackerApp].
 *
 * @property app Application instance supplying repository and backup dependencies.
 */
class AppViewModelFactory(
    private val app: ExpenseTrackerApp
) : ViewModelProvider.Factory {

    /**
     * Creates a new instance of the requested [ViewModel] class wired with its dependencies.
     *
     * Supports [DashboardViewModel], [ExpenseViewModel], [ReportViewModel], [TripViewModel],
     * [AnalyticsViewModel], and [SettingsViewModel].
     *
     * @param modelClass The [Class] of the [ViewModel] to instantiate.
     * @return A newly created instance of [T].
     * @throws IllegalArgumentException If [modelClass] is not recognized by this factory.
     */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> {
                DashboardViewModel(app.expenseRepository, app.reportRepository, app.tripRepository) as T
            }
            modelClass.isAssignableFrom(ExpenseViewModel::class.java) -> {
                ExpenseViewModel(app.applicationContext, app.expenseRepository) as T
            }
            modelClass.isAssignableFrom(ReportViewModel::class.java) -> {
                ReportViewModel(app.applicationContext, app.reportRepository, app.tripRepository) as T
            }
            modelClass.isAssignableFrom(TripViewModel::class.java) -> {
                TripViewModel(app.tripRepository, app.expenseRepository, app.reportRepository) as T
            }
            modelClass.isAssignableFrom(AnalyticsViewModel::class.java) -> {
                AnalyticsViewModel(app.expenseRepository, app.tripRepository) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(
                    appContext = app.applicationContext,
                    expenseRepository = app.expenseRepository,
                    backupManager = app.backupManager
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
