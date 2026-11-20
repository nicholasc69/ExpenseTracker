package com.spentflow.tracker.utils

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.spentflow.tracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt

/**
 * Custom [ActivityResultContracts.TakePicture] contract that explicitly attaches
 * read/write URI grant flags and [ClipData] for OEM camera apps (e.g. Samsung One UI)
 * that require explicit URI permission grants to write into a [FileProvider] target.
 */
class SafeTakePictureContract : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent {
        val intent = super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData = ClipData.newRawUri("receipt_photo", input)
        }
        // Explicitly grant URI permissions to resolved camera packages (defensive for Samsung One UI)
        runCatching {
            val handlers = context.packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            val grantFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            handlers.forEach { info ->
                val pkg = info.activityInfo?.packageName
                if (!pkg.isNullOrBlank()) {
                    context.grantUriPermission(pkg, input, grantFlags)
                }
            }
        }
        return intent
    }
}

object CameraCaptureHelper {

    private const val TAG = "CameraCaptureHelper"
    private const val MAX_OCR_EDGE = 3200
    private const val MAX_OCR_PIXELS = 8_000_000L // ~8 MP budget keeps tall thermal receipts sharp without OOM

    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun createTempReceiptUri(context: Context): Uri? = withContext(Dispatchers.IO) {
        try {
            val capturesDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val tempFile = File.createTempFile("receipt_capture_", ".jpg", capturesDir)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to create temporary receipt URI: ${e.javaClass.simpleName}", e)
            }
            null
        }
    }

    /**
     * Checks whether [uri] points to readable, non-empty image data (> 0 bytes).
     * Prevents attaching or scanning 0-byte files left behind by cancelled or failed camera captures.
     */
    suspend fun hasNonEmptyContent(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            if (uri.scheme == "file" || (uri.scheme == null && uri.path?.startsWith("/") == true)) {
                val path = uri.path ?: return@withContext false
                val file = File(path)
                return@withContext file.isFile && file.length() > 0L
            }
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val length = afd.length
                if (length > 0L) return@withContext true
                if (length == 0L) return@withContext false
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.read() != -1
            } ?: false
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to check content size for URI: ${e.javaClass.simpleName}", e)
            }
            false
        }
    }

    /**
     * Deletes a temporary file inside `cacheDir/camera_captures` if capture failed or was cancelled.
     */
    suspend fun deleteTempCaptureIfEmpty(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = uri.lastPathSegment ?: return@runCatching
            val capturesDir = File(context.cacheDir, "camera_captures").canonicalFile
            val candidate = File(capturesDir, fileName).canonicalFile
            if (candidate.parentFile == capturesDir && candidate.isFile && candidate.length() == 0L) {
                candidate.delete()
            }
        }
    }

    /**
     * Safely decodes a possibly high-resolution or tall camera image (e.g. 50MP/200MP photos)
     * using subsampling and EXIF orientation normalization to avoid [OutOfMemoryError]
     * and rotated portrait receipts.
     */
    fun decodeSampledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val safeMax = maxDimension.coerceIn(64, 4096)
        return decodeInternal(
            context = context,
            uri = uri,
            maxEdge = safeMax,
            maxPixels = safeMax.toLong() * safeMax.toLong()
        )
    }

    /**
     * Decodes a receipt image optimized for OCR: preserves sharp characters on long/narrow
     * thermal receipts (up to [MAX_OCR_EDGE] on the long edge) while bounding total memory
     * to [MAX_OCR_PIXELS] (~8 MP) so 50MP/200MP photos never OOM.
     */
    fun decodeBitmapForOcr(context: Context, uri: Uri): Bitmap? {
        return decodeInternal(
            context = context,
            uri = uri,
            maxEdge = MAX_OCR_EDGE,
            maxPixels = MAX_OCR_PIXELS
        )
    }

    /**
     * Produces a grayscale, contrast-boosted copy of [source] to help ML Kit read faded
     * thermal paper receipts when the initial pass yields little or no text.
     */
    fun enhanceReceiptContrast(source: Bitmap): Bitmap? {
        return try {
            val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val grayscale = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.55f
            val translate = (-0.5f * contrast + 0.5f) * 255f + 10f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            grayscale.postConcat(contrastMatrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(grayscale)
            }
            canvas.drawBitmap(source, 0f, 0f, paint)
            output
        } catch (_: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Contrast enhancement failed: ${e.javaClass.simpleName}", e)
            }
            null
        }
    }

    private fun decodeInternal(
        context: Context,
        uri: Uri,
        maxEdge: Int,
        maxPixels: Long
    ): Bitmap? {
        // On API 28+, prefer ImageDecoder first: single-pass stream read, native HEIF/HEIC/HDR support,
        // and automatic EXIF orientation handling (essential for Samsung Gallery / Photo Picker URIs).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoder(context, uri, maxEdge, maxPixels)?.let { return it }
        }
        return decodeWithBitmapFactory(context, uri, maxEdge, maxPixels)
    }

    private fun decodeWithImageDecoder(
        context: Context,
        uri: Uri,
        maxEdge: Int,
        maxPixels: Long
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val source = if (uri.scheme == "file" || (uri.scheme == null && uri.path?.startsWith("/") == true)) {
                val file = uri.path?.let { File(it) }?.takeIf { it.isFile && it.length() > 0L } ?: return null
                ImageDecoder.createSource(file)
            } else {
                ImageDecoder.createSource(context.contentResolver, uri)
            }

            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val srcWidth = info.size.width.coerceAtLeast(1)
                val srcHeight = info.size.height.coerceAtLeast(1)
                val edgeRatio = minOf(
                    1f,
                    maxEdge.toFloat() / srcWidth,
                    maxEdge.toFloat() / srcHeight
                )
                val totalPixels = srcWidth.toLong() * srcHeight.toLong()
                val pixelRatio = if (totalPixels > maxPixels) {
                    sqrt(maxPixels.toDouble() / totalPixels.toDouble()).toFloat()
                } else {
                    1f
                }
                val scale = minOf(edgeRatio, pixelRatio)
                if (scale < 0.99f) {
                    decoder.setTargetSize(
                        (srcWidth * scale).toInt().coerceAtLeast(1),
                        (srcHeight * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory: ${e.javaClass.simpleName}", e)
            }
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun decodeWithBitmapFactory(
        context: Context,
        uri: Uri,
        maxEdge: Int,
        maxPixels: Long
    ): Bitmap? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            openInputStreamSafe(context, uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: return null

            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                return null
            }

            // Pick largest power-of-2 inSampleSize that keeps decoded image >= target bounds
            var inSampleSize = 1
            while (true) {
                val nextW = srcWidth / (inSampleSize * 2)
                val nextH = srcHeight / (inSampleSize * 2)
                val nextPixels = nextW.toLong() * nextH.toLong()
                if ((nextW >= maxEdge || nextH >= maxEdge) && nextPixels >= maxPixels / 2) {
                    inSampleSize *= 2
                } else if (nextPixels > maxPixels * 2) {
                    inSampleSize *= 2
                } else {
                    break
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = openInputStreamSafe(context, uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val edgeRatio = minOf(
                1f,
                maxEdge.toFloat() / sampled.width.coerceAtLeast(1),
                maxEdge.toFloat() / sampled.height.coerceAtLeast(1)
            )
            val currentPixels = sampled.width.toLong() * sampled.height.toLong()
            val pixelRatio = if (currentPixels > maxPixels) {
                sqrt(maxPixels.toDouble() / currentPixels.toDouble()).toFloat()
            } else {
                1f
            }
            val scaleRatio = minOf(edgeRatio, pixelRatio)

            val scaled = if (scaleRatio < 0.99f) {
                val targetWidth = (sampled.width * scaleRatio).toInt().coerceAtLeast(1)
                val targetHeight = (sampled.height * scaleRatio).toInt().coerceAtLeast(1)
                val resized = sampled.scale(targetWidth, targetHeight)
                if (resized !== sampled) {
                    sampled.recycle()
                }
                resized
            } else {
                sampled
            }

            applyExifOrientation(context, uri, scaled)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to decode bitmap: ${e.javaClass.simpleName}", e)
            }
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    internal fun openInputStreamSafe(context: Context, uri: Uri) =
        if ((uri.scheme == "file" || (uri.scheme == null && uri.path?.startsWith("/") == true)) && !uri.path.isNullOrBlank()) {
            File(uri.path!!).takeIf { it.isFile }?.inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            openInputStreamSafe(context, uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        return try {
            val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (transformed !== bitmap) {
                bitmap.recycle()
            }
            transformed
        } catch (_: OutOfMemoryError) {
            bitmap
        }
    }
}
