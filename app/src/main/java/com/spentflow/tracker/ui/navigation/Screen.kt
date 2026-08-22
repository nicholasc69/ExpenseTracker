package com.spentflow.tracker.ui.navigation

sealed class Screen(val route: String) {
    data object Dashboard : Screen("dashboard")
    data object ExpenseList : Screen("expense_list")
    data object AddEditExpense : Screen("add_edit_expense?expenseId={expenseId}&reportId={reportId}&tripId={tripId}") {
        fun createRoute(expenseId: Long? = null, reportId: Long? = null, tripId: Long? = null): String {
            val eId = expenseId ?: -1L
            val rId = reportId ?: -1L
            val tId = tripId ?: -1L
            return "add_edit_expense?expenseId=$eId&reportId=$rId&tripId=$tId"
        }
    }
    data object TripList : Screen("trip_list")
    data object TripDetail : Screen("trip_detail/{tripId}") {
        fun createRoute(tripId: Long): String = "trip_detail/$tripId"
    }
    data object ReportList : Screen("report_list")
    data object ReportDetail : Screen("report_detail/{reportId}") {
        fun createRoute(reportId: Long): String = "report_detail/$reportId"
    }
    data object CreateReport : Screen("create_report")
    data object Analytics : Screen("analytics")
    data object Settings : Screen("settings")
}
