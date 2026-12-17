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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel that aggregates recorded expenses into an [AnalyticsSummary] converted to the user's
 * home currency.
 *
 * Reactively combines all expenses, trips (for trip-scoped currency conversion rules), the active
 * home currency preference, and exchange rate sync events, computing totals on [Dispatchers.Default].
 *
 * @param expenseRepository Repository providing recorded expenses and the home currency preference.
 * @param tripRepository Repository providing trips used to resolve currency conversion rates.
 */
class AnalyticsViewModel(
    expenseRepository: ExpenseRepository,
    tripRepository: TripRepository
) : ViewModel() {

    /**
     * Reactive [StateFlow] emitting the latest [AnalyticsSummary] in the user's home currency.
     *
     * Aggregates total spending, per-category breakdowns sorted descending by amount, chronological
     * monthly spending totals, and the top 5 merchants by total spend. All monetary values are
     * rounded via [CurrencyUtils.roundMoney]. Starts with an empty summary and remains active
     * while subscribed with a 5-second stop timeout.
     */
    val analyticsData: StateFlow<AnalyticsSummary> = combine(
        expenseRepository.allExpenses,
        tripRepository.allTrips,
        expenseRepository.homeCurrencyFlow,
        ExchangeRateApi.rateSyncSignal
    ) { expenses, trips, homeCurrency, _ ->
        val tripsById = trips.associateBy { it.id }
        val convertedByExpenseId = HashMap<Long, Double>(expenses.size)
        var rawTotal = 0.0

        for (expense in expenses) {
            val converted = CurrencyUtils.convertExpenseToHomeCurrency(expense, tripsById, homeCurrency)
            convertedByExpenseId[expense.id] = converted
            rawTotal += converted
        }
        val totalSpent = CurrencyUtils.roundMoney(rawTotal)

        val catSpends = expenses.groupBy { it.category }.map { (cat, list) ->
            val sum = CurrencyUtils.roundMoney(list.sumOf { convertedByExpenseId[it.id] ?: 0.0 })
            CategorySpend(cat, sum, if (totalSpent > 0.0) (sum / totalSpent).toFloat() else 0f)
        }.sortedByDescending { it.totalAmount }

        val monthlySpends = expenses.groupBy { DateUtils.formatYearMonthKey(it.date) }.map { (key, list) ->
            val sum = CurrencyUtils.roundMoney(list.sumOf { convertedByExpenseId[it.id] ?: 0.0 })
            val label = if (list.isNotEmpty()) DateUtils.formatMonthName(list.first().date) else key
            MonthlySpend(monthLabel = label, yearMonthKey = key, totalAmount = sum)
        }.sortedBy { it.yearMonthKey }

        val topMerchants = expenses.groupBy { it.merchant.trim() }.map { (merchant, list) ->
            val sum = CurrencyUtils.roundMoney(list.sumOf { convertedByExpenseId[it.id] ?: 0.0 })
            MerchantSpend(merchantName = merchant, count = list.size, totalAmount = sum)
        }.sortedByDescending { it.totalAmount }.take(5)

        AnalyticsSummary(
            totalSpent = totalSpent,
            categorySpends = catSpends,
            monthlySpends = monthlySpends,
            topMerchants = topMerchants,
            currencyCode = homeCurrency
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AnalyticsSummary(0.0, emptyList(), emptyList(), emptyList())
        )
}
