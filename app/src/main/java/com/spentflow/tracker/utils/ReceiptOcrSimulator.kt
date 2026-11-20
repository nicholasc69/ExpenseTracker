package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod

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
    val receiptUri: String?
        get() = receiptUris.firstOrNull()
}
