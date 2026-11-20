package com.spentflow.tracker.utils

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.spentflow.tracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object ExchangeRateApi {

    private const val TAG = "ExchangeRateApi"
    private const val API_URL = "https://open.er-api.com/v6/latest/USD"
    private const val PREFS_NAME = "exchange_rates_cache"
    private const val KEY_LAST_UPDATE = "last_update_timestamp"
    private const val PREFIX_RATE_STR = "rate_str_"
    private const val PREFIX_RATE_LEGACY = "rate_"
    private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB

    private val fetchMutex = Mutex()
    private val memoryRates = ConcurrentHashMap<String, Double>()

    @Volatile
    private var isHydrated: Boolean = false

    private val _rateSyncSignal = MutableStateFlow(0L)
    val rateSyncSignal: StateFlow<Long> = _rateSyncSignal.asStateFlow()

    private val _lastUpdateTimestamp = MutableStateFlow(0L)
    val lastUpdateTimestamp: StateFlow<Long> = _lastUpdateTimestamp.asStateFlow()

    /**
     * Loads persisted exchange rates into the in-memory cache (call from a background thread).
     */
    fun hydrateFromPrefs(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val allEntries = prefs.all
        for ((key, value) in allEntries) {
            when {
                key.startsWith(PREFIX_RATE_STR) && value is String -> {
                    val code = key.removePrefix(PREFIX_RATE_STR).uppercase()
                    val parsed = value.toDoubleOrNull()
                    if (parsed != null && parsed.isFinite() && parsed > 0.0) {
                        memoryRates[code] = parsed
                    }
                }
                key.startsWith(PREFIX_RATE_LEGACY) && !key.startsWith(PREFIX_RATE_STR) && value is Float -> {
                    val code = key.removePrefix(PREFIX_RATE_LEGACY).uppercase()
                    val parsed = value.toDouble()
                    if (parsed.isFinite() && parsed > 0.0 && !memoryRates.containsKey(code)) {
                        memoryRates[code] = parsed
                    }
                }
            }
        }
        val ts = prefs.getLong(KEY_LAST_UPDATE, 0L)
        _lastUpdateTimestamp.value = ts
        if (ts > 0L) {
            _rateSyncSignal.value = ts
        }
        isHydrated = true
    }

    suspend fun fetchAndCacheLatestRates(context: Context): Boolean = withContext(Dispatchers.IO) {
        fetchMutex.withLock {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(API_URL)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val jsonText = readBoundedResponse(connection) ?: return@withLock false
                    val root = JSONObject(jsonText)

                    if (root.optString("result") == "success") {
                        val ratesObj = root.getJSONObject("rates")
                        val parsedRates = HashMap<String, Double>()
                        val keys = ratesObj.keys()
                        while (keys.hasNext()) {
                            val currency = keys.next().trim().uppercase()
                            val rate = ratesObj.optDouble(currency, Double.NaN)
                            if (currency.length == 3 && rate.isFinite() && rate > 0.0) {
                                parsedRates[currency] = rate
                            }
                        }

                        if (parsedRates.isEmpty()) return@withLock false

                        val now = System.currentTimeMillis()
                        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        prefs.edit {
                            parsedRates.forEach { (currency, rate) ->
                                putString("$PREFIX_RATE_STR$currency", rate.toString())
                            }
                            putLong(KEY_LAST_UPDATE, now)
                        }

                        memoryRates.putAll(parsedRates)
                        isHydrated = true
                        _lastUpdateTimestamp.value = now
                        _rateSyncSignal.value = now
                        return@withLock true
                    }
                } else {
                    connection.errorStream?.close()
                }
                false
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Failed to fetch exchange rates: ${e.javaClass.simpleName}")
                }
                false
            } finally {
                connection?.disconnect()
            }
        }
    }

    /**
     * Pure in-memory rate lookup (thread-safe, zero SharedPreferences I/O).
     */
    fun getRate(currencyCode: String): Double? {
        return memoryRates[currencyCode.trim().uppercase()]?.takeIf { it.isFinite() && it > 0.0 }
    }

    fun getCachedRate(context: Context, currencyCode: String): Double? {
        val code = currencyCode.trim().uppercase()
        memoryRates[code]?.let { return it }
        if (!isHydrated) {
            hydrateFromPrefs(context)
        }
        return memoryRates[code]
    }

    fun getLastUpdateTimestamp(context: Context): Long {
        if (!isHydrated) {
            hydrateFromPrefs(context)
        }
        return _lastUpdateTimestamp.value
    }

    internal fun setMemoryRatesForTest(rates: Map<String, Double>) {
        memoryRates.clear()
        rates.forEach { (k, v) ->
            if (v.isFinite() && v > 0.0) {
                memoryRates[k.trim().uppercase()] = v
            }
        }
        isHydrated = true
    }

    internal fun clearMemoryRatesForTest() {
        memoryRates.clear()
        isHydrated = false
    }

    private fun readBoundedResponse(connection: HttpURLConnection): String? {
        return connection.inputStream.use { input ->
            val buffer = ByteArray(4096)
            val output = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_RESPONSE_BYTES) return null
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }
}
