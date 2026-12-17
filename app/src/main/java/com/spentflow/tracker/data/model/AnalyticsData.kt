package com.spentflow.tracker.data.model

/**
 * Aggregated spending total and share for a single [ExpenseCategory].
 *
 * @property category The expense category represented by this entry.
 * @property totalAmount Total spending in this category converted to the analytics currency.
 * @property percentage Share of overall spending represented by this category.
 */
data class CategorySpend(
    val category: ExpenseCategory,
    val totalAmount: Double,
    val percentage: Float
)

/**
 * Aggregated spending total for a single calendar month.
 *
 * @property monthLabel Human-readable month label for display (e.g., `"Jan"`, `"Feb 2025"`).
 * @property yearMonthKey Sortable year-month identifier (e.g., `"2025-01"`).
 * @property totalAmount Total spending recorded in the month, in the analytics currency.
 */
data class MonthlySpend(
    val monthLabel: String,
    val yearMonthKey: String,
    val totalAmount: Double
)

/**
 * Aggregated spending metrics for an individual merchant.
 *
 * @property merchantName Display name of the merchant.
 * @property count Number of expense transactions associated with this merchant.
 * @property totalAmount Combined spending at this merchant in the analytics currency.
 */
data class MerchantSpend(
    val merchantName: String,
    val count: Int,
    val totalAmount: Double
)

/**
 * Composite analytics snapshot summarizing spending across categories, months, and top merchants.
 *
 * @property totalSpent Overall spending total expressed in [currencyCode].
 * @property categorySpends Breakdown of spending grouped by [ExpenseCategory].
 * @property monthlySpends Chronological monthly spending series.
 * @property topMerchants Ranked list of highest-spend merchants.
 * @property currencyCode ISO 4217 currency code in which all amounts are expressed (defaults to `"USD"`).
 */
data class AnalyticsSummary(
    val totalSpent: Double,
    val categorySpends: List<CategorySpend>,
    val monthlySpends: List<MonthlySpend>,
    val topMerchants: List<MerchantSpend>,
    val currencyCode: String = "USD"
)
