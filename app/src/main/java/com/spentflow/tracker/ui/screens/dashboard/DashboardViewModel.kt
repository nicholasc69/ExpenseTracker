package com.spentflow.tracker.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.CategorySpend
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportStatus
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import com.spentflow.tracker.utils.CurrencyUtils

import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.ExchangeRateApi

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
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository,
    private val tripRepository: TripRepository
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        expenseRepository.allExpenses,
        reportRepository.allReports,
        tripRepository.allTrips,
        expenseRepository.homeCurrencyFlow,
        ExchangeRateApi.rateSyncSignal
    ) { expenses, reports, trips, homeCurrency, _ ->
        val totalSpent = expenses.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, trips, homeCurrency) }
        val totalReportSpent = reports.sumOf { CurrencyUtils.convertCurrency(it.totalAmount, it.currency, homeCurrency) }

        val categoryGroups = expenses.groupBy { it.category }
        val categorySpends = categoryGroups.map { (cat, list) ->
            val sum = list.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, trips, homeCurrency) }
            CategorySpend(cat, sum, if (totalSpent > 0) (sum / totalSpent).toFloat() else 0f)
        }.sortedByDescending { it.totalAmount }

        DashboardUiState(
            totalSpent = totalSpent,
            totalReportSpent = totalReportSpent,
            recentExpenses = expenses.take(5),
            activeReports = reports.take(4),
            categorySpends = categorySpends,
            currencyCode = homeCurrency
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(isLoading = true)
    )
}
