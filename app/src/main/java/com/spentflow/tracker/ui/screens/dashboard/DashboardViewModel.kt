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

    fun seedSampleDataIfEmpty(force: Boolean = false) {
        viewModelScope.launch {
            if (!expenseRepository.hasSeededData || force) {
                if (force) {
                    expenseRepository.clearAllData()
                    reportRepository.clearAllData()
                }

                // Create Sample Reports
                val report1Id = reportRepository.createReport(
                    title = "San Francisco Tech Summit 2026",
                    description = "Travel & client meetings in SF downtown",
                    currency = "USD"
                )

                val report2Id = reportRepository.createReport(
                    title = "Q3 Office Supplies & Subscriptions",
                    description = "Hardware accessories, software licenses & team lunch",
                    currency = "USD"
                )

                // Create Sample Expenses
                val sampleExpenses = listOf(
                    Expense(
                        merchant = "Marriott Marquis SFO",
                        amount = 450.00,
                        category = ExpenseCategory.LODGING,
                        date = System.currentTimeMillis() - (86400000L * 2),
                        notes = "2 nights room charges",
                        reportId = report1Id,
                        isReimbursable = true,
                        paymentMethod = PaymentMethod.CORPORATE_CARD,
                        receiptUri = "content://sample/receipt_hotel.jpg"
                    ),
                    Expense(
                        merchant = "United Airlines",
                        amount = 320.50,
                        category = ExpenseCategory.TRAVEL,
                        date = System.currentTimeMillis() - (86400000L * 5),
                        notes = "Roundtrip Flight SFO",
                        reportId = report1Id,
                        isReimbursable = true,
                        paymentMethod = PaymentMethod.CORPORATE_CARD,
                        receiptUri = "content://sample/receipt_flight.jpg"
                    ),
                    Expense(
                        merchant = "Uber Technologies",
                        amount = 42.80,
                        category = ExpenseCategory.TRAVEL,
                        date = System.currentTimeMillis() - (86400000L * 1),
                        notes = "Airport transfer ride",
                        reportId = report1Id,
                        isReimbursable = true,
                        paymentMethod = PaymentMethod.PERSONAL_CARD,
                        receiptUri = "content://sample/receipt_uber.jpg"
                    ),
                    Expense(
                        merchant = "GitHub Copilot Enterprise",
                        amount = 120.00,
                        category = ExpenseCategory.SOFTWARE_SERVICES,
                        date = System.currentTimeMillis() - (86400000L * 10),
                        notes = "Annual team license renewal",
                        reportId = report2Id,
                        isReimbursable = true,
                        paymentMethod = PaymentMethod.CORPORATE_CARD
                    ),
                    Expense(
                        merchant = "Chipotle Mexican Grill",
                        amount = 28.50,
                        category = ExpenseCategory.FOOD_DINING,
                        date = System.currentTimeMillis() - (86400000L * 3),
                        notes = "Team lunch discussion",
                        reportId = report2Id,
                        isReimbursable = true,
                        paymentMethod = PaymentMethod.PERSONAL_CASH,
                        receiptUri = "content://sample/receipt_lunch.jpg"
                    ),
                    Expense(
                        merchant = "Apple Store",
                        amount = 149.00,
                        category = ExpenseCategory.OFFICE_SUPPLIES,
                        date = System.currentTimeMillis() - (86400000L * 12),
                        notes = "USB-C Multi-port Adapter & Cables",
                        reportId = report2Id,
                        isReimbursable = true,
                        paymentMethod = PaymentMethod.PERSONAL_CARD,
                        isFlagged = true,
                        flagReason = "Receipt required for expenses over \$100.00"
                    )
                )

                expenseRepository.insertExpenses(sampleExpenses)
                expenseRepository.hasSeededData = true
            }
        }
    }
}
