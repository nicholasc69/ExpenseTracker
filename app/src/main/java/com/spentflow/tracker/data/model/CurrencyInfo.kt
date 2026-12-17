package com.spentflow.tracker.data.model

/**
 * Metadata and fallback exchange rate for a supported currency.
 *
 * @property code ISO 4217 3-letter uppercase currency code (e.g., `"USD"`, `"EUR"`).
 * @property symbol Currency symbol used for formatting amounts (e.g., `"$"`, `"€"`).
 * @property name Full human-readable currency name (e.g., `"US Dollar"`).
 * @property rateToUSD Baseline conversion rate relative to USD, where `1 USD = rateToUSD` units
 *   of this currency.
 */
data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val rateToUSD: Double // 1 USD = rateToUSD unit
)

/**
 * Static registry of currencies supported by SpentFlow along with case-insensitive lookup helpers.
 */
object CurrencyData {
    /**
     * Ordered catalog of all built-in supported currencies and their fallback USD exchange rates.
     * The first element (`USD`) serves as the default fallback currency.
     */
    val SUPPORTED_CURRENCIES = listOf(
        CurrencyInfo("USD", "$", "US Dollar", 1.0),
        CurrencyInfo("EUR", "€", "Euro", 0.92),
        CurrencyInfo("GBP", "£", "British Pound", 0.79),
        CurrencyInfo("JPY", "¥", "Japanese Yen", 152.4),
        CurrencyInfo("CAD", "CA$", "Canadian Dollar", 1.36),
        CurrencyInfo("AUD", "A$", "Australian Dollar", 1.51),
        CurrencyInfo("INR", "₹", "Indian Rupee", 83.9),
        CurrencyInfo("ZAR", "R", "South African Rand", 18.2),
        CurrencyInfo("CHF", "CHF", "Swiss Franc", 0.88),
        CurrencyInfo("SGD", "S$", "Singapore Dollar", 1.34),
        CurrencyInfo("HKD", "HK$", "Hong Kong Dollar", 7.82),
        CurrencyInfo("AED", "AED", "UAE Dirham", 3.67),
        CurrencyInfo("SEK", "kr", "Swedish Krona", 10.65),
        CurrencyInfo("NOK", "kr", "Norwegian Krone", 10.95),
        CurrencyInfo("DKK", "kr", "Danish Krone", 6.87),
        CurrencyInfo("KRW", "₩", "South Korean Won", 1380.0),
        CurrencyInfo("CNY", "¥", "Chinese Yuan", 7.24),
        CurrencyInfo("BRL", "R$", "Brazilian Real", 5.65),
        CurrencyInfo("MXN", "MX$", "Mexican Peso", 19.8),
        CurrencyInfo("NZD", "NZ$", "New Zealand Dollar", 1.66)
    )

    private val currencyByCode: Map<String, CurrencyInfo> =
        SUPPORTED_CURRENCIES.associateBy { it.code.uppercase() }

    /**
     * Looks up a [CurrencyInfo] by its ISO 4217 currency code, ignoring surrounding whitespace and case.
     *
     * @param code ISO currency code to search for.
     * @return The matching [CurrencyInfo], or `null` if [code] is not in [SUPPORTED_CURRENCIES].
     */
    fun findCurrency(code: String): CurrencyInfo? {
        return currencyByCode[code.trim().uppercase()]
    }

    /**
     * Resolves a [CurrencyInfo] by its ISO 4217 currency code, falling back to USD when unknown.
     *
     * @param code ISO currency code to resolve.
     * @return The matching [CurrencyInfo], or the default currency (`USD`) if not found.
     */
    fun getCurrency(code: String): CurrencyInfo {
        return findCurrency(code) ?: SUPPORTED_CURRENCIES.first()
    }
}
