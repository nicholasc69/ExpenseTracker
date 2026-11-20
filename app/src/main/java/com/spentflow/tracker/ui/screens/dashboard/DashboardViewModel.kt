package com.spentflow.tracker.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.CategorySpend
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.ExchangeRateApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val totalSpent: Double = 0.0,
    val totalReportSpent: Double = 0.0,
    val recentExpenses: List<Expense> = emptyList(),
    val activeReports: List<Report> = emptyList(),
    val categorySpends: List<CategorySpend> = emptyList(),
    val currencyCode: String = "USD",
    val isLoading: Boolean = false
)

class DashboardViewModel(
    expenseRepository: ExpenseRepository,
    reportRepository: ReportRepository,
    tripRepository: TripRepository
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        expenseRepository.allExpenses,
        reportRepository.allReports,
        tripRepository.allTrips,
        expenseRepository.homeCurrencyFlow,
        ExchangeRateApi.rateSyncSignal
    ) { expenses, reports, trips, homeCurrency, _ ->
        val tripsById = trips.associateBy { it.id }
        val convertedByExpenseId = HashMap<Long, Double>(expenses.size)
        var totalSpent = 0.0
        var totalReportSpent = 0.0

        for (expense in expenses) {
            val converted = CurrencyUtils.convertExpenseToHomeCurrency(expense, tripsById, homeCurrency)
            convertedByExpenseId[expense.id] = converted
            totalSpent += converted
            if (expense.reportId != null) {
                totalReportSpent += converted
            }
        }

        val roundedTotal = CurrencyUtils.roundMoney(totalSpent)
        val roundedReportTotal = CurrencyUtils.roundMoney(totalReportSpent)

        val categorySpends = expenses.groupBy { it.category }.map { (cat, list) ->
            val sum = CurrencyUtils.roundMoney(list.sumOf { convertedByExpenseId[it.id] ?: 0.0 })
            val pct = if (roundedTotal > 0.0) (sum / roundedTotal).toFloat() else 0f
            CategorySpend(cat, sum, pct)
        }.sortedByDescending { it.totalAmount }

        DashboardUiState(
            totalSpent = roundedTotal,
            totalReportSpent = roundedReportTotal,
            recentExpenses = expenses.take(5),
            activeReports = reports.take(4),
            categorySpends = categorySpends,
            currencyCode = homeCurrency,
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardUiState(isLoading = true)
        )
}
