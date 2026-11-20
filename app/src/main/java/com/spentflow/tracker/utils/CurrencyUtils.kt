package com.spentflow.tracker.utils

import android.content.Context
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Trip
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object CurrencyUtils {

    private val formatterCache = object : ThreadLocal<MutableMap<String, NumberFormat>>() {
        override fun initialValue(): MutableMap<String, NumberFormat> = HashMap()
    }

    fun roundMoney(amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun formatAmount(amount: Double, currencyCode: String = "USD"): String {
        val safeAmount = if (amount.isFinite()) amount else 0.0
        val normalized = currencyCode.trim().uppercase()
        val currencyInfo = CurrencyData.getCurrency(normalized)
        return try {
            val cache = formatterCache.get()!!
            val formatter = cache.getOrPut(normalized) {
                NumberFormat.getCurrencyInstance(Locale.US).apply {
                    currency = Currency.getInstance(normalized)
                }
            }
            formatter.format(safeAmount)
        } catch (_: Exception) {
            "${currencyInfo.symbol}${String.format(Locale.US, "%.2f", safeAmount)}"
        }
    }

    fun convertCurrency(
        amount: Double,
        fromCurrencyCode: String,
        toCurrencyCode: String,
        customRate: Double? = null,
        context: Context? = null
    ): Double {
        if (!amount.isFinite()) return 0.0
        val fromCode = fromCurrencyCode.trim().uppercase()
        val toCode = toCurrencyCode.trim().uppercase()
        if (fromCode == toCode) return amount

        if (customRate != null && customRate.isFinite() && customRate > 0.0) {
            val converted = amount * customRate
            return if (converted.isFinite()) converted else 0.0
        }

        val fromRate = resolveRateToUsd(fromCode, context)
        val toRate = resolveRateToUsd(toCode, context)
        if (fromRate == null || toRate == null || fromRate <= 0.0 || toRate <= 0.0) {
            return amount
        }

        val amountInUsd = amount / fromRate
        val converted = amountInUsd * toRate
        return if (converted.isFinite()) converted else 0.0
    }

    fun convertExpenseToHomeCurrency(
        expense: Expense,
        trips: List<Trip>,
        homeCurrency: String,
        context: Context? = null
    ): Double {
        val trip = if (expense.tripId != null) trips.find { it.id == expense.tripId } else null
        return convertExpenseToHomeCurrency(expense, trip, homeCurrency, context)
    }

    fun convertExpenseToHomeCurrency(
        expense: Expense,
        tripsById: Map<Long, Trip>,
        homeCurrency: String,
        context: Context? = null
    ): Double {
        val trip = expense.tripId?.let { tripsById[it] }
        return convertExpenseToHomeCurrency(expense, trip, homeCurrency, context)
    }

    private fun convertExpenseToHomeCurrency(
        expense: Expense,
        trip: Trip?,
        homeCurrency: String,
        context: Context?
    ): Double {
        val customRate = trip?.customExchangeRate?.takeIf { it.isFinite() && it > 0.0 }
        val rateMatchesHome = trip != null && (
            trip.customExchangeRateHomeCurrency.isNullOrBlank() ||
                trip.customExchangeRateHomeCurrency.equals(homeCurrency, ignoreCase = true)
            )
        return if (trip != null && customRate != null && rateMatchesHome &&
            !trip.currency.equals(homeCurrency, ignoreCase = true)
        ) {
            val amtInTripCurr = if (expense.currency.equals(trip.currency, ignoreCase = true)) {
                expense.amount
            } else {
                convertCurrency(expense.amount, expense.currency, trip.currency, context = context)
            }
            val result = amtInTripCurr * customRate
            if (result.isFinite()) result else 0.0
        } else {
            convertCurrency(expense.amount, expense.currency, homeCurrency, context = context)
        }
    }

    private fun resolveRateToUsd(code: String, context: Context?): Double? {
        ExchangeRateApi.getRate(code)?.let { return it }
        if (context != null) {
            ExchangeRateApi.getCachedRate(context, code)?.let { return it }
        }
        return CurrencyData.findCurrency(code)?.rateToUSD
    }
}
