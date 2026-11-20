package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

object MlKitReceiptScanner {

    private const val TAG = "MlKitReceiptScanner"
    private const val ENGINE_NAME = "On-Device ML Kit"
    private const val OCR_TIMEOUT_MS = 20_000L
    private const val MIN_GOOD_TEXT_ALNUM_CHARS = 18

    internal data class PositionedLine(
        val text: String,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        val height: Int get() = (bottom - top).coerceAtLeast(1)
        val centerY: Float get() = (top + bottom) / 2f
    }

    internal data class ParsedReceipt(
        val merchantName: String,
        val amount: Double,
        val currency: String,
        val category: ExpenseCategory,
        val paymentMethod: PaymentMethod,
        val extractedDateMillis: Long?,
        val confidenceScore: Float
    )

    // Matches monetary amounts such as:
    // 1,249.99 | 1 249.99 | 1.249,99 | 249.99 | 249,99 | R 249.99 | $45.99 | R120
    private val CURRENCY_PREFIXED_AMOUNT_REGEX = Regex(
        """(?i)(?<![A-Za-z])(?:ZAR|USD|EUR|GBP|CAD|AUD|NZD|SGD|JPY|INR|CHF|CNY|MXN|BRL|US\$|C\$|CA\$|A\$|AU\$|NZ\$|S\$|R\$|[$€£¥₹]|R(?=\s*[0-9]))\s*([0-9]{1,3}(?:[ ,.][0-9]{3})*[.,][0-9]{2}|[0-9]+[.,][0-9]{2}|[0-9]{1,3}(?:[ ,][0-9]{3})+|[0-9]+)(?![0-9.,])"""
    )

    private val DECIMAL_AMOUNT_REGEX = Regex(
        """(?<![0-9A-Za-z./:-])([0-9]{1,3}(?:[ ,][0-9]{3})+[.,][0-9]{2}|[0-9]{1,3}(?:\.[0-9]{3})+,[0-9]{2}|[0-9]+[.,][0-9]{2})(?![0-9A-Za-z./:-])"""
    )

    private val STANDALONE_AMOUNT_LINE_REGEX = Regex(
        """^\s*(?:(?i)(?:ZAR|USD|EUR|GBP|CAD|AUD|NZD|SGD|JPY|INR|CHF|CNY|MXN|BRL|US\$|C\$|CA\$|A\$|AU\$|NZ\$|S\$|R\$|[$€£¥₹]|R)\s*)?([0-9]{1,3}(?:[ ,.][0-9]{3})*[.,][0-9]{2}|[0-9]+[.,][0-9]{2})\s*(?:(?i)(?:ZAR|USD|EUR|GBP|CAD|AUD|NZD|SGD|JPY|INR|CHF|CNY|MXN|BRL|[$€£¥₹]))?\s*$"""
    )

    private val TIER1_TOTAL_REGEX = Regex(
        """(?i)\b(?:grand\s+total|total\s+due|amount\s+due|balance\s+due|total\s+to\s+pay|to\s+pay|amount\s+payable|net\s+payable|invoice\s+total|sale\s+total|final\s+total|you\s+pay|total\s*\(?\s*incl\.?\s*(?:vat|tax)\s*\)?|total\s+inc\.?\s*(?:vat|tax))\b"""
    )

    private val TIER2_TOTAL_REGEX = Regex(
        """(?i)\b(?:total|amount\s+paid|total\s+paid|net\s+total|order\s+total|card\s+total|payment\s+total|balance)\b"""
    )

    private val TIER3_PAYMENT_REGEX = Regex(
        """(?i)\b(?:visa|mastercard|amex|debit\s+card|credit\s+card|card\s+payment|eft|tap\s+to\s+pay|contactless|apple\s+pay|google\s+pay|snapscan|zapper|paid|payment)\b"""
    )

    private val TOTAL_INCL_TAX_REGEX = Regex(
        """(?i)\btotal\b.*\b(?:incl\.?|inc\.?)\s*(?:vat|tax)\b"""
    )

    private val EXCLUDED_AMOUNT_LINE_REGEX = Regex(
        """(?i)\b(?:sub\s*-?\s*total|subtotal|excl\.?\s*(?:vat|tax)|ex\.?\s*vat|before\s+tax|discount|saving|savings|change|change\s+due|cash\s*back|cashback|tender|tendered|loyalty|points|rewards|rounding|round\s+off|qty|items\s+sold|item\s+count|total\s+items|total\s+qty|total\s+units|total\s+saving|total\s+savings|total\s+discount|vat\s+no|vat\s+reg|reg\s+no|ck\s+no|tel|phone|fax|auth\s+code|ref\s+no|card\s+no|account\s+no|invoice\s+no|receipt\s+no|order\s+no|slip\s+no)\b"""
    )

