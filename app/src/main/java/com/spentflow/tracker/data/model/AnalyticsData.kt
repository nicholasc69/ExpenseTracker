package com.spentflow.tracker.data.model

data class CategorySpend(
    val category: ExpenseCategory,
    val totalAmount: Double,
    val percentage: Float
)

data class MonthlySpend(
    val monthLabel: String,
    val yearMonthKey: String,
    val totalAmount: Double
)

data class MerchantSpend(
    val merchantName: String,
    val count: Int,
    val totalAmount: Double
)

data class AnalyticsSummary(
    val totalSpent: Double,
    val categorySpends: List<CategorySpend>,
    val monthlySpends: List<MonthlySpend>,
    val topMerchants: List<MerchantSpend>,
    val currencyCode: String = "USD"
)
