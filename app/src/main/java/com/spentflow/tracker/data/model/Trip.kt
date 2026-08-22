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
    val createdAt: Long = System.currentTimeMillis(),
    val expenses: List<Expense> = emptyList()
) {
    val totalSpent: Double
        get() = expenses.sumOf { CurrencyUtils.convertCurrency(it.amount, it.currency, currency, customExchangeRate) }

    fun totalSpentInHomeCurrency(homeCurrency: String): Double {
        if (expenses.isEmpty()) return 0.0
        return expenses.sumOf { expense ->
            if (customExchangeRate != null && customExchangeRate > 0) {
                if (expense.currency.equals(currency, ignoreCase = true)) {
                    expense.amount * customExchangeRate
                } else {
                    val amtInTripCurr = CurrencyUtils.convertCurrency(expense.amount, expense.currency, currency)
                    amtInTripCurr * customExchangeRate
                }
            } else {
                CurrencyUtils.convertCurrency(expense.amount, expense.currency, homeCurrency)
            }
        }
    }

    val expenseCount: Int
        get() = expenses.size

    val isCurrentlyActive: Boolean
        get() {
            val now = System.currentTimeMillis()
            return now in startDate..endDate || status == TripStatus.ACTIVE
        }

    fun toEntity(): TripEntity {
        return TripEntity(
            id = id,
            destination = destination,
            purpose = purpose,
            startDate = startDate,
            endDate = endDate,
            currency = currency,
            status = status.name,
            customExchangeRate = customExchangeRate,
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
                customExchangeRate = entity.customExchangeRate,
                createdAt = entity.createdAt,
                expenses = expenses
            )
        }
    }
}
