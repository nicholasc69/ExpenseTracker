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

/**
 * Cloud receipt OCR scanner powered by the Gemini REST API (`gemini-2.5-flash`) with automatic,
 * transparent fallback to on-device [MlKitReceiptScanner].
 *
 * Security and reliability properties:
 * - Passes the user-configured API key via the `x-goog-api-key` HTTP header (never in URL query parameters).
 * - Enforces a 30-second coroutine timeout ([REQUEST_TIMEOUT_MS]), 10s connect / 25s read socket
 *   timeouts, and a 512 KB response size cap ([MAX_RESPONSE_BYTES]).
 * - Checks for a non-blank API key and non-empty URI list *before* decoding any bitmaps, and
 *   always recycles decoded bitmaps in a `finally` block.
 */
object GeminiReceiptScanner {

    private const val TAG = "GeminiReceiptScanner"
    private const val ENGINE_NAME = "Gemini AI"
    private const val GEMINI_ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
    private const val REQUEST_TIMEOUT_MS = 30_000L
    private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB

    /**
     * Internal result wrapper for a Gemini REST API invocation.
     *
     * @property body Raw UTF-8 JSON response body on HTTP 200, or `null` on HTTP error/oversize body.
     * @property errorNote User-facing fallback explanation attached when delegating to on-device OCR.
     */
    private data class ApiCallResult(
        val body: String?,
        val errorNote: String? = null
    )

    /**
     * Scans a single receipt image using Gemini AI, falling back to [MlKitReceiptScanner] on failure.
     *
     * @param context Context used to decode [imageUri] and read default currency preferences.
     * @param imageUri Receipt photo URI (`content://` or `file://`).
     * @param apiKey Optional Gemini API key; if null or blank, immediately delegates to on-device ML Kit.
     * @param defaultCurrency Optional 3-letter ISO currency code fallback when none is visible on the receipt.
     * @return Extracted [OcrScanResult] from Gemini AI or the on-device ML Kit fallback.
     */
    suspend fun scanReceiptWithGemini(
        context: Context,
        imageUri: Uri,
        apiKey: String? = null,
        defaultCurrency: String? = null
    ): OcrScanResult = scanReceiptWithGemini(context, listOf(imageUri), apiKey, defaultCurrency)

    /**
     * Scans one or more receipt images (e.g. multi-page or front/back photos of the same receipt)
     * using Gemini AI on [Dispatchers.IO], falling back to [MlKitReceiptScanner.scanReceiptOnDevice]
     * if [apiKey] is missing, decoding fails, the request times out or errors, or the response is unparseable.
     *
     * Any Gemini failure note is concatenated with the fallback scanner's `errorMessage` so the UI
     * can inform the user why on-device OCR was used.
     *
     * @param context Context used to decode images and resolve default currency preferences.
     * @param imageUris Ordered list of receipt image URIs to analyze together.
     * @param apiKey Optional Gemini API key.
     * @param defaultCurrency Optional 3-letter ISO currency code fallback.
     * @return Extracted [OcrScanResult] from Gemini AI or the on-device fallback.
     */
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

    /**
     * Sends a multimodal `generateContent` HTTP POST request to [GEMINI_ENDPOINT] containing
     * Base64-encoded JPEG images (quality 85) and a structured JSON extraction prompt.
     *
     * Authenticates via the `x-goog-api-key` request header, requests `application/json` output at
     * `temperature = 0.1`, reads the response bounded by [MAX_RESPONSE_BYTES], and maps non-200
     * status codes (`400`/`401`/`403`, `429`, and others) to user-friendly fallback notes.
     *
     * @param apiKey Trimmed non-blank Gemini API key.
     * @param bitmaps Pre-decoded, downsampled receipt bitmaps to include as `inline_data` parts.
     * @param defaultCurrency Three-letter ISO currency code included in the prompt as the default.
     * @return [ApiCallResult] holding either the response body or a friendly error note.
     */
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

    /**
     * Parses the Gemini `generateContent` JSON envelope into an [OcrScanResult].
     *
     * Extracts the first candidate's text part, strips optional Markdown JSON code fences,
     * and normalizes/validates all extracted fields: caps merchant name at 120 chars, rounds finite
     * non-negative amounts via [CurrencyUtils.roundMoney], validates 3-letter ISO currency codes,
     * maps category/payment enums, clamps confidence to `0f..1f`, caps extracted text summary at
     * 1000 chars, and parses `YYYY-MM-DD` dates via [MlKitReceiptScanner.parseIsoDateToMillis].
     *
     * @param responseBody Raw UTF-8 JSON body returned by the Gemini REST API.
     * @param uriStrings Original receipt URI strings to attach to the resulting [OcrScanResult].
     * @param defaultCurrency Fallback 3-letter ISO currency code.
     * @return Parsed [OcrScanResult], or `null` if required candidate/part/text nodes are absent.
     * @throws org.json.JSONException if the envelope or model JSON payload is syntactically invalid.
     */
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

    /**
     * Resolves the default 3-letter ISO currency code from [explicitDefault], falling back to the
     * `"home_currency"` preference in `"spentflow_prefs"` and finally `"USD"`.
     *
     * @param context Context used to read `"spentflow_prefs"`.
     * @param explicitDefault Caller-supplied currency override, if any.
     * @return Validated 3-letter uppercase ISO currency code known to [CurrencyData].
     */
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

    /**
     * Reads the UTF-8 response body from [connection] up to [MAX_RESPONSE_BYTES] (512 KB).
     *
     * @param connection Open [HttpURLConnection] whose input stream will be read and closed.
     * @return Decoded UTF-8 string, or `null` if the response exceeds [MAX_RESPONSE_BYTES].
     */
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
