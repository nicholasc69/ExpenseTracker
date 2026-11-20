package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

object GeminiReceiptScanner {

    private const val TAG = "GeminiReceiptScanner"
    private const val ENGINE_NAME = "Gemini AI"
    private const val GEMINI_ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
    private const val REQUEST_TIMEOUT_MS = 30_000L
    private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB

    private data class ApiCallResult(
        val body: String?,
        val errorNote: String? = null
    )

    suspend fun scanReceiptWithGemini(
        context: Context,
        imageUri: Uri,
        apiKey: String? = null,
        defaultCurrency: String? = null
    ): OcrScanResult = scanReceiptWithGemini(context, listOf(imageUri), apiKey, defaultCurrency)

    suspend fun scanReceiptWithGemini(
        context: Context,
        imageUris: List<Uri>,
        apiKey: String? = null,
        defaultCurrency: String? = null
    ): OcrScanResult = withContext(Dispatchers.IO) {
        val effectiveKey = apiKey?.trim().orEmpty()
        val resolvedDefaultCurrency = resolveDefaultCurrency(context, defaultCurrency)
        // Check API key and input URIs BEFORE decoding any bitmaps
        if (imageUris.isEmpty() || effectiveKey.isBlank()) {
            return@withContext MlKitReceiptScanner.scanReceiptOnDevice(context, imageUris, resolvedDefaultCurrency)
        }

        val bitmaps = mutableListOf<Bitmap>()
        var geminiFailureNote: String? = null
        try {
            imageUris.forEach { uri ->
                CameraCaptureHelper.decodeSampledBitmap(context, uri, maxDimension = 1536)?.let {
                    bitmaps.add(it)
                }
            }
            if (bitmaps.isEmpty()) {
                return@withContext MlKitReceiptScanner.scanReceiptOnDevice(context, imageUris, resolvedDefaultCurrency)
            }

            val apiResult = withTimeout(REQUEST_TIMEOUT_MS) {
                callGeminiRestApi(effectiveKey, bitmaps, resolvedDefaultCurrency)
            }
            if (apiResult.body != null) {
                parseGeminiResponse(apiResult.body, imageUris.map { it.toString() }, resolvedDefaultCurrency)?.let {
                    return@withContext it
                }
                geminiFailureNote = "Gemini returned an unreadable response — used on-device OCR instead."
            } else {
                geminiFailureNote = apiResult.errorNote ?: "Gemini API unavailable — used on-device OCR instead."
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Gemini OCR scan failed (${e.javaClass.simpleName}): ${e.message}", e)
            }
            geminiFailureNote = "Gemini scan failed (${e.javaClass.simpleName}) — used on-device OCR instead."
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }

        val fallback = MlKitReceiptScanner.scanReceiptOnDevice(context, imageUris, resolvedDefaultCurrency)
        val combinedNote = listOfNotNull(geminiFailureNote, fallback.errorMessage).joinToString(" ")
        if (combinedNote.isNotBlank()) {
            fallback.copy(errorMessage = combinedNote)
        } else {
            fallback
        }
    }

