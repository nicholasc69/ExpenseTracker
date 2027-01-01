package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.spentflow.tracker.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Manages internal app storage for persisted receipt images (`filesDir/receipts/`) and lifecycle
 * cleanup of temporary camera captures (`cacheDir/camera_captures/`) and report exports (`cacheDir/exports/`).
 *
 * Security and storage guarantees:
 * - Re-encodes incoming photos as EXIF-oriented, downscaled JPEGs (max 2048 px, quality 85) to
 *   strip GPS/device EXIF metadata and limit disk usage, with a bounded 25 MB raw-stream fallback.
 * - Enforces canonical path containment checks inside `filesDir/receipts/` when deleting or
 *   short-circuiting already-persisted `file://` URIs to prevent directory traversal.
 */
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
     * as an EXIF-oriented, downscaled JPEG (max [MAX_STORED_DIMENSION] px, quality [JPEG_QUALITY])
     * in memory to strip sensitive GPS/device EXIF metadata, and encrypting the bytes at rest via
     * [ReceiptCrypto] (Android Keystore AES-256-GCM) before writing to disk.
     *
     * If [sourceUri] already resolves inside `filesDir/receipts/`, returns it unchanged without
     * duplicating the file (encrypting it in place if it was a legacy plaintext file). Falls back
     * to a bounded raw stream copy (capped at [MAX_RAW_FALLBACK_BYTES]) encrypted via [ReceiptCrypto]
     * if bitmap re-encoding fails. Immediately removes the source file if it was a temporary capture
     * inside `cacheDir/camera_captures/`.
     *
     * @param context Context used to resolve `filesDir` and read [sourceUri].
     * @param sourceUri Source image URI (`content://` or `file://`).
     * @return `file://` URI string of the persisted encrypted receipt image, or `null` on failure.
     */
    fun saveReceiptImageLocally(context: Context, sourceUri: Uri): String? {
        return try {
            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME).apply { mkdirs() }
            if (isUriInsideReceiptsDir(sourceUri, receiptsDir)) {
                sourceUri.path?.let { existingPath ->
                    val existingFile = File(existingPath)
                    if (!ReceiptCrypto.isEncryptedFile(existingFile)) {
                        val plainBytes = existingFile.readBytes()
                        ReceiptCrypto.encryptAndWriteFile(existingFile, plainBytes)
                    }
                }
                return sourceUri.toString()
            }

            val uniqueSuffix = UUID.randomUUID().toString().take(8)
            val permanentFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}_$uniqueSuffix.jpg")

            val decoded = CameraCaptureHelper.decodeSampledBitmap(context, sourceUri, MAX_STORED_DIMENSION)
            if (decoded != null) {
                val jpegBytes: ByteArray? = try {
                    val baos = ByteArrayOutputStream()
                    val compressed = decoded.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
                    if (compressed) baos.toByteArray() else null
                } finally {
                    if (!decoded.isRecycled) {
                        decoded.recycle()
                    }
                }

                if (jpegBytes != null && jpegBytes.isNotEmpty() &&
                    ReceiptCrypto.encryptAndWriteFile(permanentFile, jpegBytes)
                ) {
                    deleteTempCameraCaptureIfApplicable(context, sourceUri)
                    return Uri.fromFile(permanentFile).toString()
                }
                permanentFile.delete()
            }

            // Fallback: copy raw bytes from stream into bounded memory buffer, then encrypt to disk
            val rawBytes = CameraCaptureHelper.openInputStreamSafe(context, sourceUri)?.use { input ->
                val baos = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_RAW_FALLBACK_BYTES) {
                        return@use null
                    }
                    baos.write(buffer, 0, read)
                }
                if (total > 0L) baos.toByteArray() else null
            }

            if (rawBytes != null && ReceiptCrypto.encryptAndWriteFile(permanentFile, rawBytes)) {
                deleteTempCameraCaptureIfApplicable(context, sourceUri)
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

    /**
     * Encrypts any legacy plaintext receipt files remaining in `filesDir/receipts/` in place
     * so existing receipt URIs stay valid while protecting all photos at rest.
     *
     * @param context Context used to resolve `filesDir/receipts/`.
     */
    fun migrateLegacyPlaintextReceipts(context: Context) {
        try {
            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME)
            if (receiptsDir.isDirectory) {
                ReceiptCrypto.migratePlaintextReceiptsInDir(receiptsDir)
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Legacy receipt encryption migration failed: ${e.javaClass.simpleName}")
            }
        }
    }

    private fun deleteTempCameraCaptureIfApplicable(context: Context, sourceUri: Uri) {
        try {
            val fileName = sourceUri.lastPathSegment ?: return
            val capturesDir = File(context.cacheDir, CAMERA_CAPTURES_DIR_NAME).canonicalFile
            val candidate = File(capturesDir, fileName).canonicalFile
            if (candidate.parentFile == capturesDir && candidate.isFile) {
                candidate.delete()
            }
        } catch (_: Exception) {
            // Best-effort removal of plaintext temp capture
        }
    }

    /**
     * Persists a batch of receipt image URIs into internal storage via [saveReceiptImageLocally].
     *
     * @param context Context used to resolve internal storage and read source URIs.
     * @param sourceUris Ordered list of source image URIs to persist.
     * @return List of persisted `file://` URI strings for all images that saved successfully.
     */
    fun saveReceiptImagesLocally(context: Context, sourceUris: List<Uri>): List<String> {
        return sourceUris.mapNotNull { uri -> saveReceiptImageLocally(context, uri) }
    }

    /**
     * Deletes local receipt files referenced by [uriStrings], strictly bounded to `filesDir/receipts/`.
     *
     * Only `file://` URIs whose canonical path starts with the canonical `filesDir/receipts/`
     * directory prefix are deleted; non-file URIs, path-traversal attempts, and missing files are
     * silently ignored.
     *
     * @param context Context used to resolve `filesDir/receipts/`.
     * @param uriStrings Collection of receipt URI strings to remove from disk.
     */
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

    /**
     * Deletes every file inside `filesDir/receipts/` (e.g. during a full user data wipe).
     *
     * @param context Context used to resolve `filesDir/receipts/`.
     */
    fun clearAllReceipts(context: Context) {
        try {
            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME)
            if (receiptsDir.exists()) {
                receiptsDir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Exception) {
            // Ignore cleanup errors for missing or inaccessible files
        }
    }

    /**
     * Purges stale temporary camera capture files in `cacheDir/camera_captures/` as well as legacy
     * `receipt_capture_*` files in root `cacheDir`.
     *
     * @param context Context used to resolve `cacheDir`.
     * @param maxAgeMs Maximum allowed file age in milliseconds (defaults to 24 hours). Passing
     *   `<= 0` deletes all files inside `cacheDir/camera_captures/` regardless of age.
     */
    fun cleanupTempCameraCaptures(context: Context, maxAgeMs: Long = MAX_STALE_AGE_MS) {
        try {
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
        } catch (_: Exception) {
            // Best-effort cache cleanup
        }
    }

    /**
     * Purges stale exported PDF and CSV report files in `cacheDir/exports/` as well as legacy
     * `Expense_Report_*.pdf`/`.csv` files in root `cacheDir`.
     *
     * @param context Context used to resolve `cacheDir`.
     * @param maxAgeMs Maximum allowed file age in milliseconds before deletion (defaults to 24 hours).
     */
    fun cleanupStaleExports(context: Context, maxAgeMs: Long = MAX_STALE_AGE_MS) {
        try {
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
        } catch (_: Exception) {
            // Best-effort export cleanup
        }
    }

    /**
     * Checks whether [uri] is a `file://` URI pointing to an existing file whose canonical path
     * resides strictly inside [receiptsDir].
     *
     * @param uri Candidate URI to test.
     * @param receiptsDir Internal `filesDir/receipts/` directory.
     * @return `true` if [uri] already points to an existing file inside [receiptsDir], `false` otherwise.
     */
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
