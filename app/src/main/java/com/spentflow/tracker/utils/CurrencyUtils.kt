package com.spentflow.tracker.utils

import android.content.Context
import com.spentflow.tracker.data.model.CurrencyData
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object CurrencyUtils {

    fun formatAmount(amount: Double, currencyCode: String = "USD"): String {
        val currencyInfo = CurrencyData.getCurrency(currencyCode)
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.currency = Currency.getInstance(currencyCode)
            formatter.format(amount)
        } catch (e: Exception) {
            "${currencyInfo.symbol}${String.format(Locale.US, "%.2f", amount)}"
        }
    }

    fun convertCurrency(
        amount: Double,
        fromCurrencyCode: String,
        toCurrencyCode: String,
        customRate: Double? = null,
        context: Context? = null
    ): Double {
        if (fromCurrencyCode.equals(toCurrencyCode, ignoreCase = true)) return amount
        if (customRate != null && customRate > 0) {
            return amount * customRate
        }

        val fromRate = if (context != null) ExchangeRateApi.getCachedRate(context, fromCurrencyCode) else null
        val toRate = if (context != null) ExchangeRateApi.getCachedRate(context, toCurrencyCode) else null

        val effectiveFromRate = fromRate ?: CurrencyData.getCurrency(fromCurrencyCode).rateToUSD
        val effectiveToRate = toRate ?: CurrencyData.getCurrency(toCurrencyCode).rateToUSD

        val amountInUSD = amount / effectiveFromRate
        return amountInUSD * effectiveToRate
    }

    fun convertExpenseToHomeCurrency(
        expense: com.spentflow.tracker.data.model.Expense,
        trips: List<com.spentflow.tracker.data.model.Trip>,
        homeCurrency: String,
        context: Context? = null
    ): Double {
        val trip = if (expense.tripId != null) trips.find { it.id == expense.tripId } else null
        val customRate = trip?.customExchangeRate
        return if (trip != null && customRate != null && customRate > 0) {
            if (expense.currency.equals(trip.currency, ignoreCase = true)) {
                expense.amount * customRate
            } else {
                val amtInTripCurr = convertCurrency(expense.amount, expense.currency, trip.currency, context = context)
                amtInTripCurr * customRate
            }
        } else {
            convertCurrency(expense.amount, expense.currency, homeCurrency, context = context)
        }
    }
}
