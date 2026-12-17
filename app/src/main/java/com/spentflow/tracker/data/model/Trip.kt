package com.spentflow.tracker.data.model

import com.spentflow.tracker.data.local.entity.TripEntity
import com.spentflow.tracker.utils.CurrencyUtils

/**
 * Domain model representing a business or travel trip along with its associated [expenses].
 *
 * @property id Unique database identifier (`0` for an unsaved trip).
 * @property destination Name of the trip destination or city.
 * @property purpose Optional reason or description of the trip.
 * @property startDate Trip start timestamp as epoch milliseconds.
 * @property endDate Trip end timestamp as epoch milliseconds.
 * @property currency Primary ISO 4217 3-letter currency code used during the trip.
 * @property status Lifecycle status of the trip.
 * @property customExchangeRate Optional user-specified conversion rate where
 *   `1 [currency] = customExchangeRate [customExchangeRateHomeCurrency]`.
 * @property customExchangeRateHomeCurrency ISO 4217 home currency code that [customExchangeRate]
 *   targets, or `null` if bound to any home currency.
 * @property createdAt Trip creation timestamp as epoch milliseconds.
 * @property expenses Expenses currently linked to this trip.
 */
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

    /**
     * Calculates the total spent across all [expenses] expressed in [homeCurrency].
     *
     * When a finite positive [customExchangeRate] is configured, [currency] differs from
     * [homeCurrency], and [customExchangeRateHomeCurrency] is either unset or matches
     * [homeCurrency], each expense is converted into the trip's native [currency] (if needed)
     * and multiplied by [customExchangeRate]. Otherwise, standard [CurrencyUtils.convertCurrency]
     * conversion to [homeCurrency] is used.
     *
     * @param homeCurrency Target ISO 4217 home currency code.
     * @return Rounded total spend in [homeCurrency], or `0.0` when [expenses] is empty.
     */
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

    /** Total number of expenses linked to this trip. */
    val expenseCount: Int
        get() = expenses.size

    /**
     * Whether the trip is currently in progress: not [TripStatus.COMPLETED] and the current
     * system timestamp falls within `[startDate, endDate]` inclusive.
     */
    val isCurrentlyActive: Boolean
        get() {
            if (status == TripStatus.COMPLETED) return false
            val now = System.currentTimeMillis()
            return now in startDate..endDate
        }

    /**
     * Converts this domain model into a Room [TripEntity] ready for persistence.
     *
     * Trims [destination] and [purpose], uppercases currency codes, and discards non-finite
     * or non-positive [customExchangeRate] values.
     *
     * @return The corresponding [TripEntity].
     */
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
        /**
         * Maps a persisted Room [TripEntity] and its associated [expenses] into a [Trip] domain model.
         *
         * Filters out any invalid (non-finite or non-positive) [TripEntity.customExchangeRate].
         *
         * @param entity Persisted database entity.
         * @param expenses Expenses linked to this trip (defaults to empty).
         * @return Hydrated [Trip] domain instance.
         */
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
