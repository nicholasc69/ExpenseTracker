package com.spentflow.tracker.utils

import com.spentflow.tracker.data.local.DatabaseKeyManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Unit tests for at-rest encryption primitives in [ReceiptCrypto] and [DatabaseKeyManager].
 */
class EncryptionAtRestTest {

    private fun generateTestAes256Key(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256, SecureRandom())
        return generator.generateKey()
    }

    /** Verifies AES-256-GCM receipt encryption round-trips, uses unique IVs, and rejects tampering or wrong keys. */
    @Test
    fun receiptCrypto_roundTripTamperAndWrongKeyRejection() {
        val key = generateTestAes256Key()
        val otherKey = generateTestAes256Key()
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4, 5, 6)

        val enc1 = ReceiptCrypto.encryptBytes(fakeJpeg, key)
        val enc2 = ReceiptCrypto.encryptBytes(fakeJpeg, key)

        assertTrue(ReceiptCrypto.isEncryptedBytes(enc1))
        assertFalse(ReceiptCrypto.isEncryptedBytes(fakeJpeg))
        assertFalse("Fresh random IVs must produce distinct ciphertexts", enc1.contentEquals(enc2))

        val decrypted = ReceiptCrypto.decryptBytes(enc1, key)
        assertArrayEquals(fakeJpeg, decrypted)

        // Wrong key must fail GCM authentication
        var wrongKeyFailed = false
        try {
            ReceiptCrypto.decryptBytes(enc1, otherKey)
        } catch (_: AEADBadTagException) {
            wrongKeyFailed = true
        }
        assertTrue("Wrong key must fail AEAD authentication", wrongKeyFailed)

        // Bit-flip tampering must fail GCM authentication
        val tampered = enc1.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0x01).toByte()
        var tamperFailed = false
        try {
            ReceiptCrypto.decryptBytes(tampered, key)
        } catch (_: AEADBadTagException) {
            tamperFailed = true
        }
        assertTrue("Tampered ciphertext must fail AEAD authentication", tamperFailed)
    }

    /** Verifies legacy plaintext receipt reading and in-place directory encryption migration preserve content. */
    @Test
    fun receiptCrypto_legacyPlaintextReadAndInPlaceMigration() {
        val key = generateTestAes256Key()
        val tempDir = File(System.getProperty("java.io.tmpdir"), "spentflow_receipt_enc_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val legacyFile = File(tempDir, "receipt_legacy.jpg")
            val alreadyEncryptedFile = File(tempDir, "receipt_already_enc.jpg")
            val tmpFile = File(tempDir, "ignore.tmp")

            val legacyBytes = "FAKE-JPEG-RECEIPT-CONTENT-12345".toByteArray(Charsets.UTF_8)
            val alreadyBytes = "ALREADY-ENCRYPTED-RECEIPT-67890".toByteArray(Charsets.UTF_8)

            legacyFile.writeBytes(legacyBytes)
            assertTrue(ReceiptCrypto.encryptAndWriteFileWithKey(alreadyEncryptedFile, alreadyBytes, key))
            tmpFile.writeBytes("temp".toByteArray())

            // Legacy plaintext file is readable transparently before migration
            assertFalse(ReceiptCrypto.isEncryptedFile(legacyFile))
            assertArrayEquals(legacyBytes, ReceiptCrypto.readDecryptedBytesWithKey(legacyFile) { key })

            // In-place migration encrypts only the legacy file
            val migrated = ReceiptCrypto.migratePlaintextReceiptsInDirWithKey(tempDir, key)
            assertEquals(1, migrated)
            assertTrue(ReceiptCrypto.isEncryptedFile(legacyFile))
            assertTrue(ReceiptCrypto.isEncryptedFile(alreadyEncryptedFile))
            assertFalse("Temp files must not be migrated", ReceiptCrypto.isEncryptedFile(tmpFile))

            // Both files decrypt cleanly after migration
            assertArrayEquals(legacyBytes, ReceiptCrypto.readDecryptedBytesWithKey(legacyFile) { key })
            assertArrayEquals(alreadyBytes, ReceiptCrypto.readDecryptedBytesWithKey(alreadyEncryptedFile) { key })

            // Running migration a second time is a no-op
            assertEquals(0, ReceiptCrypto.migratePlaintextReceiptsInDirWithKey(tempDir, key))

            // Wrong key returns null safely rather than throwing
            val wrongKey = generateTestAes256Key()
            assertNull(ReceiptCrypto.readDecryptedBytesWithKey(legacyFile) { wrongKey })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    /** Verifies SQLCipher key wrapping/unwrapping, hex encoding, and plaintext SQLite header detection. */
    @Test
    fun databaseKeyManager_keyWrappingAndSqliteHeaderDetection() {
        val masterKey = generateTestAes256Key()
        val rawEntropy = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val passphrase = DatabaseKeyManager.encodeHexPassphrase(rawEntropy)

        assertEquals(64, passphrase.size)
        val hexString = String(passphrase, Charsets.US_ASCII)
        assertTrue("Hex passphrase must contain only lowercase hex chars", hexString.all { it in '0'..'9' || it in 'a'..'f' })

        val (ciphertext, iv) = DatabaseKeyManager.wrapPassphraseWithKey(passphrase, masterKey)
        assertNotNull(iv)
        val unwrapped = DatabaseKeyManager.unwrapPassphraseWithKey(ciphertext, iv, masterKey)
        assertArrayEquals(passphrase, unwrapped)

        // Plaintext SQLite header vs encrypted random header
        val sqliteHeader = "SQLite format 3\u0000extra-bytes".toByteArray(Charsets.US_ASCII)
        val randomHeader = ByteArray(32).also { SecureRandom().nextBytes(it) }
        assertTrue(DatabaseKeyManager.isPlaintextSqliteHeader(sqliteHeader))
        assertFalse(DatabaseKeyManager.isPlaintextSqliteHeader(randomHeader))
        assertFalse(DatabaseKeyManager.isPlaintextSqliteHeader("short".toByteArray()))
    }
}
