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

/**
 * Offline on-device receipt OCR engine built on ML Kit Latin Text Recognition.
 *
 * Processing pipeline:
 * 1. Decodes each receipt image via [CameraCaptureHelper.decodeBitmapForOcr] (falling back to
 *    [InputImage.fromFilePath]) and runs resilient multi-pass recognition ([recognizeBitmapResilient]):
 *    upright -> metadata rotations (`90°`, `270°`, `180°`) -> grayscale contrast enhancement for faded thermal paper.
 * 2. Reconstructs horizontal visual rows from ML Kit bounding boxes ([reconstructVisualLines])
 *    so left-column labels and right-column amounts stay paired on the same line.
 * 3. Extracts merchant name, currency (word-boundary ISO codes before symbols), grand total
 *    (3-tier keyword hierarchy excluding subtotals/tax/change), transaction date (ISO, textual,
 *    and DMY/MDY formats), category, and payment method via deterministic heuristics.
 */
object MlKitReceiptScanner {

    private const val TAG = "MlKitReceiptScanner"
    private const val ENGINE_NAME = "On-Device ML Kit"
    private const val OCR_TIMEOUT_MS = 20_000L
    private const val MIN_GOOD_TEXT_ALNUM_CHARS = 18

    /**
     * Bounding-box representation of a single ML Kit recognized line used for row clustering in
     * [reconstructVisualLines].
     *
     * @property text Trimmed text content of the line.
     * @property left Left bounding-box coordinate in image pixels.
     * @property top Top bounding-box coordinate in image pixels.
     * @property right Right bounding-box coordinate in image pixels.
     * @property bottom Bottom bounding-box coordinate in image pixels.
     */
    internal data class PositionedLine(
        val text: String,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        /** Bounding-box height in pixels, clamped to at least `1` to prevent division by zero. */
        val height: Int get() = (bottom - top).coerceAtLeast(1)
        /** Vertical midpoint coordinate of the bounding box in pixels. */
        val centerY: Float get() = (top + bottom) / 2f
    }

    /**
     * Structured receipt fields parsed from OCR lines by [parseReceiptText].
     *
     * @property merchantName Best-effort merchant name, or empty string if undetected.
     * @property amount Extracted grand total rounded to 2 decimal places, or `0.0` if undetected.
     * @property currency Detected or fallback 3-letter ISO 4217 currency code.
     * @property category Keyword-inferred [ExpenseCategory].
     * @property paymentMethod Keyword-inferred [PaymentMethod].
     * @property extractedDateMillis Parsed receipt date at local noon in epoch milliseconds, or `null`.
     * @property confidenceScore Heuristic extraction confidence score in `0.20f..0.90f`.
     */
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

    /**
     * Scans a single receipt image on-device with ML Kit Text Recognition.
     *
     * @param context Context used to decode [imageUri] and read default currency preferences.
     * @param imageUri Receipt photo URI (`content://` or `file://`).
     * @param defaultCurrency Optional 3-letter ISO currency code fallback.
     * @return Extracted [OcrScanResult] tagged with `"On-Device ML Kit"`.
     */
    suspend fun scanReceiptOnDevice(
        context: Context,
        imageUri: Uri,
        defaultCurrency: String? = null
    ): OcrScanResult = scanReceiptOnDevice(context, listOf(imageUri), defaultCurrency)

    /**
     * Scans one or more receipt images on-device on [Dispatchers.IO] using a scoped ML Kit
     * [TextRecognizer] (always closed via `.use`).
     *
     * For each URI, attempts [CameraCaptureHelper.decodeBitmapForOcr] + [recognizeBitmapResilient],
     * falling back to [InputImage.fromFilePath] if bitmap decoding returns `null`. If an OCR pass
     * times out, bitmap recycling is intentionally skipped so native ML Kit cannot read freed
     * pixel memory. Combines visual lines across all pages and parses them via [parseReceiptText].
     *
     * @param context Context used to decode images and resolve default currency preferences.
     * @param imageUris Ordered list of receipt image URIs.
     * @param defaultCurrency Optional 3-letter ISO currency code fallback.
     * @return Extracted [OcrScanResult], including partial-extraction warnings or failure messages.
     */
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

