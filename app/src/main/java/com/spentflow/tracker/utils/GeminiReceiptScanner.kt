package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream

object GeminiReceiptScanner {

    suspend fun scanReceiptWithGemini(
        context: Context,
        imageUri: Uri,
        apiKey: String? = null
    ): OcrScanResult = scanReceiptWithGemini(context, listOf(imageUri), apiKey)

    suspend fun scanReceiptWithGemini(
        context: Context,
        imageUris: List<Uri>,
        apiKey: String? = null
    ): OcrScanResult = withContext(Dispatchers.IO) {
        val effectiveKey = apiKey?.trim() ?: ""

        val bitmaps = imageUris.mapNotNull { loadBitmapFromUri(context, it) }
        if (bitmaps.isEmpty() || effectiveKey.isBlank()) {
            return@withContext MlKitReceiptScanner.scanReceiptOnDevice(context, imageUris)
        }

        try {
            val generativeModel = GenerativeModel(
                modelName = "gemini-1.5-flash",
                apiKey = effectiveKey
            )

            val prompt = """
                Analyze the provided image(s) of a receipt or invoice carefully.
                Note: Multiple images may represent different pages or sides (e.g., front and back) of the same receipt.
                Combine the information across all images and extract ONLY a valid JSON object with no markdown codeblocks surrounding it.
                Format:
                {
                  "merchantName": "Store/Vendor Name",
                  "amount": 45.99,
                  "currency": "USD",
                  "category": "FOOD_DINING",
                  "paymentMethod": "PERSONAL_CARD",
                  "confidenceScore": 0.96,
                  "rawExtractedText": "Extracted items summary"
                }

                Allowed categories: FOOD_DINING, TRAVEL, LODGING, OFFICE_SUPPLIES, UTILITIES, SOFTWARE_SERVICES, ENTERTAINMENT, MILEAGE, OTHER.
                Allowed payment methods: PERSONAL_CARD, CORPORATE_CARD, PERSONAL_CASH.
            """.trimIndent()

            val inputContent = content {
                bitmaps.forEach { bmp -> image(bmp) }
                text(prompt)
            }

            val response = generativeModel.generateContent(inputContent)
            val jsonText = response.text?.trim() ?: ""

            val cleanedJson = jsonText
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val json = JSONObject(cleanedJson)
            val merchant = json.optString("merchantName", "Scanned Merchant")
            val amount = json.optDouble("amount", 0.0)
            val currency = json.optString("currency", "USD")
            val catStr = json.optString("category", "OTHER")
            val payStr = json.optString("paymentMethod", "PERSONAL_CARD")
            val confidence = json.optDouble("confidenceScore", 0.95).toFloat()
            val rawText = json.optString("rawExtractedText", "")

            val category = try {
                ExpenseCategory.valueOf(catStr)
            } catch (e: Exception) {
                ExpenseCategory.OTHER
            }

            val paymentMethod = try {
                PaymentMethod.valueOf(payStr)
            } catch (e: Exception) {
                PaymentMethod.PERSONAL_CARD
            }

            val savedUris = ReceiptImageStorage.saveReceiptImagesLocally(context, imageUris)

            OcrScanResult(
                merchantName = merchant,
                amount = amount,
                currency = currency,
                category = category,
                paymentMethod = paymentMethod,
                confidenceScore = confidence,
                rawExtractedText = rawText,
                receiptUris = savedUris
            )
        } catch (e: Exception) {
            android.util.Log.w("GeminiReceiptScanner", "Gemini OCR scan failed: ${e.localizedMessage}")
            MlKitReceiptScanner.scanReceiptOnDevice(context, imageUris)
        }
    }

    private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val original = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            if (original != null && (original.width > 1024 || original.height > 1024)) {
                val scale = Math.min(1024f / original.width, 1024f / original.height)
                val width = (original.width * scale).toInt()
                val height = (original.height * scale).toInt()
                Bitmap.createScaledBitmap(original, width, height, true)
            } else {
                original
            }
        } catch (e: Exception) {
            null
        }
    }
}
