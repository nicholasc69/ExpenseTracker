package com.spentflow.tracker.utils

/**
 * Represents a city suggestion returned by [CityAutocomplete], pairing a destination with its
 * default local currency.
 *
 * @property cityName City name (e.g. `"London"`).
 * @property countryName Country or territory name (e.g. `"United Kingdom"`).
 * @property currencyCode Three-letter ISO 4217 currency code for the city (e.g. `"GBP"`).
 */
data class CitySuggestion(
    val cityName: String,
    val countryName: String,
    val currencyCode: String
) {
    /** Formatted `"City, Country"` display string for dropdown items and trip destination fields. */
    val displayName: String
        get() = "$cityName, $countryName"
}

/**
 * Offline autocomplete provider of popular international business travel destinations and their
 * associated ISO 4217 currencies.
 */
object CityAutocomplete {

    private val POPULAR_CITIES = listOf(
        CitySuggestion("New York", "United States", "USD"),
        CitySuggestion("San Francisco", "United States", "USD"),
        CitySuggestion("Chicago", "United States", "USD"),
        CitySuggestion("Los Angeles", "United States", "USD"),
        CitySuggestion("Seattle", "United States", "USD"),
        CitySuggestion("Boston", "United States", "USD"),
        CitySuggestion("London", "United Kingdom", "GBP"),
        CitySuggestion("Manchester", "United Kingdom", "GBP"),
        CitySuggestion("Edinburgh", "United Kingdom", "GBP"),
        CitySuggestion("Paris", "France", "EUR"),
        CitySuggestion("Frankfurt", "Germany", "EUR"),
        CitySuggestion("Berlin", "Germany", "EUR"),
        CitySuggestion("Munich", "Germany", "EUR"),
        CitySuggestion("Amsterdam", "Netherlands", "EUR"),
        CitySuggestion("Brussels", "Belgium", "EUR"),
        CitySuggestion("Madrid", "Spain", "EUR"),
        CitySuggestion("Barcelona", "Spain", "EUR"),
        CitySuggestion("Rome", "Italy", "EUR"),
        CitySuggestion("Milan", "Italy", "EUR"),
        CitySuggestion("Dublin", "Ireland", "EUR"),
        CitySuggestion("Vienna", "Austria", "EUR"),
        CitySuggestion("Zurich", "Switzerland", "CHF"),
        CitySuggestion("Geneva", "Switzerland", "CHF"),
        CitySuggestion("Tokyo", "Japan", "JPY"),
        CitySuggestion("Osaka", "Japan", "JPY"),
        CitySuggestion("Toronto", "Canada", "CAD"),
        CitySuggestion("Vancouver", "Canada", "CAD"),
        CitySuggestion("Montreal", "Canada", "CAD"),
        CitySuggestion("Sydney", "Australia", "AUD"),
        CitySuggestion("Melbourne", "Australia", "AUD"),
        CitySuggestion("Singapore", "Singapore", "SGD"),
        CitySuggestion("Hong Kong", "Hong Kong", "HKD"),
        CitySuggestion("Johannesburg", "South Africa", "ZAR"),
        CitySuggestion("Cape Town", "South Africa", "ZAR"),
        CitySuggestion("Mumbai", "India", "INR"),
        CitySuggestion("New Delhi", "India", "INR"),
        CitySuggestion("Bengaluru", "India", "INR"),
        CitySuggestion("Dubai", "United Arab Emirates", "AED"),
        CitySuggestion("Abu Dhabi", "United Arab Emirates", "AED"),
        CitySuggestion("Stockholm", "Sweden", "SEK"),
        CitySuggestion("Oslo", "Norway", "NOK"),
        CitySuggestion("Copenhagen", "Denmark", "DKK"),
        CitySuggestion("Seoul", "South Korea", "KRW"),
        CitySuggestion("Shanghai", "China", "CNY"),
        CitySuggestion("Beijing", "China", "CNY"),
        CitySuggestion("Sao Paulo", "Brazil", "BRL"),
        CitySuggestion("Mexico City", "Mexico", "MXN"),
        CitySuggestion("Auckland", "New Zealand", "NZD")
    )

    /**
     * Searches the bundled list of popular cities using a case-insensitive substring match
     * against both [CitySuggestion.cityName] and [CitySuggestion.countryName].
     *
     * @param query User-entered search text (leading and trailing whitespace is ignored).
     * @return Up to 6 matching [CitySuggestion] entries, or an empty list if [query] is blank.
     */
    fun searchLocalCities(query: String): List<CitySuggestion> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        return POPULAR_CITIES.filter {
            it.cityName.lowercase().contains(q) || it.countryName.lowercase().contains(q)
        }.take(6)
    }
}