    /**
     * Runs up to three progressive OCR passes on [bitmap] and returns the highest-scoring [Text]:
     * 1. Upright (`0°`), assuming EXIF orientation was normalized during decode.
     * 2. Metadata rotations (`90°`, `270°`, `180°`) with zero bitmap copies if Pass 1 scored below
     *    [MIN_GOOD_TEXT_ALNUM_CHARS] (stops early once score reaches `2 * MIN_GOOD_TEXT_ALNUM_CHARS`).
     * 3. Grayscale contrast-enhanced copy via [CameraCaptureHelper.enhanceReceiptContrast] if text
     *    is still weak (e.g. faded thermal receipts), skipping recycle on timeout to protect native memory.
     *
     * @param recognizer Active ML Kit [TextRecognizer].
     * @param bitmap Upright decoded receipt bitmap.
     * @return Highest-scoring ML Kit [Text] result, or `null` if recognition produced nothing.
     * @throws kotlinx.coroutines.TimeoutCancellationException if an OCR pass exceeds [OCR_TIMEOUT_MS].
     */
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

    /**
     * Executes a single ML Kit OCR pass on [bitmap] with metadata rotation [rotationDegrees],
     * bounded by [OCR_TIMEOUT_MS] (20 seconds).
     *
     * @param recognizer Active ML Kit [TextRecognizer].
     * @param bitmap Source bitmap to inspect.
     * @param rotationDegrees Clockwise rotation metadata (`0`, `90`, `180`, or `270`).
     * @return Recognized ML Kit [Text].
     * @throws kotlinx.coroutines.TimeoutCancellationException if recognition does not finish in time.
     */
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

    /**
     * Computes a heuristic quality score for an OCR pass to select the best orientation/enhancement.
     *
     * Combines the alphanumeric character count with bonuses for detecting a decimal amount (`+20`)
     * and a recognized total keyword (`+25`).
     *
     * @param text ML Kit recognition result to evaluate.
     * @return Non-negative heuristic quality score (`0` for null or blank text).
     */
    private fun scoreRecognizedText(text: Text?): Int {
        if (text == null || text.text.isBlank()) return 0
        val raw = text.text
        val alnumCount = raw.count { it.isLetterOrDigit() }
        val hasDecimalAmount = DECIMAL_AMOUNT_REGEX.containsMatchIn(raw)
        val hasTotalKeyword = TIER1_TOTAL_REGEX.containsMatchIn(raw) || TIER2_TOTAL_REGEX.containsMatchIn(raw)
        return alnumCount + (if (hasDecimalAmount) 20 else 0) + (if (hasTotalKeyword) 25 else 0)
    }

    /**
     * Extracts [PositionedLine] items from ML Kit's block/line bounding boxes and merges them into
     * visual rows via [reconstructVisualLines], falling back to plain newline splitting when no
     * bounding boxes are available.
     *
     * @param result ML Kit [Text] recognition output.
     * @return Ordered list of reconstructed non-blank receipt lines.
     */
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
     *
     * Lines are greedily clustered into the nearest existing row whose vertical center distance is
     * within `max(10px, 0.55 * minHeight)` or whose vertical bounding-box overlap is at least `45%`.
     * Rows are ordered top-to-bottom by average `centerY`, with items within each row ordered
     * left-to-right and joined by double spaces.
     *
     * @param positionedLines Raw bounding-boxed text lines from ML Kit.
     * @return Visually ordered, non-blank horizontal row strings.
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

    /**
     * Parses cleaned visual receipt lines into structured expense fields and assigns a heuristic
     * confidence score (`0.90f` for merchant + amount + date, `0.84f` for merchant + amount,
     * `0.55f` for either alone, `0.20f` for neither).
     *
     * @param lines Ordered visual receipt text lines.
     * @param defaultCurrency Fallback 3-letter ISO currency code (normalized to `"USD"` if invalid).
     * @return [ParsedReceipt] containing all extracted and inferred fields.
     */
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

    /**
     * Extracts the merchant/vendor name from the top of the receipt.
     *
     * Evaluates up to the first 12 lines through [cleanMerchantCandidate] (capping output at 60
     * characters) and falls back to the first line containing at least two letters if all header
     * lines are filtered out.
     *
     * @param lines Non-blank receipt lines ordered top-to-bottom.
     * @return Cleaned merchant name (max 60 characters), or empty string if none found.
     */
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

