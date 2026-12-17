package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod

/**
 * Unified result payload returned by receipt OCR engines ([GeminiReceiptScanner] and
 * [MlKitReceiptScanner]) after scanning one or more receipt images.
 *
 * @property merchantName Extracted merchant or vendor name, or empty string if undetected.
 * @property amount Extracted grand total amount (rounded to 2 decimal places), or `0.0` if undetected.
 * @property currency Three-letter ISO 4217 currency code detected on the receipt or resolved from user defaults.
 * @property category Inferred [ExpenseCategory] for the scanned receipt.
 * @property paymentMethod Inferred [PaymentMethod] used for the transaction.
 * @property confidenceScore Heuristic or model-reported extraction confidence in the range `0.0f..1.0f`.
 * @property rawExtractedText Raw OCR text or brief AI summary captured from the receipt (truncated for storage/display).
 * @property receiptUris Ordered list of URI strings for all receipt pages included in the scan.
 * @property isSuccess `true` if at least a merchant name or positive total amount was extracted; `false` on total failure.
 * @property errorMessage Optional user-facing warning, fallback note, or failure message.
 * @property extractedDateMillis Parsed receipt transaction date as epoch milliseconds (local noon), or `null` if unavailable.
 * @property engineUsed Display label identifying which OCR backend produced this result (e.g. `"Gemini AI"` or `"On-Device ML Kit"`).
 */
data class OcrScanResult(
    val merchantName: String,
    val amount: Double,
    val currency: String,
    val category: ExpenseCategory,
    val paymentMethod: PaymentMethod,
    val confidenceScore: Float, // 0.0 - 1.0
    val rawExtractedText: String,
    val receiptUris: List<String> = emptyList(),
    val isSuccess: Boolean = true,
    val errorMessage: String? = null,
    val extractedDateMillis: Long? = null,
    val engineUsed: String = ""
) {
    /** Convenience accessor returning the primary (first) receipt URI string, or `null` if [receiptUris] is empty. */
    val receiptUri: String?
        get() = receiptUris.firstOrNull()
}
