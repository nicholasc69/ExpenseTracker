package com.spentflow.tracker.ui.screens.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.AnalyticsSummary
import com.spentflow.tracker.data.model.CategorySpend
import com.spentflow.tracker.data.model.MerchantSpend
import com.spentflow.tracker.data.model.MonthlySpend
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils
import com.spentflow.tracker.utils.ExchangeRateApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class AnalyticsViewModel(
    private val expenseRepository: ExpenseRepository,
    private val tripRepository: TripRepository
) : ViewModel() {

    val analyticsData: StateFlow<AnalyticsSummary> = combine(
        expenseRepository.allExpenses,
        tripRepository.allTrips,
        expenseRepository.homeCurrencyFlow,
        ExchangeRateApi.rateSyncSignal
    ) { expenses, trips, homeCurrency, _ ->
        val totalSpent = expenses.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, trips, homeCurrency) }

        // Category Spends
        val catGroups = expenses.groupBy { it.category }
        val catSpends = catGroups.map { (cat, list) ->
            val sum = list.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, trips, homeCurrency) }
            CategorySpend(cat, sum, if (totalSpent > 0) (sum / totalSpent).toFloat() else 0f)
        }.sortedByDescending { it.totalAmount }

        // Monthly Spends
        val monthGroups = expenses.groupBy { DateUtils.formatYearMonthKey(it.date) }
        val monthlySpends = monthGroups.map { (key, list) ->
            val sum = list.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, trips, homeCurrency) }
            val label = if (list.isNotEmpty()) DateUtils.formatMonthName(list.first().date) else key
            MonthlySpend(monthLabel = label, yearMonthKey = key, totalAmount = sum)
        }.sortedBy { it.yearMonthKey }

        // Top Merchants
        val merchantGroups = expenses.groupBy { it.merchant }
        val topMerchants = merchantGroups.map { (merchant, list) ->
            val sum = list.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, trips, homeCurrency) }
            MerchantSpend(merchantName = merchant, count = list.size, totalAmount = sum)
        }.sortedByDescending { it.totalAmount }.take(5)

        AnalyticsSummary(
            totalSpent = totalSpent,
            categorySpends = catSpends,
            monthlySpends = monthlySpends,
            topMerchants = topMerchants,
            currencyCode = homeCurrency
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AnalyticsSummary(0.0, emptyList(), emptyList(), emptyList())
    )
}