    /**
     * Filters and normalizes a single candidate header line as a potential merchant name.
     *
     * Rejects boilerplate receipt headers, greetings, phone/tax IDs, URLs/emails, street addresses,
     * standalone dates or amounts, and digit-heavy lines; strips border punctuation and collapses
     * whitespace.
     *
     * @param rawLine Candidate header line.
     * @return Cleaned merchant string with at least 2 letters, or `null` if rejected.
     */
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

    /**
     * Convenience entry point that extracts both the grand total amount and currency code.
     *
     * @param rawText Full newline-joined receipt text used for currency detection.
     * @param lines Ordered visual receipt lines used for total-amount extraction.
     * @param defaultCurrency Fallback 3-letter ISO currency code.
     * @return Pair of `(roundedAmount, isoCurrencyCode)`.
     */
    internal fun extractAmountAndCurrency(
        rawText: String,
        lines: List<String>,
        defaultCurrency: String = "USD"
    ): Pair<Double, String> {
        val currency = detectCurrency(rawText, defaultCurrency)
        val amount = extractTotalAmount(lines)
        return Pair(amount, currency)
    }

    /**
     * Detects the receipt's 3-letter ISO 4217 currency code from [rawText].
     *
     * Checks explicit word-bounded ISO codes first (preventing false substring matches like
     * `"AVOCADO"` -> `CAD` or `"EUROPEAN"` -> `EUR`), then checks unambiguous symbols and compound
     * dollar prefixes (`R$`, `C$`, `A$`, `NZ$`, `S$`, `US$`) before South African `R <amount>`
     * ([ZAR_SYMBOL_REGEX]) and bare `$`.
     *
     * @param rawText Full extracted receipt text.
     * @param defaultCurrency Fallback currency returned when no currency indicator is detected.
     * @return Detected 3-letter ISO currency code, or [defaultCurrency].
     */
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

    /**
     * Extracts the final grand total paid from [lines] using a 3-tier labeled keyword hierarchy:
     * - **Tier 1** ([TIER1_TOTAL_REGEX]): Explicit final totals (`GRAND TOTAL`, `TOTAL DUE`, `AMOUNT PAYABLE`, `TOTAL INCL VAT`).
     * - **Tier 2** ([TIER2_TOTAL_REGEX]): Generic totals (`TOTAL`, `AMOUNT PAID`, `BALANCE`).
     * - **Tier 3** ([TIER3_PAYMENT_REGEX]): Card/payment settlement lines (`VISA`, `EFT`, `PAID`, etc.).
     *
     * Excludes subtotals, discounts, loyalty points, tendered cash/change, item counts, IDs, and
     * pure tax lines (except `TOTAL INCL VAT/TAX`). Supports split-line label + standalone-amount
     * layouts and keeps the *last* match in each tier because final totals appear near the bottom.
     * Falls back to the largest plausible monetary value (`< 1,000,000.0`), preferring
     * currency-prefixed amounts over bare decimals.
     *
     * @param lines Ordered visual receipt lines.
     * @return Grand total rounded to 2 decimal places via [CurrencyUtils.roundMoney], or `0.0` if none found.
     */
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

    /**
     * Extracts all plausible monetary amounts in `(0.0, 1_000_000.0)` from a single receipt [line].
     *
     * Strips inline date tokens first to avoid confusing dotted dates (e.g. `20.11`) with prices,
     * preferring currency-prefixed amounts before falling back to bare decimal amounts.
     *
     * @param line Single visual receipt line.
     * @param allowWholeNumbersWithCurrency Whether integer currency-prefixed amounts (e.g. `R120`) are accepted.
     * @return List of parsed amounts in left-to-right order.
     */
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

    /**
     * Parses a localized monetary number string into a [Double].
     *
     * Handles space and non-breaking-space (`\u00A0`) thousands separators, European decimal commas
     * (`1.249,99` and `249,99`), and US/UK/South African decimal dots (`1,249.99` and `249.99`).
     *
     * @param raw Raw numeric token extracted by regex.
     * @return Parsed [Double], or `null` if [raw] is blank or unparseable.
     */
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

