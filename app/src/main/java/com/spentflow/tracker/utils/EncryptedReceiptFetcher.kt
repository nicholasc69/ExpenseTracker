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
 * in memory so `AsyncImage` composables never write plaintext images back to disk.
 *
 * Coil 2.x runs its built-in `StringMapper` (`String -> Uri`) and `FileUriMapper` (`Uri -> File`)
 * before invoking fetchers, so local `file://` receipt URIs arrive at the fetcher stage as
 * [File] instances. Registering [FileFactory] (`Fetcher.Factory<File>`) intercepts all `String`,
 * `Uri`, and `File` models pointing inside `filesDir/receipts/`, while [UriFactory]
 * (`Fetcher.Factory<Uri>`) provides a defensive fallback for any unmapped `file://` URIs.
 *
 * Both encrypted (`"SFE1"`) and legacy plaintext files inside `filesDir/receipts/` are served
 * transparently via [ReceiptCrypto.readDecryptedBytes]; any path outside `filesDir/receipts/`
 * returns `null` so Coil delegates to its default fetchers.
 */
class EncryptedReceiptFetcher internal constructor(
    private val file: File,
    private val cacheDirProvider: () -> File,
    private val decryptProvider: (File) -> ByteArray? = { ReceiptCrypto.readDecryptedBytes(it) }
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val decryptedBytes = decryptProvider(file)
            ?: throw IOException("Unable to decrypt receipt image: ${file.name}")
        val buffer = Buffer().apply { write(decryptedBytes) }
        return SourceResult(
            source = ImageSource(source = buffer, cacheDirectory = cacheDirProvider()),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }

    /**
     * Primary Coil [Fetcher.Factory] for [File] models inside `filesDir/receipts/`.
     *
     * Handles `String` (`"file:///..."`), `Uri` (`file:///...`), and `File` inputs after Coil's
     * built-in `StringMapper` and `FileUriMapper` run.
     */
    class FileFactory internal constructor(
        receiptsDir: File,
        private val decryptProvider: (File) -> ByteArray? = { ReceiptCrypto.readDecryptedBytes(it) }
    ) : Fetcher.Factory<File> {
        private val receiptsDirCanonical: File = receiptsDir.canonicalFile

        constructor(context: Context) : this(File(context.applicationContext.filesDir, "receipts"))

        override fun create(data: File, options: Options, imageLoader: ImageLoader): Fetcher? {
            val target = resolveReceiptFile(data, receiptsDirCanonical) ?: return null
            return EncryptedReceiptFetcher(
                file = target,
                cacheDirProvider = { options.context.cacheDir },
                decryptProvider = decryptProvider
            )
        }
    }

    /**
     * Defensive Coil [Fetcher.Factory] for `file://` or bare-path [Uri] models in case a URI
     * reaches the fetcher stage without being converted by `FileUriMapper`.
     */
    class UriFactory internal constructor(
        receiptsDir: File,
        private val decryptProvider: (File) -> ByteArray? = { ReceiptCrypto.readDecryptedBytes(it) }
    ) : Fetcher.Factory<Uri> {
        private val receiptsDirCanonical: File = receiptsDir.canonicalFile

        constructor(context: Context) : this(File(context.applicationContext.filesDir, "receipts"))

        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != "file" && !(data.scheme == null && data.path?.startsWith("/") == true)) {
                return null
            }
            val rawPath = data.path ?: return null
            val target = resolveReceiptFile(File(rawPath), receiptsDirCanonical) ?: return null
            return EncryptedReceiptFetcher(
                file = target,
                cacheDirProvider = { options.context.cacheDir },
                decryptProvider = decryptProvider
            )
        }
    }

    companion object {
        /**
         * Resolves [candidate] canonically and verifies that it is an existing regular file
         * strictly contained within [receiptsDirCanonical] to prevent directory traversal.
         *
         * @param candidate Candidate receipt file path.
         * @param receiptsDirCanonical Canonical `filesDir/receipts/` root directory.
         * @return Canonical [File] if strictly inside `receiptsDirCanonical` and readable as a file,
         *   or `null` otherwise.
         */
        internal fun resolveReceiptFile(candidate: File, receiptsDirCanonical: File): File? {
            return try {
                val basePath = receiptsDirCanonical.canonicalFile.path.let {
                    if (it.endsWith(File.separator)) it else it + File.separator
                }
                val canonicalTarget = candidate.canonicalFile
                if (canonicalTarget.path.startsWith(basePath) && canonicalTarget.isFile) {
                    canonicalTarget
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
