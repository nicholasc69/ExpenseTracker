package com.spentflow.tracker.data.model

import com.spentflow.tracker.data.local.entity.TripEntity
import com.spentflow.tracker.utils.CurrencyUtils

data class Trip(
    val id: Long = 0,
    val destination: String,
    val purpose: String = "",
    val startDate: Long,
    val endDate: Long,
    val currency: String = "USD",
    val status: TripStatus = TripStatus.ACTIVE,
    val customExchangeRate: Double? = null,
    val customExchangeRateHomeCurrency: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val expenses: List<Expense> = emptyList()
) {
    /**
     * Total spent in the trip's native [currency].
     * Note: [customExchangeRate] defines `1 trip.currency = X homeCurrency` and must NOT
     * be applied when converting other currencies into [currency].
     */
    val totalSpent: Double
        get() = CurrencyUtils.roundMoney(
            expenses.sumOf { CurrencyUtils.convertCurrency(it.amount, it.currency, currency) }
        )

    fun totalSpentInHomeCurrency(homeCurrency: String): Double {
        if (expenses.isEmpty()) return 0.0
        val validCustomRate = customExchangeRate?.takeIf { it.isFinite() && it > 0.0 }
        val rateMatchesHome = customExchangeRateHomeCurrency.isNullOrBlank() ||
            customExchangeRateHomeCurrency.equals(homeCurrency, ignoreCase = true)

        val total = expenses.sumOf { expense ->
            if (validCustomRate != null && rateMatchesHome && !currency.equals(homeCurrency, ignoreCase = true)) {
                val amtInTripCurr = if (expense.currency.equals(currency, ignoreCase = true)) {
                    expense.amount
                } else {
                    CurrencyUtils.convertCurrency(expense.amount, expense.currency, currency)
                }
                amtInTripCurr * validCustomRate
            } else {
                CurrencyUtils.convertCurrency(expense.amount, expense.currency, homeCurrency)
            }
        }
        return CurrencyUtils.roundMoney(total)
    }

    val expenseCount: Int
        get() = expenses.size

    val isCurrentlyActive: Boolean
        get() {
            if (status == TripStatus.COMPLETED) return false
            val now = System.currentTimeMillis()
            return now in startDate..endDate
        }

    fun toEntity(): TripEntity {
        return TripEntity(
            id = id,
            destination = destination.trim(),
            purpose = purpose.trim(),
            startDate = startDate,
            endDate = endDate,
            currency = currency.trim().uppercase(),
            status = status.name,
            customExchangeRate = customExchangeRate?.takeIf { it.isFinite() && it > 0.0 },
            customExchangeRateHomeCurrency = customExchangeRateHomeCurrency?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt
        )
    }

    companion object {
        fun fromEntity(entity: TripEntity, expenses: List<Expense> = emptyList()): Trip {
            return Trip(
                id = entity.id,
                destination = entity.destination,
                purpose = entity.purpose,
                startDate = entity.startDate,
                endDate = entity.endDate,
                currency = entity.currency,
                status = TripStatus.fromString(entity.status),
                customExchangeRate = entity.customExchangeRate?.takeIf { it.isFinite() && it > 0.0 },
                customExchangeRateHomeCurrency = entity.customExchangeRateHomeCurrency,
                createdAt = entity.createdAt,
                expenses = expenses
            )
        }
    }
}
