package com.spentflow.tracker.utils

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer
import java.io.File
import java.io.IOException

/**
 * Coil [Fetcher] that decrypts locally encrypted receipt files (`filesDir/receipts/`) strictly
 * in memory so `AsyncImage` composables never require writing plaintext images back to disk.
 *
 * Only intercepts `file://` URIs whose canonical path resides inside `filesDir/receipts/` and
 * whose header matches [ReceiptCrypto.isEncryptedFile]; all other URIs delegate to Coil's
 * standard fetchers.
 */
class EncryptedReceiptFetcher(
    private val file: File,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val decryptedBytes = ReceiptCrypto.readDecryptedBytes(file)
            ?: throw IOException("Unable to decrypt receipt image: ${file.name}")
        val buffer = Buffer().apply { write(decryptedBytes) }
        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = "image/jpeg",
            dataSource = DataSource.DISK
        )
    }

    /**
     * [Fetcher.Factory] registered on SpentFlow's process-wide Coil [ImageLoader].
     */
    class Factory(context: Context) : Fetcher.Factory<Uri> {
        private val receiptsDirCanonical: File = File(context.applicationContext.filesDir, "receipts").canonicalFile
        private val receiptsPrefix: String = receiptsDirCanonical.path.let {
            if (it.endsWith(File.separator)) it else it + File.separator
        }

        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != "file" && !(data.scheme == null && data.path?.startsWith("/") == true)) {
                return null
            }
            val rawPath = data.path ?: return null
            return try {
                val canonicalTarget = File(rawPath).canonicalFile
                if (canonicalTarget.path.startsWith(receiptsPrefix) && ReceiptCrypto.isEncryptedFile(canonicalTarget)) {
                    EncryptedReceiptFetcher(canonicalTarget, options)
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