    private val PURE_TAX_LINE_REGEX = Regex(
        """(?i)\b(?:vat|tax|gst|hst|pst)\b"""
    )

    private val DATE_LINE_REGEX = Regex(
        """(?i)\b(?:\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+\d{2,4}|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+\d{1,2},?\s+\d{2,4})\b"""
    )

    private val PHONE_OR_ID_LINE_REGEX = Regex(
        """(?i)(?:\+?\d[\d\s()-]{8,}\d|\b(?:tel|fax|cell|phone|vat|reg|ck|uid|ref|auth|acc|iban|swift)\b)"""
    )

    // Currency detection regexes (strict word boundaries to prevent "AVOCADO" -> CAD, "EUROPEAN" -> EUR)
    private val ZAR_SYMBOL_REGEX = Regex(
        """(?<![A-Za-z])R\s*[0-9]{1,3}(?:[ ,][0-9]{3})*[.,][0-9]{2}(?![0-9])"""
    )
    private val ISO_CURRENCY_REGEXES: List<Pair<String, Regex>> = listOf(
        "ZAR" to Regex("""\bZAR\b"""),
        "EUR" to Regex("""\bEUR\b"""),
        "GBP" to Regex("""\bGBP\b"""),
        "USD" to Regex("""\bUSD\b"""),
        "CAD" to Regex("""\bCAD\b"""),
        "AUD" to Regex("""\bAUD\b"""),
        "NZD" to Regex("""\bNZD\b"""),
        "SGD" to Regex("""\bSGD\b"""),
        "JPY" to Regex("""\bJPY\b"""),
        "INR" to Regex("""\bINR\b"""),
        "CHF" to Regex("""\bCHF\b"""),
        "CNY" to Regex("""\b(?:CNY|RMB)\b"""),
        "MXN" to Regex("""\bMXN\b"""),
        "BRL" to Regex("""\bBRL\b""")
    )

    private val NON_MERCHANT_LINE_REGEX = Regex(
        """(?i)(?:\b(?:tax\s+invoice|invoice|receipt|welcome|thank\s+you|thanks\s+for|customer\s+copy|merchant\s+copy|cardholder\s+copy|duplicate|reprint|vat\s+no|vat\s+reg|reg\s+no|ck\s+no|company\s+reg|tax\s+no|tel|telephone|phone|cell|fax|cashier|server|operator|till|pos|terminal|station|order\s*#|order\s+no|receipt\s*#|receipt\s+no|invoice\s*#|invoice\s+no|table\s*#?\d*|date|time|p\.?o\.?\s*box|subtotal|sub-total|total|visa|mastercard|debit|credit|approved|transaction|south\s+africa|united\s+states|united\s+kingdom)\b|(?:www\.|https?://|@)|\b(?:shop|unit|suite|floor|level)\s*#?\d+\b|\b\d+\s+(?:street|st|road|rd|avenue|ave|blvd|boulevard|drive|dr|lane|ln)\b)"""
    )

