package com.spentflow.tracker.data.model

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val rateToUSD: Double // 1 USD = rateToUSD unit
)

object CurrencyData {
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
        CurrencyInfo("SGD", "S$", "Singapore Dollar", 1.34)
    )

    fun getCurrency(code: String): CurrencyInfo {
        return SUPPORTED_CURRENCIES.find { it.code.equals(code, ignoreCase = true) }
            ?: SUPPORTED_CURRENCIES.first()
    }
}
