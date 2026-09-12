package com.spentflow.tracker.utils

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ExchangeRateApi {

    private const val API_URL = "https://open.er-api.com/v6/latest/USD"
    private const val PREFS_NAME = "exchange_rates_cache"
    private const val KEY_LAST_UPDATE = "last_update_timestamp"

    private val _rateSyncSignal = MutableStateFlow(System.currentTimeMillis())
    val rateSyncSignal: StateFlow<Long> = _rateSyncSignal.asStateFlow()

    suspend fun fetchAndCacheLatestRates(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL(API_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 8000
            connection.readTimeout = 8000

            if (connection.responseCode == 200) {
                val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(jsonText)

                if (root.optString("result") == "success") {
                    val ratesObj = root.getJSONObject("rates")
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val editor = prefs.edit()

                    val keys = ratesObj.keys()
                    while (keys.hasNext()) {
                        val currency = keys.next()
                        val rate = ratesObj.getDouble(currency)
                        editor.putFloat("rate_$currency", rate.toFloat())
                    }

                    val now = System.currentTimeMillis()
                    editor.putLong(KEY_LAST_UPDATE, now)
                    editor.apply()
                    _rateSyncSignal.value = now
                    return@withContext true
                }
            }
            false
        } catch (e: Exception) {
            android.util.Log.w("ExchangeRateApi", "Failed to fetch exchange rates: ${e.localizedMessage}")
            false
        }
    }

    fun getCachedRate(context: Context, currencyCode: String): Double? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rate = prefs.getFloat("rate_${currencyCode.uppercase()}", -1f)
        return if (rate > 0) rate.toDouble() else null
    }

    fun getLastUpdateTimestamp(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_UPDATE, 0L)
    }
}