    /**
     * Scans [lines] for a valid receipt transaction date across ISO (`YYYY-MM-DD`), textual DMY
     * (`20 Nov 2026`), textual MDY (`Nov 20, 2026`), and numeric DMY/MDY formats.
     *
     * For ambiguous numeric dates (`XX/YY/ZZZZ`), prefers international `DD/MM/YYYY` and switches
     * to `MM/DD/YYYY` when the second component exceeds 12. Accepts only years in `2015..(currentYear + 1)`.
     *
     * @param lines Ordered visual receipt lines.
     * @return First valid date found as local-noon epoch milliseconds, or `null` if none matched.
     */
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

    /**
     * Parses a strict ISO-8601 local date string (`YYYY-MM-DD`) into local-noon epoch milliseconds
     * if its year falls within `2015..(currentYear + 1)`.
     *
     * Shared with [GeminiReceiptScanner] for consistent date normalization across OCR backends.
     *
     * @param rawDate Candidate `YYYY-MM-DD` date string.
     * @return Epoch milliseconds at `12:00` local time, or `null` if blank, malformed, or out of range.
     */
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

    /**
     * Normalizes a 2-digit (`15..99` -> `2015..2099`) or 4-digit (`2015..2099`) year token.
     *
     * @param rawYear Parsed year integer.
     * @return Normalized 4-digit year, or `null` if out of supported range.
     */
    private fun normalizeYear(rawYear: Int?): Int? {
        if (rawYear == null) return null
        return when {
            rawYear in 2015..2099 -> rawYear
            rawYear in 15..99 -> 2000 + rawYear
            else -> null
        }
    }

    /**
     * Maps an English month name or 3-letter abbreviation (`"Jan"`..`"Dec"`) to its 1-based month number.
     *
     * @param monthStr Month token matched from receipt text.
     * @return Month index `1..12`, or `null` if unrecognized.
     */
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

    /**
     * Validates calendar components (`year in 2015..maxYear`, valid month/day via [LocalDate.of])
     * and converts them to epoch milliseconds at `12:00` in [ZoneId.systemDefault] to avoid
     * midnight DST boundary drift.
     *
     * @param year Four-digit year.
     * @param month Month of year (`1..12`).
     * @param day Day of month (`1..31`).
     * @param maxYear Upper bound for acceptable years (`currentYear + 1`).
     * @return Epoch milliseconds at local noon, or `null` for invalid calendar dates.
     */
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

    /**
     * Resolves the default 3-letter ISO currency code from [explicitDefault], falling back to
     * `"home_currency"` in `"spentflow_prefs"` and finally `"USD"`.
     *
     * @param context Context used to read `"spentflow_prefs"`.
     * @param explicitDefault Optional caller-specified currency override.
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
     * Builds a standardized failed [OcrScanResult] carrying [uriStrings] and a user-facing [message]
     * so users can still attach the photo and fill in details manually.
     *
     * @param uriStrings Original receipt URI strings.
     * @param currency Fallback 3-letter ISO currency code.
     * @param message User-facing diagnostic message.
     * @return Failed [OcrScanResult] with `isSuccess = false` and `confidenceScore = 0f`.
     */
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

    /**
     * Suspends until this Google Play Services [Task] succeeds, fails, or is canceled, respecting
     * coroutine cancellation.
     *
     * @return The resolved task result [T].
     * @throws Exception if the underlying [Task] fails.
     */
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

    /**
     * Infers an [ExpenseCategory] from case-insensitive merchant and line-item keywords in [rawText]
     * (including global and South African retail, fuel, telecom, and cinema chains), defaulting to
     * [ExpenseCategory.OTHER].
     *
     * @param rawText Combined receipt OCR text.
     * @return Best-matching [ExpenseCategory].
     */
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

    /**
     * Infers a [PaymentMethod] from payment settlement keywords in [rawText] (EFT/wire -> bank
     * transfer, cash/change due -> cash, corporate/company/business card -> corporate card),
     * defaulting to [PaymentMethod.PERSONAL_CARD].
     *
     * @param rawText Combined receipt OCR text.
     * @return Best-matching [PaymentMethod].
     */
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
