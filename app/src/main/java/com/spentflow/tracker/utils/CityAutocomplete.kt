package com.spentflow.tracker.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CitySuggestion(
    val cityName: String,
    val countryName: String,
    val currencyCode: String
) {
    val displayName: String
        get() = "$cityName, $countryName"
}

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
        CitySuggestion("Seoul", "South Korea", "KRW")
    )

    fun searchLocalCities(query: String): List<CitySuggestion> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        return POPULAR_CITIES.filter {
            it.cityName.lowercase().contains(q) || it.countryName.lowercase().contains(q)
        }.take(6)
    }

    suspend fun searchOnlineCities(query: String): List<CitySuggestion> = withContext(Dispatchers.IO) {
        val localMatches = searchLocalCities(query)
        if (localMatches.isNotEmpty()) return@withContext localMatches

        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&addressdetails=1&limit=5")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "SpentFlowAndroidApp/1.0")
            conn.connectTimeout = 4000
            conn.readTimeout = 4000

            if (conn.responseCode == 200) {
                val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
                val array = JSONArray(jsonText)
                val results = mutableListOf<CitySuggestion>()

                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val address = obj.optJSONObject("address") ?: continue
                    val city = address.optString("city", address.optString("town", address.optString("state", "")))
                    val country = address.optString("country", "")
                    val countryCode = address.optString("country_code", "").uppercase()

                    if (city.isNotBlank() && country.isNotBlank()) {
                        val currency = mapCountryCodeToCurrency(countryCode)
                        results.add(CitySuggestion(city, country, currency))
                    }
                }
                if (results.isNotEmpty()) return@withContext results
            }
        } catch (e: Exception) {
            android.util.Log.w("CityAutocomplete", "Online city search failed: ${e.localizedMessage}")
        }
        return@withContext searchLocalCities(query)
    }

    private fun mapCountryCodeToCurrency(countryCode: String): String {
        return when (countryCode) {
            "US" -> "USD"
            "GB" -> "GBP"
            "FR", "DE", "IT", "ES", "NL", "BE", "AT", "IE", "FI", "PT", "GR" -> "EUR"
            "JP" -> "JPY"
            "CA" -> "CAD"
            "AU" -> "AUD"
            "ZA" -> "ZAR"
            "CH" -> "CHF"
            "IN" -> "INR"
            "SG" -> "SGD"
            "CN" -> "CNY"
            "BR" -> "BRL"
            "MX" -> "MXN"
            "KR" -> "KRW"
            "SE" -> "SEK"
            "NO" -> "NOK"
            "DK" -> "DKK"
            "AE" -> "AED"
            else -> "USD"
        }
    }
}
