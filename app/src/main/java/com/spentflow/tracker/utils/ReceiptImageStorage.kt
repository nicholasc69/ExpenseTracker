package com.spentflow.tracker.utils

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object ReceiptImageStorage {

    fun saveReceiptImageLocally(context: Context, sourceUri: Uri): String {
        return try {
            val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
            val permanentFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}.jpg")

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(permanentFile).use { output ->
                    input.copyTo(output)
                }
            }
            Uri.fromFile(permanentFile).toString()
        } catch (e: Exception) {
            android.util.Log.e("ReceiptImageStorage", "Failed to save receipt image locally: ${e.localizedMessage}")
            sourceUri.toString()
        }
    }
}
