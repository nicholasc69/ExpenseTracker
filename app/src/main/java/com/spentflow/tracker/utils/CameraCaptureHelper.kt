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
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt

/**
 * Custom [ActivityResultContracts.TakePicture] contract that explicitly attaches
 * read/write URI grant flags and [ClipData] for OEM camera apps (e.g. Samsung One UI)
 * that require explicit URI permission grants to write into a [FileProvider] target.
 */
class SafeTakePictureContract : ActivityResultContracts.TakePicture() {
    /**
     * Builds the camera capture [Intent] with explicit read/write URI permissions and [ClipData],
     * additionally granting URI permissions directly to every resolved default camera activity.
     *
     * @param context Context used to query camera handlers and grant URI permissions.
     * @param input Target [FileProvider] URI where the camera app should write the photo.
     * @return Configured camera capture [Intent].
     */
    override fun createIntent(context: Context, input: Uri): Intent {
        val intent = super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData = ClipData.newRawUri("receipt_photo", input)
        }
        // Explicitly grant URI permissions to resolved camera packages (defensive for Samsung One UI)
        try {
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
        } catch (_: Exception) {
            // Best-effort grant; Intent flags and ClipData still provide URI access
        }
        return intent
    }
}

/**
 * Utilities for camera permission checking, temporary [FileProvider] capture URI management,
 * OOM-safe receipt bitmap decoding with EXIF orientation normalization, and OCR contrast enhancement.
 */
object CameraCaptureHelper {

    private const val TAG = "CameraCaptureHelper"
    private const val MAX_OCR_EDGE = 3200
    private const val MAX_OCR_PIXELS = 8_000_000L // ~8 MP budget keeps tall thermal receipts sharp without OOM

    /**
     * Checks whether the app currently holds [Manifest.permission.CAMERA].
     *
     * @param context Context used to check permission state.
     * @return `true` if camera permission is granted, `false` otherwise.
     */
    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Creates a unique temporary JPEG file inside `cacheDir/camera_captures/` on [Dispatchers.IO]
     * and returns its [FileProvider] `content://` URI (`${packageName}.fileprovider`).
     *
     * @param context Context used to resolve `cacheDir` and construct the [FileProvider] URI.
     * @return Content [Uri] ready to pass to [SafeTakePictureContract], or `null` if creation fails.
     */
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
     * Checks whether [uri] points to readable, non-empty image data (`> 0` bytes) on [Dispatchers.IO].
     *
     * Prevents attaching or scanning 0-byte files left behind by cancelled or failed camera captures.
     * Uses a direct file length check for `file://` URIs, an `AssetFileDescriptor` length check for
     * `content://` URIs, and falls back to reading a single byte from the stream if the descriptor
     * reports an unknown length.
     *
     * @param context Context used to query `ContentResolver`.
     * @param uri Image URI to verify.
     * @return `true` if at least one byte of content is available, `false` otherwise.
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
     * Deletes a 0-byte temporary capture file inside `cacheDir/camera_captures/` on [Dispatchers.IO]
     * if camera capture failed or was cancelled.
     *
     * Validates via canonical path comparison that the resolved candidate is a direct child of
     * `cacheDir/camera_captures/` and is empty before deleting.
     *
     * @param context Context used to resolve `cacheDir`.
     * @param uri Temporary capture [Uri] previously created by [createTempReceiptUri].
     */
    suspend fun deleteTempCaptureIfEmpty(context: Context, uri: Uri): Unit = withContext(Dispatchers.IO) {
        try {
            val fileName = uri.lastPathSegment ?: return@withContext
            val capturesDir = File(context.cacheDir, "camera_captures").canonicalFile
            val candidate = File(capturesDir, fileName).canonicalFile
            if (candidate.parentFile == capturesDir && candidate.isFile && candidate.length() == 0L) {
                candidate.delete()
            }
        } catch (_: Exception) {
            // Best-effort temp file cleanup
        }
    }

