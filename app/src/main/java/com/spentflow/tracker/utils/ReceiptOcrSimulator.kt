package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import kotlinx.coroutines.delay
import kotlin.random.Random

data class OcrScanResult(
    val merchantName: String,
    val amount: Double,
    val currency: String,
    val category: ExpenseCategory,
    val paymentMethod: PaymentMethod,
    val confidenceScore: Float, // 0.0 - 1.0 (e.g. 0.97 = 97%)
    val rawExtractedText: String,
    val receiptUris: List<String> = emptyList()
) {
    val receiptUri: String?
        get() = receiptUris.firstOrNull()
}

object ReceiptOcrSimulator {

    private val sampleReceipts = listOf(
        OcrScanResult(
            merchantName = "Starbucks Coffee",
            amount = 14.85,
            currency = "USD",
            category = ExpenseCategory.FOOD_DINING,
            paymentMethod = PaymentMethod.PERSONAL_CARD,
            confidenceScore = 0.98f,
            rawExtractedText = "STARBUCKS STORE #1402\n2x Iced Caramel Macchiato $12.50\n1x Butter Croissant $2.35\nTotal: $14.85\nCard Ending 4819"
        ),
        OcrScanResult(
            merchantName = "Uber Technologies",
            amount = 38.50,
            currency = "USD",
            category = ExpenseCategory.TRAVEL,
            paymentMethod = PaymentMethod.CORPORATE_CARD,
            confidenceScore = 0.99f,
            rawExtractedText = "UBER TRIP RIDE\nRoute: SFO Airport to Downtown Hotel\nDistance: 14.2 miles\nFare Amount: $38.50\nPaid via Amex ****1092"
        ),
        OcrScanResult(
            merchantName = "Marriott Marquis",
            amount = 285.00,
            currency = "USD",
            category = ExpenseCategory.LODGING,
            paymentMethod = PaymentMethod.CORPORATE_CARD,
            confidenceScore = 0.96f,
            rawExtractedText = "MARRIOTT MARQUIS SFO\n1 Night Standard King Room $250.00\nCity Tax & Fees $35.00\nTotal Charged: $285.00"
        ),
        OcrScanResult(
            merchantName = "Staples Office Depot",
            amount = 64.99,
            currency = "USD",
            category = ExpenseCategory.OFFICE_SUPPLIES,
            paymentMethod = PaymentMethod.PERSONAL_CASH,
            confidenceScore = 0.94f,
            rawExtractedText = "STAPLES #0821\nLogitech Wireless Mouse $29.99\nUSB-C Hub Multiport $35.00\nTotal: $64.99"
        ),
        OcrScanResult(
            merchantName = "GitHub Enterprise",
            amount = 21.00,
            currency = "USD",
            category = ExpenseCategory.SOFTWARE_SERVICES,
            paymentMethod = PaymentMethod.CORPORATE_CARD,
            confidenceScore = 0.99f,
            rawExtractedText = "GITHUB INC INVOICE #89201\nCopilot Enterprise Plan 1 seat\nSubtotal: $21.00\nAuto-paid"
        ),
        OcrScanResult(
            merchantName = "Shell Oil & Gas",
            amount = 45.20,
            currency = "USD",
            category = ExpenseCategory.MILEAGE,
            paymentMethod = PaymentMethod.PERSONAL_CARD,
            confidenceScore = 0.95f,
            rawExtractedText = "SHELL STATION #5810\nRegular Unleaded 12.5 gal @ $3.616\nTotal Paid: $45.20"
        )
    )

    suspend fun scanReceipt(imageUri: String? = null): OcrScanResult {
        val uris = if (!imageUri.isNullOrBlank()) listOf(imageUri) else emptyList()
        return scanReceipt(uris)
    }

    suspend fun scanReceipt(imageUris: List<String>): OcrScanResult {
        // Simulate OCR parsing delay (1.2 seconds)
        delay(1200)
        val base = sampleReceipts[Random.nextInt(sampleReceipts.size)]
        return if (imageUris.isNotEmpty()) base.copy(receiptUris = imageUris) else base
    }
}