    private val ISO_DATE_REGEX = Regex("""\b(20\d{2})[-/.](\d{1,2})[-/.](\d{1,2})\b""")
    private val DMY_DATE_REGEX = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](20\d{2}|\d{2})\b""")
    private val TEXT_DMY_DATE_REGEX = Regex(
        """(?i)\b(\d{1,2})\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\.?,?\s+(20\d{2}|\d{2})\b"""
    )
    private val TEXT_MDY_DATE_REGEX = Regex(
        """(?i)\b(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\.?\s+(\d{1,2}),?\s+(20\d{2}|\d{2})\b"""
    )

    suspend fun scanReceiptOnDevice(
        context: Context,
        imageUri: Uri,
        defaultCurrency: String? = null
    ): OcrScanResult = scanReceiptOnDevice(context, listOf(imageUri), defaultCurrency)

    suspend fun scanReceiptOnDevice(
        context: Context,
        imageUris: List<Uri>,
        defaultCurrency: String? = null
    ): OcrScanResult = withContext(Dispatchers.IO) {
        val uriStrings = imageUris.map { it.toString() }
        val resolvedDefaultCurrency = resolveDefaultCurrency(context, defaultCurrency)
        if (imageUris.isEmpty()) {
            return@withContext emptyFailureResult(uriStrings, resolvedDefaultCurrency, "No receipt images selected.")
        }

        try {
            val allVisualLines = mutableListOf<String>()
            var decodedAnyImage = false
            var lastError: Exception? = null

            // Always close the native ML Kit TextRecognizer client after scanning
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { recognizer ->
                for (uri in imageUris) {
                    val bitmap = CameraCaptureHelper.decodeBitmapForOcr(context, uri)
                    if (bitmap != null) {
                        decodedAnyImage = true
                        var timedOut = false
                        try {
                            val bestText = recognizeBitmapResilient(recognizer, bitmap)
                            if (bestText != null) {
                                allVisualLines.addAll(extractVisualLines(bestText))
                            }
                        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                            timedOut = true
                            lastError = e
                            if (BuildConfig.DEBUG) {
                                Log.w(TAG, "ML Kit OCR timed out on image", e)
                            }
                        } catch (inner: Exception) {
                            lastError = inner
                            if (BuildConfig.DEBUG) {
                                Log.w(TAG, "Failed to OCR bitmap: ${inner.javaClass.simpleName}: ${inner.message}", inner)
                            }
                        } finally {
                            // Avoid recycling while native ML Kit may still read pixels after a timeout
                            if (!timedOut && !bitmap.isRecycled) {
                                bitmap.recycle()
                            }
                        }
                    } else {
                        // Fallback to ML Kit's native file/content URI loader
                        try {
                            val inputImage = InputImage.fromFilePath(context, uri)
                            decodedAnyImage = true
                            val result = withTimeout(OCR_TIMEOUT_MS) {
                                recognizer.process(inputImage).awaitCancellable()
                            }
                            allVisualLines.addAll(extractVisualLines(result))
                        } catch (inner: Exception) {
                            lastError = inner
                            if (BuildConfig.DEBUG) {
                                Log.w(TAG, "Fallback InputImage.fromFilePath failed: ${inner.javaClass.simpleName}: ${inner.message}", inner)
                            }
                        }
                    }
                }
            }

            val cleanedLines = allVisualLines.map { it.trim() }.filter { it.isNotBlank() }
            if (cleanedLines.isEmpty()) {
                val message = when {
                    !decodedAnyImage ->
                        "Could not read the receipt image file. Try retaking the photo or selecting it from the gallery."
                    lastError != null ->
                        "On-device text recognition encountered an error (${lastError.javaClass.simpleName}). You can still attach the photo and enter details manually."
                    else ->
                        "No readable text was detected. Try holding the receipt flat in good lighting, or attach the photo and enter details manually."
                }
                return@withContext emptyFailureResult(uriStrings, resolvedDefaultCurrency, message)
            }

            val rawText = cleanedLines.joinToString("\n")
            val parsed = parseReceiptText(cleanedLines, resolvedDefaultCurrency)

            val warning = when {
                parsed.amount <= 0.0 && parsed.merchantName.isBlank() ->
                    "Text was read, but merchant and total could not be identified automatically. Review the detected text below or enter manually."
                parsed.amount <= 0.0 ->
                    "Total amount could not be detected automatically. Please verify before saving."
                parsed.merchantName.isBlank() ->
                    "Merchant name could not be detected automatically. Please verify before saving."
                else -> null
            }

            OcrScanResult(
                merchantName = parsed.merchantName,
                amount = parsed.amount,
                currency = parsed.currency,
                category = parsed.category,
                paymentMethod = parsed.paymentMethod,
                confidenceScore = parsed.confidenceScore,
                rawExtractedText = rawText.take(1500),
                receiptUris = uriStrings,
                isSuccess = parsed.merchantName.isNotBlank() || parsed.amount > 0.0,
                errorMessage = warning,
                extractedDateMillis = parsed.extractedDateMillis,
                engineUsed = ENGINE_NAME
            )
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "ML Kit OCR failed: ${e.javaClass.simpleName}: ${e.message}", e)
            }
            emptyFailureResult(
                uriStrings,
                resolvedDefaultCurrency,
                "On-device text recognition failed (${e.javaClass.simpleName}). You can still attach the photo and enter details manually."
            )
        }
    }

    private suspend fun recognizeBitmapResilient(
        recognizer: TextRecognizer,
        bitmap: Bitmap
    ): Text? {
        // Pass 1: Standard upright orientation (EXIF already applied during decode)
        var bestResult = runOcrPass(recognizer, bitmap, 0)
        var bestScore = scoreRecognizedText(bestResult)
        var bestRotation = 0

        // Pass 2: If upright yielded little/no text (e.g. EXIF stripped or rotated sideways photo),
        // try 90, 270, and 180 degrees with zero extra bitmap allocations.
        if (bestScore < MIN_GOOD_TEXT_ALNUM_CHARS) {
            for (rotation in intArrayOf(90, 270, 180)) {
                val candidate = runOcrPass(recognizer, bitmap, rotation)
                val candidateScore = scoreRecognizedText(candidate)
                if (candidateScore > bestScore) {
                    bestResult = candidate
                    bestScore = candidateScore
                    bestRotation = rotation
                }
                if (bestScore >= MIN_GOOD_TEXT_ALNUM_CHARS * 2) {
                    break
                }
            }
        }

        // Pass 3: If text is still weak/empty (faded thermal receipt), retry with contrast-enhanced grayscale.
        if (bestScore < MIN_GOOD_TEXT_ALNUM_CHARS) {
            val enhanced = CameraCaptureHelper.enhanceReceiptContrast(bitmap)
            if (enhanced != null) {
                var enhancedTimedOut = false
                try {
                    val candidate = runOcrPass(recognizer, enhanced, bestRotation)
                    val candidateScore = scoreRecognizedText(candidate)
                    if (candidateScore > bestScore) {
                        bestResult = candidate
                        bestScore = candidateScore
                    }
                    if (bestScore < MIN_GOOD_TEXT_ALNUM_CHARS) {
                        for (rotation in intArrayOf(0, 90, 270)) {
                            if (rotation == bestRotation) continue
                            val alt = runOcrPass(recognizer, enhanced, rotation)
                            val altScore = scoreRecognizedText(alt)
                            if (altScore > bestScore) {
                                bestResult = alt
                                bestScore = altScore
                            }
                            if (bestScore >= MIN_GOOD_TEXT_ALNUM_CHARS) break
                        }
                    }
                } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                    enhancedTimedOut = true
                    throw timeout
                } finally {
                    if (!enhancedTimedOut && !enhanced.isRecycled) {
                        enhanced.recycle()
                    }
                }
            }
        }

        return bestResult
    }

    private suspend fun runOcrPass(
        recognizer: TextRecognizer,
        bitmap: Bitmap,
        rotationDegrees: Int
    ): Text {
        val inputImage = InputImage.fromBitmap(bitmap, rotationDegrees)
        return withTimeout(OCR_TIMEOUT_MS) {
            recognizer.process(inputImage).awaitCancellable()
        }
    }

    private fun scoreRecognizedText(text: Text?): Int {
        if (text == null || text.text.isBlank()) return 0
        val raw = text.text
        val alnumCount = raw.count { it.isLetterOrDigit() }
        val hasDecimalAmount = DECIMAL_AMOUNT_REGEX.containsMatchIn(raw)
        val hasTotalKeyword = TIER1_TOTAL_REGEX.containsMatchIn(raw) || TIER2_TOTAL_REGEX.containsMatchIn(raw)
        return alnumCount + (if (hasDecimalAmount) 20 else 0) + (if (hasTotalKeyword) 25 else 0)
    }

    private fun extractVisualLines(result: Text): List<String> {
        val positioned = mutableListOf<PositionedLine>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                val trimmed = line.text.trim()
                if (trimmed.isEmpty()) continue
                val box = line.boundingBox
                if (box != null) {
                    positioned.add(
                        PositionedLine(
                            text = trimmed,
                            left = box.left,
                            top = box.top,
                            right = box.right,
                            bottom = box.bottom
                        )
                    )
                }
            }
        }
        return if (positioned.isNotEmpty()) {
            reconstructVisualLines(positioned)
        } else {
            result.text.lines().map { it.trim() }.filter { it.isNotBlank() }
        }
    }

    /**
     * Reconstructs visual horizontal rows from ML Kit bounding boxes so left-column labels
     * (e.g. `TOTAL`) and right-column amounts (e.g. `R 249.99`) emitted in separate text blocks
     * are re-paired onto the same line.
     */
    internal fun reconstructVisualLines(positionedLines: List<PositionedLine>): List<String> {
        if (positionedLines.isEmpty()) return emptyList()

        val sorted = positionedLines.sortedWith(compareBy<PositionedLine> { it.centerY }.thenBy { it.left })
        val rows = mutableListOf<MutableList<PositionedLine>>()

        for (item in sorted) {
            var matchedRow: MutableList<PositionedLine>? = null
            var bestDistance = Float.MAX_VALUE

            for (row in rows) {
                val avgCenterY = row.sumOf { it.centerY.toDouble() }.toFloat() / row.size
                val avgHeight = row.sumOf { it.height }.toFloat() / row.size
                val minHeight = minOf(avgHeight, item.height.toFloat())
                val distance = abs(item.centerY - avgCenterY)

                val rowTop = row.minOf { it.top }
                val rowBottom = row.maxOf { it.bottom }
                val overlap = (minOf(rowBottom, item.bottom) - maxOf(rowTop, item.top)).coerceAtLeast(0)
                val overlapRatio = overlap.toFloat() / minHeight.coerceAtLeast(1f)

                val sameRow = distance <= maxOf(10f, minHeight * 0.55f) || overlapRatio >= 0.45f
                if (sameRow && distance < bestDistance) {
                    bestDistance = distance
                    matchedRow = row
                }
            }

            if (matchedRow != null) {
                matchedRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }

        return rows
            .sortedBy { row -> row.sumOf { it.centerY.toDouble() } / row.size }
            .map { row ->
                row.sortedBy { it.left }
                    .joinToString("  ") { it.text.trim() }
                    .trim()
            }
            .filter { it.isNotBlank() }
    }

    internal fun parseReceiptText(
        lines: List<String>,
        defaultCurrency: String = "USD"
    ): ParsedReceipt {
        val cleanedLines = lines.map { it.trim() }.filter { it.isNotBlank() }
        val rawText = cleanedLines.joinToString("\n")
        val normalizedDefault = defaultCurrency.trim().uppercase().takeIf {
            it.length == 3 && it.all { ch -> ch in 'A'..'Z' }
        } ?: "USD"

        val merchant = extractMerchant(cleanedLines)
        val (amount, currency) = extractAmountAndCurrency(rawText, cleanedLines, normalizedDefault)
        val category = inferCategory(rawText)
        val paymentMethod = inferPaymentMethod(rawText)
        val extractedDate = extractReceiptDate(cleanedLines)

        val confidence = when {
            merchant.isNotBlank() && amount > 0.0 && extractedDate != null -> 0.90f
            merchant.isNotBlank() && amount > 0.0 -> 0.84f
            merchant.isNotBlank() || amount > 0.0 -> 0.55f
            else -> 0.20f
        }

        return ParsedReceipt(
            merchantName = merchant,
            amount = amount,
            currency = currency,
            category = category,
            paymentMethod = paymentMethod,
            extractedDateMillis = extractedDate,
            confidenceScore = confidence
        )
    }

    internal fun extractMerchant(lines: List<String>): String {
        val candidates = lines.take(12)
        for (line in candidates) {
            val cleaned = cleanMerchantCandidate(line) ?: continue
            return cleaned.take(60)
        }
        // Fallback: pick first line with at least 2 letters
        val fallback = lines.firstOrNull { line -> line.count { it.isLetter() } >= 2 }
        return fallback
            ?.replace(Regex("""^[*=\-#|:\s]+|[*=\-#|:\s]+$"""), "")
            ?.trim()
            ?.take(60)
            .orEmpty()
    }

    private fun cleanMerchantCandidate(rawLine: String): String? {
        val trimmed = rawLine.trim()
        if (trimmed.length < 2) return null

        if (NON_MERCHANT_LINE_REGEX.containsMatchIn(trimmed)) return null
        if (DATE_LINE_REGEX.containsMatchIn(trimmed) && trimmed.count { it.isLetter() } < 5) return null
        if (STANDALONE_AMOUNT_LINE_REGEX.matches(trimmed)) return null
        if (CURRENCY_PREFIXED_AMOUNT_REGEX.containsMatchIn(trimmed) && trimmed.count { it.isLetter() } < 4) return null

        // Skip lines that look like street addresses starting with building numbers (e.g. "123 Main Rd")
        if (Regex("""^\d{1,5}\s+[A-Za-z]""").containsMatchIn(trimmed)) return null

        val letterCount = trimmed.count { it.isLetter() }
        val digitCount = trimmed.count { it.isDigit() }
        if (letterCount < 2) return null
        if (digitCount > letterCount) return null

        val stripped = trimmed
            .replace(Regex("""^[*=\-#|•·:\s]+|[*=\-#|•·:\s]+$"""), "")
            .replace(Regex("""[^A-Za-z0-9&'.\-/+ ]"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

        return if (stripped.length >= 2 && stripped.count { it.isLetter() } >= 2) {
            stripped
        } else {
            null
        }
    }

    internal fun extractAmountAndCurrency(
        rawText: String,
        lines: List<String>,
        defaultCurrency: String = "USD"
    ): Pair<Double, String> {
        val currency = detectCurrency(rawText, defaultCurrency)
        val amount = extractTotalAmount(lines)
        return Pair(amount, currency)
    }

    internal fun detectCurrency(rawText: String, defaultCurrency: String = "USD"): String {
        // 1. Explicit ISO 4217 currency codes with strict word boundaries
        for ((code, regex) in ISO_CURRENCY_REGEXES) {
            if (regex.containsMatchIn(rawText)) return code
        }

        // 2. Unambiguous currency symbols (check R$ and compound $ prefixes before bare R or $)
        return when {
            rawText.contains("€") -> "EUR"
            rawText.contains("£") -> "GBP"
            rawText.contains("₹") -> "INR"
            rawText.contains("¥") -> "JPY"
            rawText.contains("R$", ignoreCase = true) -> "BRL"
            rawText.contains("C$", ignoreCase = true) || rawText.contains("CA$", ignoreCase = true) -> "CAD"
            rawText.contains("A$", ignoreCase = true) || rawText.contains("AU$", ignoreCase = true) -> "AUD"
            rawText.contains("NZ$", ignoreCase = true) -> "NZD"
            rawText.contains("S$", ignoreCase = true) -> "SGD"
            rawText.contains("US$", ignoreCase = true) -> "USD"
            ZAR_SYMBOL_REGEX.containsMatchIn(rawText) -> "ZAR"
            rawText.contains("$") -> "USD"
            else -> defaultCurrency
        }
    }

    private fun extractTotalAmount(lines: List<String>): Double {
        var tier1Amount: Double? = null
        var tier2Amount: Double? = null
        var tier3Amount: Double? = null

        for (i in lines.indices) {
            val line = lines[i]
            val isInclVatTotal = TOTAL_INCL_TAX_REGEX.containsMatchIn(line)
            val isExcluded = !isInclVatTotal && (
                EXCLUDED_AMOUNT_LINE_REGEX.containsMatchIn(line) ||
                    (PURE_TAX_LINE_REGEX.containsMatchIn(line) && !TIER1_TOTAL_REGEX.containsMatchIn(line))
                )
            if (isExcluded) continue

            val isTier1 = TIER1_TOTAL_REGEX.containsMatchIn(line)
            val isTier2 = !isTier1 && TIER2_TOTAL_REGEX.containsMatchIn(line)
            val isTier3 = !isTier1 && !isTier2 && TIER3_PAYMENT_REGEX.containsMatchIn(line)

            if (!isTier1 && !isTier2 && !isTier3) continue

            var matchedValue = extractAmountsFromLine(line, allowWholeNumbersWithCurrency = true).lastOrNull()

            // Handle split-line receipts where label is on line i and price is alone on line i+1
            if (matchedValue == null && (isTier1 || isTier2) && i + 1 < lines.size) {
                val nextLine = lines[i + 1]
                val nextStandalone = STANDALONE_AMOUNT_LINE_REGEX.find(nextLine)?.groupValues?.getOrNull(1)
                val parsedNext = parseLocalizedNumber(nextStandalone)
                if (parsedNext != null && parsedNext.isFinite() && parsedNext > 0.0 && parsedNext < 1_000_000.0) {
                    matchedValue = parsedNext
                }
            }

            if (matchedValue != null) {
                // Keep the LAST match in each tier because final totals appear at the bottom of receipts
                when {
                    isTier1 -> tier1Amount = matchedValue
                    isTier2 -> tier2Amount = matchedValue
                    isTier3 -> tier3Amount = matchedValue
                }
            }
        }

        val labeledTotal = tier1Amount ?: tier2Amount ?: tier3Amount
        if (labeledTotal != null) {
            return CurrencyUtils.roundMoney(labeledTotal)
        }

        // Fallback: collect plausible monetary amounts from non-excluded lines, preferring currency-prefixed values
        val currencyPrefixedCandidates = mutableListOf<Double>()
        val decimalCandidates = mutableListOf<Double>()

        for (line in lines) {
            if (EXCLUDED_AMOUNT_LINE_REGEX.containsMatchIn(line)) continue
            if (PHONE_OR_ID_LINE_REGEX.containsMatchIn(line)) continue

            val sanitized = DATE_LINE_REGEX.replace(line, " ")
            CURRENCY_PREFIXED_AMOUNT_REGEX.findAll(sanitized).forEach { match ->
                val value = parseLocalizedNumber(match.groupValues[1])
                if (value != null && value.isFinite() && value > 0.0 && value < 1_000_000.0) {
                    currencyPrefixedCandidates.add(value)
                }
            }
            DECIMAL_AMOUNT_REGEX.findAll(sanitized).forEach { match ->
                val value = parseLocalizedNumber(match.groupValues[1])
                if (value != null && value.isFinite() && value > 0.0 && value < 1_000_000.0) {
                    decimalCandidates.add(value)
                }
            }
        }

        val bestFallback = currencyPrefixedCandidates.maxOrNull()
            ?: decimalCandidates.maxOrNull()
            ?: 0.0
        return CurrencyUtils.roundMoney(bestFallback)
    }

    private fun extractAmountsFromLine(line: String, allowWholeNumbersWithCurrency: Boolean): List<Double> {
        val sanitized = DATE_LINE_REGEX.replace(line, " ")
        val results = mutableListOf<Double>()

        // Prefer explicit currency-prefixed amounts on the line first
        CURRENCY_PREFIXED_AMOUNT_REGEX.findAll(sanitized).forEach { match ->
            val token = match.groupValues[1]
            if (!allowWholeNumbersWithCurrency && !token.contains('.') && !token.contains(',')) return@forEach
            val parsed = parseLocalizedNumber(token)
            if (parsed != null && parsed.isFinite() && parsed > 0.0 && parsed < 1_000_000.0) {
                results.add(parsed)
            }
        }
        if (results.isNotEmpty()) return results

        DECIMAL_AMOUNT_REGEX.findAll(sanitized).forEach { match ->
            val parsed = parseLocalizedNumber(match.groupValues[1])
            if (parsed != null && parsed.isFinite() && parsed > 0.0 && parsed < 1_000_000.0) {
                results.add(parsed)
            }
        }
        return results
    }

    internal fun parseLocalizedNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace("\u00A0", " ").replace(" ", "")
        if (cleaned.isEmpty()) return null

        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')

        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    // European style: 1.249,99 -> 1249.99
                    cleaned.replace(".", "").replace(",", ".")
                } else {
                    // US/UK/ZA style: 1,249.99 -> 1249.99
                    cleaned.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val decimals = cleaned.length - lastComma - 1
                if (decimals == 2 && cleaned.count { it == ',' } == 1) {
                    cleaned.replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    internal fun extractReceiptDate(lines: List<String>): Long? {
        val maxYear = LocalDate.now().year + 1

        for (line in lines) {
            ISO_DATE_REGEX.find(line)?.let { m ->
                val year = m.groupValues[1].toIntOrNull()
                val month = m.groupValues[2].toIntOrNull()
                val day = m.groupValues[3].toIntOrNull()
                toValidEpochMillis(year, month, day, maxYear)?.let { return it }
            }

            TEXT_DMY_DATE_REGEX.find(line)?.let { m ->
                val day = m.groupValues[1].toIntOrNull()
                val month = parseMonthAbbreviation(m.groupValues[2])
                val year = normalizeYear(m.groupValues[3].toIntOrNull())
                toValidEpochMillis(year, month, day, maxYear)?.let { return it }
            }

            TEXT_MDY_DATE_REGEX.find(line)?.let { m ->
                val month = parseMonthAbbreviation(m.groupValues[1])
                val day = m.groupValues[2].toIntOrNull()
                val year = normalizeYear(m.groupValues[3].toIntOrNull())
                toValidEpochMillis(year, month, day, maxYear)?.let { return it }
            }

            DMY_DATE_REGEX.find(line)?.let { m ->
                val first = m.groupValues[1].toIntOrNull()
                val second = m.groupValues[2].toIntOrNull()
                val year = normalizeYear(m.groupValues[3].toIntOrNull())
                if (first != null && second != null && year != null) {
                    // Prefer DD/MM/YYYY (international / SA / UK), fall back to MM/DD/YYYY if second > 12
                    val (day, month) = if (second > 12 && first in 1..12) {
                        second to first
                    } else {
                        first to second
                    }
                    toValidEpochMillis(year, month, day, maxYear)?.let { return it }
                }
            }
        }
        return null
    }

    internal fun parseIsoDateToMillis(rawDate: String?): Long? {
        if (rawDate.isNullOrBlank()) return null
        val trimmed = rawDate.trim()
        return runCatching {
            val localDate = LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
            val maxYear = LocalDate.now().year + 1
            if (localDate.year in 2015..maxYear) {
                localDate.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun normalizeYear(rawYear: Int?): Int? {
        if (rawYear == null) return null
        return when {
            rawYear in 2015..2099 -> rawYear
            rawYear in 15..99 -> 2000 + rawYear
            else -> null
        }
    }

    private fun parseMonthAbbreviation(monthStr: String): Int? {
        return when (monthStr.lowercase(Locale.US).take(3)) {
            "jan" -> 1
            "feb" -> 2
            "mar" -> 3
            "apr" -> 4
            "may" -> 5
            "jun" -> 6
            "jul" -> 7
            "aug" -> 8
            "sep" -> 9
            "oct" -> 10
            "nov" -> 11
            "dec" -> 12
            else -> null
        }
    }

    private fun toValidEpochMillis(year: Int?, month: Int?, day: Int?, maxYear: Int): Long? {
        if (year == null || month == null || day == null) return null
        if (year !in 2015..maxYear || month !in 1..12 || day !in 1..31) return null
        return runCatching {
            LocalDate.of(year, month, day)
                .atTime(12, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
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

    private fun emptyFailureResult(
        uriStrings: List<String>,
        currency: String,
        message: String
    ): OcrScanResult {
        return OcrScanResult(
            merchantName = "",
            amount = 0.0,
            currency = currency,
            category = ExpenseCategory.OTHER,
            paymentMethod = PaymentMethod.PERSONAL_CARD,
            confidenceScore = 0f,
            rawExtractedText = "",
            receiptUris = uriStrings,
            isSuccess = false,
            errorMessage = message,
            extractedDateMillis = null,
            engineUsed = ENGINE_NAME
        )
    }

    private suspend fun <T> Task<T>.awaitCancellable(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    private fun inferCategory(rawText: String): ExpenseCategory {
        val text = rawText.lowercase(Locale.US)
        return when {
            text.contains("restaurant") || text.contains("cafe") || text.contains("coffee") ||
                text.contains("food") || text.contains("burger") || text.contains("bistro") ||
                text.contains("pizza") || text.contains("bakery") || text.contains("sushi") ||
                text.contains("grill") || text.contains("diner") || text.contains("deli") ||
                text.contains("starbucks") || text.contains("mcdonald") || text.contains("kfc") ||
                text.contains("nando") || text.contains("spur") || text.contains("wimpy") ||
                text.contains("mugg") || text.contains("seattle") || text.contains("vida") ||
                text.contains("woolworths") || text.contains("checkers") || text.contains("pick n pay") ||
                text.contains("spar") || text.contains("shoprite") || text.contains("grocery") ||
                text.contains("supermarket") -> ExpenseCategory.FOOD_DINING

            text.contains("flight") || text.contains("airline") || text.contains("uber") ||
                text.contains("bolt") || text.contains("lyft") || text.contains("taxi") ||
                text.contains("train") || text.contains("gautrain") || text.contains("parking") ||
                text.contains("toll") || text.contains("engen") || text.contains("shell") ||
                text.contains("sasol") || text.contains("caltex") || text.contains("astron") ||
                text.contains("petrol") || text.contains("diesel") || text.contains("fuel") ||
                text.contains("unleaded") -> ExpenseCategory.TRAVEL

            text.contains("hotel") || text.contains("hilton") || text.contains("marriott") ||
                text.contains("airbnb") || text.contains("lodging") || text.contains("lodge") ||
                text.contains("guesthouse") || text.contains("resort") || text.contains("inn") -> ExpenseCategory.LODGING

            text.contains("staples") || text.contains("paper") || text.contains("office") ||
                text.contains("depot") || text.contains("stationery") || text.contains("waltons") ||
                text.contains("pna") -> ExpenseCategory.OFFICE_SUPPLIES

            text.contains("software") || text.contains("cloud") || text.contains("google") ||
                text.contains("adobe") || text.contains("aws") || text.contains("microsoft") ||
                text.contains("openai") || text.contains("github") -> ExpenseCategory.SOFTWARE_SERVICES

            text.contains("electric") || text.contains("water") || text.contains("mobile") ||
                text.contains("verizon") || text.contains("vodacom") || text.contains("mtn") ||
                text.contains("telkom") || text.contains("eskom") || text.contains("fibre") ||
                text.contains("internet") -> ExpenseCategory.UTILITIES

            text.contains("cinema") || text.contains("ster-kinekor") || text.contains("nu metro") ||
                text.contains("theatre") || text.contains("ticket") || text.contains("concert") -> ExpenseCategory.ENTERTAINMENT

            else -> ExpenseCategory.OTHER
        }
    }

    private fun inferPaymentMethod(rawText: String): PaymentMethod {
        val text = rawText.lowercase(Locale.US)
        return when {
            text.contains("eft") || text.contains("bank transfer") || text.contains("wire transfer") -> PaymentMethod.BANK_TRANSFER
            text.contains("cash") || text.contains("change due") -> PaymentMethod.PERSONAL_CASH
            text.contains("corporate") || text.contains("company card") || text.contains("business card") -> PaymentMethod.CORPORATE_CARD
            else -> PaymentMethod.PERSONAL_CARD
        }
    }
}
