package com.spentflow.tracker.utils

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed `AES-256-GCM` encryption for locally stored receipt photos inside
 * `filesDir/receipts/`.
 *
 * Binary envelope format:
 * - Bytes `0..3`: ASCII magic header `"SFE1"` (`0x53 0x46 0x45 0x31`)
 * - Byte `4`: IV length in bytes (`12`)
 * - Bytes `5..(5 + ivLen - 1)`: Random GCM initialization vector generated per file
 * - Remaining bytes: AES-256-GCM ciphertext with appended 128-bit authentication tag
 *
 * Legacy unencrypted receipt files (without the `"SFE1"` magic prefix) are transparently
 * readable via [readDecryptedBytes] and upgraded in-place on startup via
 * [migratePlaintextReceiptsInDir] while keeping existing Room URI references intact.
 */
object ReceiptCrypto {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val RECEIPT_KEY_ALIAS = "spentflow_receipt_master_key_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = 16
    private const val EXPECTED_IV_BYTES = 12
    private const val MAX_RECEIPT_FILE_BYTES = 26L * 1024L * 1024L // 26 MB ceiling (25 MB raw + envelope)

    private val MAGIC_HEADER = byteArrayOf('S'.code.toByte(), 'F'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())

    /**
     * Checks whether [bytes] starts with the `"SFE1"` encrypted receipt envelope header.
     *
     * @param bytes Raw bytes read from a receipt file.
     * @return `true` if [bytes] begins with `"SFE1"`, `false` otherwise.
     */
    fun isEncryptedBytes(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC_HEADER.size) return false
        for (i in MAGIC_HEADER.indices) {
            if (bytes[i] != MAGIC_HEADER[i]) return false
        }
        return true
    }

    /**
     * Checks whether [file] is an existing receipt file starting with the `"SFE1"` magic header.
     *
     * @param file Candidate receipt file on disk.
     * @return `true` if [file] exists and carries the `"SFE1"` encrypted header.
     */
    fun isEncryptedFile(file: File): Boolean {
        if (!file.isFile || file.length() < MAGIC_HEADER.size + 1 + EXPECTED_IV_BYTES + GCM_TAG_BYTES) {
            return false
        }
        return try {
            val header = ByteArray(MAGIC_HEADER.size)
            val read = file.inputStream().use { it.read(header) }
            read == MAGIC_HEADER.size && isEncryptedBytes(header)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Encrypts [plainBytes] into an `"SFE1"` AES-256-GCM envelope using [secretKey].
     *
     * @param plainBytes Raw image bytes to encrypt.
     * @param secretKey AES-256 [SecretKey] (Android Keystore key in production or test key on JVM).
     * @return Self-contained encrypted envelope bytes (`magic || ivLen || iv || ciphertext+tag`).
     */
    internal fun encryptBytes(plainBytes: ByteArray, secretKey: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        require(iv.size in 1..255) { "Unexpected GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plainBytes)

        val output = ByteArray(MAGIC_HEADER.size + 1 + iv.size + ciphertext.size)
        System.arraycopy(MAGIC_HEADER, 0, output, 0, MAGIC_HEADER.size)
        output[MAGIC_HEADER.size] = iv.size.toByte()
        System.arraycopy(iv, 0, output, MAGIC_HEADER.size + 1, iv.size)
        System.arraycopy(ciphertext, 0, output, MAGIC_HEADER.size + 1 + iv.size, ciphertext.size)
        return output
    }

    /**
     * Decrypts an `"SFE1"` AES-256-GCM envelope using [secretKey].
     *
     * @param encryptedBytes Complete `"SFE1"` envelope bytes.
     * @param secretKey AES-256 [SecretKey] matching the key used during encryption.
     * @return Decrypted plaintext image bytes.
     * @throws IllegalArgumentException If the header or IV length is invalid/truncated.
     * @throws javax.crypto.AEADBadTagException If the ciphertext or IV was tampered with or key mismatches.
     */
    internal fun decryptBytes(encryptedBytes: ByteArray, secretKey: SecretKey): ByteArray {
        require(isEncryptedBytes(encryptedBytes)) { "Missing encrypted receipt header" }
        require(encryptedBytes.size > MAGIC_HEADER.size + 1) { "Truncated encrypted receipt envelope" }

        val ivLen = encryptedBytes[MAGIC_HEADER.size].toInt() and 0xFF
        val payloadOffset = MAGIC_HEADER.size + 1 + ivLen
        require(ivLen in 12..16 && encryptedBytes.size >= payloadOffset + GCM_TAG_BYTES) {
            "Invalid or truncated encrypted receipt IV/payload"
        }

        val iv = encryptedBytes.copyOfRange(MAGIC_HEADER.size + 1, payloadOffset)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(encryptedBytes, payloadOffset, encryptedBytes.size - payloadOffset)
    }

    /**
     * Encrypts [plainBytes] using the Android Keystore receipt master key and atomically writes
     * the encrypted envelope to [targetFile] via a sibling temporary file.
     *
     * @param targetFile Destination file inside `filesDir/receipts/`.
     * @param plainBytes Plaintext JPEG/image bytes to encrypt.
     * @return `true` if the encrypted file was written and renamed successfully, `false` otherwise.
     */
    fun encryptAndWriteFile(targetFile: File, plainBytes: ByteArray): Boolean {
        return encryptAndWriteFileWithKey(targetFile, plainBytes, getOrCreateReceiptKey())
    }

    /**
     * Testable variant of [encryptAndWriteFile] accepting an explicit [secretKey].
     */
    internal fun encryptAndWriteFileWithKey(
        targetFile: File,
        plainBytes: ByteArray,
        secretKey: SecretKey
    ): Boolean {
        if (plainBytes.isEmpty() || plainBytes.size.toLong() > MAX_RECEIPT_FILE_BYTES) return false
        val parent = targetFile.parentFile ?: return false
        if (!parent.exists()) parent.mkdirs()

        val encrypted = encryptBytes(plainBytes, secretKey)
        val tempFile = File(parent, "${targetFile.name}.enc.tmp")
        return try {
            FileOutputStream(tempFile).use { out ->
                out.write(encrypted)
                out.flush()
            }
            if (targetFile.exists() && !targetFile.delete()) {
                // On rename overwrite failure fallback
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            } else if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile.isFile && targetFile.length() > 0L
        } catch (_: Exception) {
            tempFile.delete()
            false
        }
    }

    /**
     * Reads [file] and returns its decrypted bytes if it starts with `"SFE1"`, or its raw bytes
     * directly if it is a legacy unencrypted receipt image.
     *
     * Enforces [MAX_RECEIPT_FILE_BYTES] to guard against memory exhaustion.
     *
     * @param file Receipt file inside `filesDir/receipts/`.
     * @return Plaintext image bytes in memory, or `null` if missing, oversized, or decryption fails.
     */
    fun readDecryptedBytes(file: File): ByteArray? {
        return readDecryptedBytesWithKey(file) { getOrCreateReceiptKey() }
    }

    /**
     * Testable variant of [readDecryptedBytes] accepting a lazy [secretKeyProvider].
     */
    internal fun readDecryptedBytesWithKey(
        file: File,
        secretKeyProvider: () -> SecretKey
    ): ByteArray? {
        if (!file.isFile) return null
        val len = file.length()
        if (len <= 0L || len > MAX_RECEIPT_FILE_BYTES) return null

        return try {
            val raw = file.readBytes()
            if (isEncryptedBytes(raw)) {
                decryptBytes(raw, secretKeyProvider())
            } else {
                raw
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /**
     * Upgrades any legacy plaintext receipt files in [receiptsDir] to `"SFE1"` AES-256-GCM
     * encryption in-place, preserving filenames so persisted Room `file://` URIs stay valid.
     *
     * @param receiptsDir Application's `filesDir/receipts/` directory.
     * @return Number of legacy files migrated to encrypted format.
     */
    fun migratePlaintextReceiptsInDir(receiptsDir: File): Int {
        if (!receiptsDir.isDirectory) return 0
        return migratePlaintextReceiptsInDirWithKey(receiptsDir, getOrCreateReceiptKey())
    }

    /**
     * Testable variant of [migratePlaintextReceiptsInDir] accepting an explicit [secretKey].
     */
    internal fun migratePlaintextReceiptsInDirWithKey(receiptsDir: File, secretKey: SecretKey): Int {
        if (!receiptsDir.isDirectory) return 0
        var migratedCount = 0
        val files = receiptsDir.listFiles() ?: return 0
        for (file in files) {
            if (!file.isFile || file.name.endsWith(".tmp")) continue
            val len = file.length()
            if (len <= 0L || len > MAX_RECEIPT_FILE_BYTES) continue
            if (isEncryptedFile(file)) continue

            try {
                val plainBytes = file.readBytes()
                if (!isEncryptedBytes(plainBytes) && encryptAndWriteFileWithKey(file, plainBytes, secretKey)) {
                    migratedCount++
                }
            } catch (_: Exception) {
                // Keep original file untouched if individual migration fails
            }
        }
        return migratedCount
    }

    private fun getOrCreateReceiptKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(RECEIPT_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            RECEIPT_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
