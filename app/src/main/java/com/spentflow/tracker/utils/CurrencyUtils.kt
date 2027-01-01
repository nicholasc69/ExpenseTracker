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

/**
 * Thread-safe monetary rounding, currency formatting, and exchange-rate conversion utilities.
 *
 * Conversion uses a three-tier USD-pivoted rate lookup via [resolveRateToUsd]
 * (in-memory live rates -> persisted cache -> bundled static fallback rates in [CurrencyData]),
 * and supports per-trip custom exchange rates when converting expenses to a user's home currency.
 */
object CurrencyUtils {

    /** USD-equivalent policy threshold above which expenses without a receipt are flagged. */
    const val RECEIPT_POLICY_THRESHOLD_USD = 150.0

    private val formatterCache = object : ThreadLocal<MutableMap<String, NumberFormat>>() {
        override fun initialValue(): MutableMap<String, NumberFormat> = HashMap()
    }

    /**
     * Rounds a monetary [amount] to 2 decimal places using [BigDecimal] with [RoundingMode.HALF_UP].
     *
     * @param amount Raw monetary value.
     * @return Value rounded to 2 fractional digits, or `0.0` if [amount] is `NaN` or infinite.
     */
    fun roundMoney(amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Formats [amount] as a currency string using a thread-local [Locale.US] [NumberFormat]
     * configured for [currencyCode].
     *
     * Falls back to `"<symbol><%.2f>"` using [CurrencyData] if [Currency.getInstance] rejects
     * an unrecognized currency code. Non-finite amounts are formatted as `0.0`.
     *
     * @param amount Monetary value to format.
     * @param currencyCode Three-letter ISO 4217 currency code (defaults to `"USD"`).
     * @return Formatted currency string (e.g. `"$45.99"`).
     */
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

    /**
     * Converts [amount] from [fromCurrencyCode] to [toCurrencyCode].
     *
     * Resolution order:
     * 1. Returns `0.0` immediately if [amount] is non-finite.
     * 2. Returns [amount] unchanged if the normalized source and target codes match.
     * 3. Multiplies directly by [customRate] if supplied, finite, and strictly positive.
     * 4. Pivots through USD using rates from [resolveRateToUsd]; returns [amount] unchanged if
     *    either currency's rate is missing or non-positive, and `0.0` on floating-point overflow.
     *
     * @param amount Monetary amount in [fromCurrencyCode].
     * @param fromCurrencyCode Source 3-letter ISO 4217 currency code.
     * @param toCurrencyCode Target 3-letter ISO 4217 currency code.
     * @param customRate Optional direct multiplier (`1 fromCurrency = customRate toCurrency`).
     * @param context Optional Android context allowing lazy hydration of cached rates from preferences.
     * @return Converted monetary amount (unrounded).
     */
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

    /**
     * Converts [expense] into [homeCurrency], honoring any matching custom exchange rate configured
     * on the expense's linked [Trip].
     *
     * Looks up the trip linearly in [trips]; prefer the `Map<Long, Trip>` overload in tight loops.
     *
     * @param expense Expense to convert.
     * @param trips List of candidate trips to match against [Expense.tripId].
     * @param homeCurrency Target 3-letter ISO 4217 home currency code.
     * @param context Optional Android context for cached exchange-rate lookup.
     * @return Expense amount expressed in [homeCurrency] (unrounded).
     */
    fun convertExpenseToHomeCurrency(
        expense: Expense,
        trips: List<Trip>,
        homeCurrency: String,
        context: Context? = null
    ): Double {
        val trip = if (expense.tripId != null) trips.find { it.id == expense.tripId } else null
        return convertExpenseToHomeCurrency(expense, trip, homeCurrency, context)
    }

    /**
     * Converts [expense] into [homeCurrency] using an O(1) trip lookup from [tripsById], honoring
     * any matching trip-level custom exchange rate.
     *
     * @param expense Expense to convert.
     * @param tripsById Map of trip IDs to [Trip] instances.
     * @param homeCurrency Target 3-letter ISO 4217 home currency code.
     * @param context Optional Android context for cached exchange-rate lookup.
     * @return Expense amount expressed in [homeCurrency] (unrounded).
     */
    fun convertExpenseToHomeCurrency(
        expense: Expense,
        tripsById: Map<Long, Trip>,
        homeCurrency: String,
        context: Context? = null
    ): Double {
        val trip = expense.tripId?.let { tripsById[it] }
        return convertExpenseToHomeCurrency(expense, trip, homeCurrency, context)
    }

    /**
     * Checks whether [amount] in [currencyCode] exceeds [RECEIPT_POLICY_THRESHOLD_USD] ($150 USD equivalent).
     *
     * Converts [amount] into USD before comparing so low-unit currencies (such as JPY or ZAR) are
     * evaluated on equal footing with USD expenses.
     *
     * @param amount Monetary amount in [currencyCode].
     * @param currencyCode Source 3-letter ISO 4217 currency code.
     * @param context Optional Android context for cached exchange-rate lookup.
     * @return `true` if the USD-equivalent value strictly exceeds `$150.00`.
     */
    fun exceedsReceiptPolicyThreshold(
        amount: Double,
        currencyCode: String,
        context: Context? = null
    ): Boolean {
        if (!amount.isFinite() || amount <= 0.0) return false
        val usdEquivalent = convertCurrency(amount, currencyCode, "USD", context = context)
        return usdEquivalent.isFinite() && usdEquivalent > RECEIPT_POLICY_THRESHOLD_USD
    }

    /**
     * Core trip-aware home-currency conversion logic.
     *
     * When [trip] defines a finite positive [Trip.customExchangeRate], its [Trip.currency] differs
     * from [homeCurrency], and its [Trip.customExchangeRateHomeCurrency] is either blank (legacy)
     * or matches [homeCurrency], the expense is first converted to [Trip.currency] (if needed) and
     * then multiplied by the trip's custom rate. Otherwise, falls back to standard [convertCurrency].
     *
     * @param expense Expense to convert.
     * @param trip Linked [Trip] for [expense], or `null` if unassigned.
     * @param homeCurrency Target 3-letter ISO 4217 home currency code.
     * @param context Optional Android context for cached exchange-rate lookup.
     * @return Converted amount in [homeCurrency], or `0.0` on non-finite overflow.
     */
    fun convertExpenseToHomeCurrency(
        expense: Expense,
        trip: Trip?,
        homeCurrency: String,
        context: Context? = null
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

    /**
     * Resolves the exchange rate (units of [code] per 1 USD) in priority order:
     * 1. In-memory live cache ([ExchangeRateApi.getRate]).
     * 2. Persisted `SharedPreferences` cache ([ExchangeRateApi.getCachedRate]) when [context] is provided.
     * 3. Bundled static fallback table ([CurrencyData.findCurrency]).
     *
     * @param code Uppercase 3-letter ISO 4217 currency code.
     * @param context Optional Android context enabling preference-backed cache lookup.
     * @return Positive rate relative to 1 USD, or `null` if the currency is unknown.
     */
    private fun resolveRateToUsd(code: String, context: Context?): Double? {
        ExchangeRateApi.getRate(code)?.let { return it }
        if (context != null) {
            ExchangeRateApi.getCachedRate(context, code)?.let { return it }
        }
        return CurrencyData.findCurrency(code)?.rateToUSD
    }
}