    private fun callGeminiRestApi(
        apiKey: String,
        bitmaps: List<Bitmap>,
        defaultCurrency: String
    ): ApiCallResult {
        val parts = JSONArray()
        val encoder = Base64.getEncoder()
        bitmaps.forEach { bmp ->
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            val inlineData = JSONObject().apply {
                put("mime_type", "image/jpeg")
                put("data", encoder.encodeToString(baos.toByteArray()))
            }
            parts.put(JSONObject().put("inline_data", inlineData))
        }

        val prompt = """
            Analyze the provided receipt or invoice image(s).
            Multiple images may show different pages or sides of the same receipt.
            Combine information across all images and return ONLY a JSON object with these fields:
            {
              "merchantName": "Store/Vendor Name",
              "amount": 45.99,
              "currency": "$defaultCurrency",
              "date": "2026-11-20",
              "category": "FOOD_DINING",
              "paymentMethod": "PERSONAL_CARD",
              "confidenceScore": 0.96,
              "rawExtractedText": "Brief summary of extracted items"
            }
            Rules:
            - Extract the final grand total paid (NOT subtotal, tax, change, or tendered cash).
            - Currency must be a 3-letter ISO code (e.g. ZAR for South African R prices, USD, EUR, GBP). If no currency symbol is shown, use "$defaultCurrency".
            - Date must be YYYY-MM-DD if visible on the receipt, otherwise "".
            - Allowed categories: FOOD_DINING, TRAVEL, LODGING, OFFICE_SUPPLIES, UTILITIES, SOFTWARE_SERVICES, ENTERTAINMENT, MILEAGE, OTHER.
            - Allowed payment methods: PERSONAL_CARD, CORPORATE_CARD, PERSONAL_CASH, BANK_TRANSFER.
            - If a field cannot be read, set merchantName to "" and amount to 0.0.
        """.trimIndent()
        parts.put(JSONObject().put("text", prompt))

        val requestBody = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.1)
                }
            )
        }.toString()

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(GEMINI_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                // Pass API key in header rather than URL query string
                setRequestProperty("x-goog-api-key", apiKey)
            }

            connection.outputStream.use { out ->
                OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                    writer.write(requestBody)
                    writer.flush()
                }
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                ApiCallResult(body = readBoundedResponse(connection))
            } else {
                val errSnippet = runCatching {
                    connection.errorStream?.bufferedReader()?.use { it.readText().take(200) }
                }.getOrNull()
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Gemini HTTP $code: $errSnippet")
                }
                val friendlyNote = when (code) {
                    400, 401, 403 -> "Gemini API key was rejected (HTTP $code) — used on-device OCR instead."
                    429 -> "Gemini API rate limit reached (HTTP 429) — used on-device OCR instead."
                    else -> "Gemini API returned HTTP $code — used on-device OCR instead."
                }
                ApiCallResult(body = null, errorNote = friendlyNote)
            }
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseGeminiResponse(
        responseBody: String,
        uriStrings: List<String>,
        defaultCurrency: String
    ): OcrScanResult? {
        val root = JSONObject(responseBody)
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val content = candidates.getJSONObject(0).optJSONObject("content") ?: return null
        val parts = content.optJSONArray("parts") ?: return null
        if (parts.length() == 0) return null

        val rawText = parts.getJSONObject(0).optString("text", "").trim()
        if (rawText.isEmpty()) return null

        val cleanedJson = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val json = JSONObject(cleanedJson)
        val merchant = json.optString("merchantName", "").trim().take(120)
        val parsedAmount = json.optDouble("amount", 0.0)
        val amount = if (parsedAmount.isFinite() && parsedAmount >= 0.0) {
            CurrencyUtils.roundMoney(parsedAmount)
        } else {
            0.0
        }
        val rawCurrency = json.optString("currency", defaultCurrency).trim().uppercase()
        val currency = if (rawCurrency.length == 3 && rawCurrency.all { it in 'A'..'Z' }) rawCurrency else defaultCurrency
        val category = ExpenseCategory.fromString(json.optString("category", "OTHER"))
        val paymentMethod = PaymentMethod.fromString(json.optString("paymentMethod", "PERSONAL_CARD"))
        val rawConfidence = json.optDouble("confidenceScore", 0.85)
        val confidence = if (rawConfidence.isFinite()) rawConfidence.toFloat().coerceIn(0f, 1f) else 0.85f
        val extractedSummary = json.optString("rawExtractedText", "").take(1000)
        val extractedDateMillis = MlKitReceiptScanner.parseIsoDateToMillis(json.optString("date", ""))

        return OcrScanResult(
            merchantName = merchant,
            amount = amount,
            currency = currency,
            category = category,
            paymentMethod = paymentMethod,
            confidenceScore = confidence,
            rawExtractedText = extractedSummary,
            receiptUris = uriStrings,
            isSuccess = merchant.isNotEmpty() || amount > 0.0,
            errorMessage = if (merchant.isEmpty() && amount <= 0.0) {
                "Could not reliably extract receipt details. Please review and enter manually."
            } else {
                null
            },
            extractedDateMillis = extractedDateMillis,
            engineUsed = ENGINE_NAME
        )
    }

    private fun resolveDefaultCurrency(context: Context, explicitDefault: String?): String {
        val candidate = explicitDefault?.trim()?.uppercase()
        if (!candidate.isNullOrBlank() && CurrencyData.findCurrency(candidate) != null) {
            return candidate
        }
        return runCatching {
            val stored = context.applicationContext
                .getSharedPreferences("spentflow_prefs", Context.MODE_PRIVATE)
                .getString("home_currency", "USD")
                ?.trim()
                ?.uppercase()
            if (!stored.isNullOrBlank() && CurrencyData.findCurrency(stored) != null) stored else "USD"
        }.getOrDefault("USD")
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
