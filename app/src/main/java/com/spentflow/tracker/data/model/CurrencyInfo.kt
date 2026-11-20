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

    fun findCurrency(code: String): CurrencyInfo? {
        return currencyByCode[code.trim().uppercase()]
    }

    fun getCurrency(code: String): CurrencyInfo {
        return findCurrency(code) ?: SUPPORTED_CURRENCIES.first()
    }
}