    /**
     * Safely decodes a possibly high-resolution or tall camera image (e.g. 50 MP/200 MP photos)
     * using subsampling and EXIF orientation normalization to avoid [OutOfMemoryError]
     * and rotated portrait receipts.
     *
     * @param context Context used to read [uri].
     * @param uri Source image URI (`content://` or `file://`).
     * @param maxDimension Maximum width/height in pixels (clamped to `64..4096`); total pixel count
     *   is also bounded to `safeMax * safeMax`.
     * @return Upright decoded [Bitmap], or `null` if decoding fails or runs out of memory.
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
     * thermal receipts (up to [MAX_OCR_EDGE] = `3200` px on the long edge) while bounding total memory
     * to [MAX_OCR_PIXELS] (~8 MP) so 50 MP/200 MP photos never cause [OutOfMemoryError].
     *
     * @param context Context used to read [uri].
     * @param uri Source receipt image URI (`content://` or `file://`).
     * @return Upright OCR-ready [Bitmap], or `null` if decoding fails.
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
     * Produces a grayscale, contrast-boosted (`1.55x`) `ARGB_8888` copy of [source] to help
     * ML Kit read faded thermal paper receipts when the initial pass yields little or no text.
     *
     * The caller owns the returned [Bitmap] and is responsible for recycling it.
     *
     * @param source Source receipt bitmap.
     * @return Newly allocated contrast-enhanced grayscale [Bitmap], or `null` on OOM or failure.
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

    /**
     * Decodes [uri] within both [maxEdge] and [maxPixels] bounds, preferring [ImageDecoder] on
     * Android 9 (API 28)+ for single-pass HEIF/HDR/EXIF support and falling back to
     * [decodeWithBitmapFactory].
     *
     * @param context Context used to access `ContentResolver`.
     * @param uri Source image URI.
     * @param maxEdge Maximum length in pixels of the longer image dimension.
     * @param maxPixels Maximum total pixel area (`width * height`).
     * @return Decoded upright [Bitmap], or `null` if both decoders fail.
     */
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

    /**
     * Decodes [uri] using API 28+ [ImageDecoder] with [ImageDecoder.ALLOCATOR_SOFTWARE] (required
     * for canvas/ML Kit pixel access) and proportional target-size scaling constrained by both
     * [maxEdge] and [maxPixels].
     *
     * @param context Context providing `ContentResolver`.
     * @param uri Source image URI.
     * @param maxEdge Maximum allowed dimension on either axis.
     * @param maxPixels Maximum allowed total pixel count.
     * @return Software-backed upright [Bitmap], or `null` on API < 28 or decode failure.
     */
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
                if (ReceiptCrypto.isEncryptedFile(file)) {
                    val decrypted = ReceiptCrypto.readDecryptedBytes(file) ?: return null
                    ImageDecoder.createSource(ByteBuffer.wrap(decrypted))
                } else {
                    ImageDecoder.createSource(file)
                }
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

    /**
     * Fallback multi-pass [BitmapFactory] decoder used on pre-API 28 devices or when [ImageDecoder]
     * fails.
     *
     * Reads image bounds first, chooses the largest power-of-2 `inSampleSize` preserving target
     * quality, performs an exact downscale if still over [maxEdge] or [maxPixels] (recycling the
     * intermediate bitmap), and normalizes orientation via [applyExifOrientation].
     *
     * @param context Context used to open input streams.
     * @param uri Source image URI.
     * @param maxEdge Maximum allowed dimension on either axis.
     * @param maxPixels Maximum allowed total pixel count.
     * @return Upright [Bitmap], or `null` on failure or [OutOfMemoryError].
     */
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

    /**
     * Opens an [java.io.InputStream] for [uri], handling both local `file://` (or bare absolute
     * path) URIs via [File.inputStream] and `content://` URIs via `ContentResolver`.
     *
     * @param context Context providing `ContentResolver`.
     * @param uri Target image URI.
     * @return Open input stream, or `null` if the file does not exist or cannot be opened.
     */
    internal fun openInputStreamSafe(context: Context, uri: Uri): InputStream? =
        if ((uri.scheme == "file" || (uri.scheme == null && uri.path?.startsWith("/") == true)) && !uri.path.isNullOrBlank()) {
            val file = File(uri.path!!).takeIf { it.isFile }
            when {
                file == null -> null
                ReceiptCrypto.isEncryptedFile(file) -> ReceiptCrypto.readDecryptedBytes(file)?.let { ByteArrayInputStream(it) }
                else -> file.inputStream()
            }
        } else {
            context.contentResolver.openInputStream(uri)
        }

    /**
     * Reads the EXIF orientation tag from [uri] via [ExifInterface] and returns a transformed
     * upright [Bitmap] for rotated, flipped, transposed, or transversed images.
     *
     * Recycles [bitmap] if a new transformed bitmap is created; returns [bitmap] unchanged if
     * orientation is normal, unreadable, or transformation triggers an [OutOfMemoryError].
     *
     * @param context Context used to reopen [uri] for EXIF header reading.
     * @param uri Source image URI containing EXIF metadata.
     * @param bitmap Decoded bitmap to orient.
     * @return Oriented [Bitmap].
     */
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
