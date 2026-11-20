package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.spentflow.tracker.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ReceiptImageStorage {

    private const val TAG = "ReceiptImageStorage"
    private const val RECEIPTS_DIR_NAME = "receipts"
    private const val CAMERA_CAPTURES_DIR_NAME = "camera_captures"
    private const val EXPORTS_DIR_NAME = "exports"
    private const val MAX_STORED_DIMENSION = 2048
    private const val JPEG_QUALITY = 85
    private const val MAX_RAW_FALLBACK_BYTES = 25L * 1024L * 1024L // 25 MB safety cap
    private const val MAX_STALE_AGE_MS = 24L * 60L * 60L * 1000L

    /**
     * Saves a receipt image into internal app storage (`filesDir/receipts/`), re-encoding
     * as an EXIF-oriented, downscaled JPEG to strip sensitive GPS/device EXIF metadata
     * and cap disk footprint. Falls back to a bounded raw stream copy if bitmap re-encoding
     * fails so valid receipts are never silently dropped. Returns `null` if the source URI
     * cannot be read or is empty.
     */
    fun saveReceiptImageLocally(context: Context, sourceUri: Uri): String? {
        return try {
            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME).apply { mkdirs() }
            if (isUriInsideReceiptsDir(sourceUri, receiptsDir)) {
                return sourceUri.toString()
            }

            val uniqueSuffix = UUID.randomUUID().toString().take(8)
            val permanentFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}_$uniqueSuffix.jpg")

            val decoded = CameraCaptureHelper.decodeSampledBitmap(context, sourceUri, MAX_STORED_DIMENSION)
            if (decoded != null) {
                var written = false
                try {
                    FileOutputStream(permanentFile).use { output ->
                        written = decoded.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                        output.flush()
                    }
                } finally {
                    if (!decoded.isRecycled) {
                        decoded.recycle()
                    }
                }

                if (written && permanentFile.exists() && permanentFile.length() > 0L) {
                    return Uri.fromFile(permanentFile).toString()
                }
                permanentFile.delete()
            }

            // Fallback: copy raw bytes from stream if bitmap decode failed on an unusual format
            val copiedBytes = CameraCaptureHelper.openInputStreamSafe(context, sourceUri)?.use { input ->
                FileOutputStream(permanentFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_RAW_FALLBACK_BYTES) {
                            return@use -1L
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                    total
                }
            } ?: 0L

            if (copiedBytes > 0L && permanentFile.exists() && permanentFile.length() > 0L) {
                Uri.fromFile(permanentFile).toString()
            } else {
                permanentFile.delete()
                null
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to save receipt image locally: ${e.javaClass.simpleName}", e)
            }
            null
        }
    }

    fun saveReceiptImagesLocally(context: Context, sourceUris: List<Uri>): List<String> {
        return sourceUris.mapNotNull { uri -> saveReceiptImageLocally(context, uri) }
    }

    fun deleteReceiptFiles(context: Context, uriStrings: List<String>) {
        if (uriStrings.isEmpty()) return
        val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME).canonicalFile
        val basePath = receiptsDir.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        uriStrings.forEach { raw ->
            try {
                if (raw.startsWith("file://")) {
                    val target = File(raw.removePrefix("file://")).canonicalFile
                    if (target.path.startsWith(basePath) && target.isFile) {
                        target.delete()
                    }
                }
            } catch (_: Exception) {
                // Ignore deletion errors for missing files
            }
        }
    }

    fun clearAllReceipts(context: Context) {
        runCatching {
            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME)
            if (receiptsDir.exists()) {
                receiptsDir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    fun cleanupTempCameraCaptures(context: Context, maxAgeMs: Long = MAX_STALE_AGE_MS) {
        runCatching {
            val cutoff = System.currentTimeMillis() - maxAgeMs
            val capturesDir = File(context.cacheDir, CAMERA_CAPTURES_DIR_NAME)
            capturesDir.listFiles()?.forEach { file ->
                if (file.isFile && (maxAgeMs <= 0L || file.lastModified() < cutoff)) {
                    file.delete()
                }
            }
            // Also clean legacy root cacheDir camera captures
            context.cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("receipt_capture_") && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    fun cleanupStaleExports(context: Context, maxAgeMs: Long = MAX_STALE_AGE_MS) {
        runCatching {
            val cutoff = System.currentTimeMillis() - maxAgeMs
            val exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME)
            exportsDir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
            // Also clean legacy root cacheDir exports
            context.cacheDir.listFiles()?.forEach { file ->
                if (file.isFile &&
                    (file.name.startsWith("Expense_Report_") && (file.name.endsWith(".pdf") || file.name.endsWith(".csv"))) &&
                    file.lastModified() < cutoff
                ) {
                    file.delete()
                }
            }
        }
    }

    private fun isUriInsideReceiptsDir(uri: Uri, receiptsDir: File): Boolean {
        if (uri.scheme != "file") return false
        val path = uri.path ?: return false
        return try {
            val canonicalTarget = File(path).canonicalFile
            val canonicalBase = receiptsDir.canonicalFile
            val basePrefix = canonicalBase.path.let {
                if (it.endsWith(File.separator)) it else it + File.separator
            }
            canonicalTarget.path.startsWith(basePrefix) && canonicalTarget.exists()
        } catch (_: Exception) {
            false
        }
    }
}
