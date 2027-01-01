package com.spentflow.tracker.utils

import coil.ComponentRegistry
import coil.decode.DataSource
import coil.fetch.SourceResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Unit tests for [EncryptedReceiptFetcher], verifying Coil [File] registration, in-memory
 * AES-256-GCM decryption, legacy plaintext compatibility, and canonical path traversal protection.
 */
class EncryptedReceiptFetcherTest {

    private fun generateTestKey(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256, SecureRandom())
        return generator.generateKey()
    }

    @Test
    fun fileFactory_isRegisteredForFileTypeInComponentRegistry() {
        val tempRoot = File(System.getProperty("java.io.tmpdir"), "spentflow_coil_reg_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val receiptsDir = File(tempRoot, "receipts").apply { mkdirs() }
            val registry = ComponentRegistry.Builder()
                .add(EncryptedReceiptFetcher.FileFactory(receiptsDir))
                .build()

            val registeredForFile = registry.fetcherFactories.any { (factory, type) ->
                factory is EncryptedReceiptFetcher.FileFactory && type == File::class.java
            }
            assertTrue(
                "EncryptedReceiptFetcher.FileFactory must be registered for java.io.File so Coil invokes it after FileUriMapper",
                registeredForFile
            )
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun fetch_decryptsEncryptedAndReadsLegacyReceiptsInMemory() = runBlocking {
        val key = generateTestKey()
        val wrongKey = generateTestKey()
        val tempRoot = File(System.getProperty("java.io.tmpdir"), "spentflow_coil_fetch_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val receiptsDir = File(tempRoot, "receipts").apply { mkdirs() }
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }

            val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 10, 20, 30, 40)
            val encryptedFile = File(receiptsDir, "receipt_enc.jpg")
            assertTrue(ReceiptCrypto.encryptAndWriteFileWithKey(encryptedFile, fakeJpeg, key))

            val legacyFile = File(receiptsDir, "receipt_legacy.jpg").apply { writeBytes(fakeJpeg) }

            // 1. Encrypted receipt decrypts cleanly to exact JPEG bytes
            val encFetcher = EncryptedReceiptFetcher(
                file = encryptedFile,
                cacheDirProvider = { cacheDir },
                decryptProvider = { f -> ReceiptCrypto.readDecryptedBytesWithKey(f) { key } }
            )
            val encResult = encFetcher.fetch() as SourceResult
            assertEquals(DataSource.DISK, encResult.dataSource)
            assertNull("mimeType should be null so Coil sniffs JPEG/PNG/WebP/HEIF", encResult.mimeType)
            assertArrayEquals(fakeJpeg, encResult.source.source().readByteArray())

            // 2. Legacy plaintext receipt inside receipts/ also loads transparently
            val legacyFetcher = EncryptedReceiptFetcher(
                file = legacyFile,
                cacheDirProvider = { cacheDir },
                decryptProvider = { f -> ReceiptCrypto.readDecryptedBytesWithKey(f) { key } }
            )
            val legacyResult = legacyFetcher.fetch() as SourceResult
            assertArrayEquals(fakeJpeg, legacyResult.source.source().readByteArray())

            // 3. Wrong key / corrupted ciphertext throws IOException cleanly
            val badFetcher = EncryptedReceiptFetcher(
                file = encryptedFile,
                cacheDirProvider = { cacheDir },
                decryptProvider = { f -> ReceiptCrypto.readDecryptedBytesWithKey(f) { wrongKey } }
            )
            var failedWithIo = false
            try {
                badFetcher.fetch()
            } catch (_: IOException) {
                failedWithIo = true
            }
            assertTrue("Decryption failure must throw IOException", failedWithIo)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun resolveReceiptFile_enforcesStrictCanonicalDirectoryContainment() {
        val tempRoot = File(System.getProperty("java.io.tmpdir"), "spentflow_coil_path_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val receiptsDir = File(tempRoot, "receipts").apply { mkdirs() }
            val siblingDir = File(tempRoot, "receipts_other").apply { mkdirs() }
            val validFile = File(receiptsDir, "receipt_1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val outsideFile = File(tempRoot, "secret.db").apply { writeBytes(byteArrayOf(4, 5, 6)) }
            val siblingPrefixFile = File(siblingDir, "fake.jpg").apply { writeBytes(byteArrayOf(7, 8, 9)) }
            val traversalFile = File(receiptsDir, "../secret.db")
            val missingFile = File(receiptsDir, "does_not_exist.jpg")

            assertNotNull(EncryptedReceiptFetcher.resolveReceiptFile(validFile, receiptsDir))
            assertNull("Files outside receipts/ must be rejected", EncryptedReceiptFetcher.resolveReceiptFile(outsideFile, receiptsDir))
            assertNull("Sibling directory sharing name prefix must be rejected", EncryptedReceiptFetcher.resolveReceiptFile(siblingPrefixFile, receiptsDir))
            assertNull("Path traversal via '..' must be rejected", EncryptedReceiptFetcher.resolveReceiptFile(traversalFile, receiptsDir))
            assertNull("Non-existent files must be rejected", EncryptedReceiptFetcher.resolveReceiptFile(missingFile, receiptsDir))
            assertNull("Directory itself must be rejected", EncryptedReceiptFetcher.resolveReceiptFile(receiptsDir, receiptsDir))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
