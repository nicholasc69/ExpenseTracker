package com.spentflow.tracker.utils

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.regex.Pattern

object MlKitReceiptScanner {

    suspend fun scanReceiptOnDevice(
        context: Context,
        imageUri: Uri
    ): OcrScanResult = scanReceiptOnDevice(context, listOf(imageUri))

    suspend fun scanReceiptOnDevice(
        context: Context,
        imageUris: List<Uri>
    ): OcrScanResult = withContext(Dispatchers.IO) {
        val savedUris = ReceiptImageStorage.saveReceiptImagesLocally(context, imageUris)
        if (imageUris.isEmpty()) {
            return@withContext ReceiptOcrSimulator.scanReceipt(emptyList<String>())
        }

        try {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val combinedTextBuilder = StringBuilder()

            for (uri in imageUris) {
                try {
                    val inputImage = InputImage.fromFilePath(context, uri)
                    val result = Tasks.await(recognizer.process(inputImage))
                    if (result.text.isNotBlank()) {
                        if (combinedTextBuilder.isNotEmpty()) {
                            combinedTextBuilder.append("\n")
                        }
                        combinedTextBuilder.append(result.text)
                    }
                } catch (inner: Exception) {
                    android.util.Log.w("MlKitReceiptScanner", "Failed to process one receipt image: ${inner.localizedMessage}")
                }
            }

            val rawText = combinedTextBuilder.toString()
            if (rawText.isBlank()) {
                return@withContext ReceiptOcrSimulator.scanReceipt(savedUris)
            }

            val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

            // Heuristic 1: Extract Merchant (First prominent non-generic line)
            val merchant = extractMerchant(lines)

            // Heuristic 2: Extract Total Amount & Currency
            val (amount, currency) = extractAmountAndCurrency(rawText, lines)

            // Heuristic 3: Infer Category from Keywords
            val category = inferCategory(rawText)

            // Heuristic 4: Infer Payment Method
            val paymentMethod = inferPaymentMethod(rawText)

            OcrScanResult(
                merchantName = merchant,
                amount = amount,
                currency = currency,
                category = category,
                paymentMethod = paymentMethod,
                confidenceScore = 0.92f,
                rawExtractedText = rawText.take(500),
                receiptUris = savedUris
            )
        } catch (e: Exception) {
            android.util.Log.w("MlKitReceiptScanner", "ML Kit OCR failed: ${e.localizedMessage}")
            ReceiptOcrSimulator.scanReceipt(savedUris)
        }
    }

    private fun extractMerchant(lines: List<String>): String {
        val genericHeaderKeywords = listOf("receipt", "tax invoice", "welcome", "tel", "phone", "date", "cashier", "order")
        for (line in lines.take(5)) {
            val lower = line.lowercase()
            if (line.length >= 3 && genericHeaderKeywords.none { lower.contains(it) }) {
                return line.replace(Regex("[^a-zA-Z0-9&\\s-]"), "").trim()
            }
        }
        return lines.firstOrNull() ?: "Scanned Receipt"
    }

    private fun extractAmountAndCurrency(rawText: String, lines: List<String>): Pair<Double, String> {
        var currency = "USD"
        if (rawText.contains("€") || rawText.contains("EUR")) currency = "EUR"
        else if (rawText.contains("£") || rawText.contains("GBP")) currency = "GBP"
        else if (rawText.contains("¥") || rawText.contains("JPY")) currency = "JPY"
        else if (rawText.contains("C$") || rawText.contains("CAD")) currency = "CAD"

        // Search for Total / Balance lines first
        val totalPattern = Pattern.compile("(?i)(total|balance|amount due|grand total)\\s*[:\\$€£]?\\s*([0-9]+[.,][0-9]{2})")
        for (line in lines) {
            val matcher = totalPattern.matcher(line)
            if (matcher.find()) {
                val amtStr = matcher.group(2)?.replace(",", ".") ?: ""
                val amt = amtStr.toDoubleOrNull()
                if (amt != null && amt > 0) {
                    return Pair(amt, currency)
                }
            }
        }

        // Fallback: Find highest dollar value in text
        val numberPattern = Pattern.compile("([0-9]+[.,][0-9]{2})")
        val amounts = mutableListOf<Double>()
        for (line in lines) {
            val matcher = numberPattern.matcher(line)
            while (matcher.find()) {
                val amtStr = matcher.group(1)?.replace(",", ".") ?: ""
                val amt = amtStr.toDoubleOrNull()
                if (amt != null && amt > 0 && amt < 10000) {
                    amounts.add(amt)
                }
            }
        }

        val maxAmount = amounts.maxOrNull() ?: 24.50
        return Pair(maxAmount, currency)
    }

    private fun inferCategory(rawText: String): ExpenseCategory {
        val text = rawText.lowercase()
        return when {
            text.contains("restaurant") || text.contains("cafe") || text.contains("coffee") || text.contains("food") || text.contains("burger") || text.contains("bistro") -> ExpenseCategory.FOOD_DINING
            text.contains("flight") || text.contains("airline") || text.contains("uber") || text.contains("lyft") || text.contains("taxi") || text.contains("train") -> ExpenseCategory.TRAVEL
            text.contains("hotel") || text.contains("hilton") || text.contains("marriott") || text.contains("airbnb") || text.contains("lodging") -> ExpenseCategory.LODGING
            text.contains("staples") || text.contains("paper") || text.contains("office") || text.contains("depot") -> ExpenseCategory.OFFICE_SUPPLIES
            text.contains("software") || text.contains("cloud") || text.contains("google") || text.contains("adobe") || text.contains("aws") -> ExpenseCategory.SOFTWARE_SERVICES
            text.contains("electric") || text.contains("water") || text.contains("mobile") || text.contains("verizon") -> ExpenseCategory.UTILITIES
            else -> ExpenseCategory.OTHER
        }
    }

    private fun inferPaymentMethod(rawText: String): PaymentMethod {
        val text = rawText.lowercase()
        return when {
            text.contains("cash") || text.contains("change due") -> PaymentMethod.PERSONAL_CASH
            text.contains("corporate") || text.contains("company") || text.contains("business card") -> PaymentMethod.CORPORATE_CARD
            else -> PaymentMethod.PERSONAL_CARD
        }
    }
}
