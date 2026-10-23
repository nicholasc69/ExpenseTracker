package com.spentflow.tracker.utils

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ReceiptImageStorage {

    fun saveReceiptImageLocally(context: Context, sourceUri: Uri): String {
        return try {
            val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
            // Avoid duplicating files already stored in the permanent receipts directory
            if (sourceUri.scheme == "file" && sourceUri.path?.startsWith(receiptsDir.absolutePath) == true) {
                return sourceUri.toString()
            }

            val uniqueSuffix = UUID.randomUUID().toString().take(8)
            val permanentFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}_$uniqueSuffix.jpg")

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

    fun saveReceiptImagesLocally(context: Context, sourceUris: List<Uri>): List<String> {
        return sourceUris.map { uri -> saveReceiptImageLocally(context, uri) }
    }
}
