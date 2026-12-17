package com.spentflow.tracker.ui.navigation

/**
 * Closed set of navigation destinations registered in [AppNavigation].
 *
 * @property route Navigation route pattern registered with Jetpack Navigation Compose.
 */
sealed class Screen(val route: String) {
    /** Overview home screen displaying spending summaries, recent expenses, and quick actions. */
    data object Dashboard : Screen("dashboard")

    /** Searchable, filterable list of all expenses (supports two-pane detail editing when unfolded). */
    data object ExpenseList : Screen("expense_list")

    /**
     * Form screen for creating a new expense or editing an existing one.
     * Accepts optional `expenseId`, `reportId`, and `tripId` query arguments (defaulting to `-1L`).
     */
    data object AddEditExpense : Screen("add_edit_expense?expenseId={expenseId}&reportId={reportId}&tripId={tripId}") {
        /**
         * Builds a concrete navigation route for [AddEditExpense], substituting `-1L` for omitted IDs.
         *
         * @param expenseId Existing expense ID to edit, or `null` when creating a new expense.
         * @param reportId Optional report ID to pre-associate with a new expense.
         * @param tripId Optional trip ID to pre-associate with a new expense.
         * @return Populated route string ready for `NavController.navigate`.
         */
        fun createRoute(expenseId: Long? = null, reportId: Long? = null, tripId: Long? = null): String {
            val eId = expenseId ?: -1L
            val rId = reportId ?: -1L
            val tId = tripId ?: -1L
            return "add_edit_expense?expenseId=$eId&reportId=$rId&tripId=$tId"
        }
    }

    /** List of business trips (supports two-pane trip detail preview when unfolded). */
    data object TripList : Screen("trip_list")

    /** Detail view for a single trip identified by its `tripId` path argument. */
    data object TripDetail : Screen("trip_detail/{tripId}") {
        /**
         * Builds a concrete navigation route for [TripDetail].
         *
         * @param tripId Unique ID of the trip to display.
         * @return Populated route string for the requested trip.
         */
        fun createRoute(tripId: Long): String = "trip_detail/$tripId"
    }

    /** List of expense reports (supports two-pane report detail preview when unfolded). */
    data object ReportList : Screen("report_list")

    /** Detail view for a single expense report identified by its `reportId` path argument. */
    data object ReportDetail : Screen("report_detail/{reportId}") {
        /**
         * Builds a concrete navigation route for [ReportDetail].
         *
         * @param reportId Unique ID of the expense report to display.
         * @return Populated route string for the requested report.
         */
        fun createRoute(reportId: Long): String = "report_detail/$reportId"
    }

    /** Wizard screen for assembling and creating a new expense report from unassigned expenses. */
    data object CreateReport : Screen("create_report")

    /** Spending analytics screen with category breakdowns, charts, and trip insights. */
    data object Analytics : Screen("analytics")

    /** Application preferences, default currency, backup/restore, and CSV export screen. */
    data object Settings : Screen("settings")
}
