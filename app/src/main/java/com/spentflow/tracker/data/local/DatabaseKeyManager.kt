package com.spentflow.tracker.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Manages the 256-bit SQLCipher database passphrase wrapped by a hardware-backed
 * Android Keystore `AES/GCM/NoPadding` master key.
 *
 * Security design:
 * - On first launch, generates 32 cryptographically random bytes (256 bits of entropy),
 *   hex-encodes them into a 64-byte ASCII passphrase (so the exact same UTF-8 key bytes work
 *   identically in both `SupportOpenHelperFactory` and `ATTACH DATABASE ... KEY ?`), wraps the
 *   passphrase using the Android Keystore master key, and persists only the ciphertext + IV in
 *   private `SharedPreferences` (`spentflow_key_store`).
 * - The master key never leaves the Android Keystore hardware/TEE boundary.
 */
object DatabaseKeyManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "spentflow_db_keystore_alias_v1"
    private const val PREFS_NAME = "spentflow_key_store"
    private const val KEY_WRAPPED_DB_KEY = "wrapped_db_key_v1"
    private const val KEY_WRAPPED_DB_IV = "wrapped_db_iv_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val RAW_KEY_BYTES = 32

    private val SQLITE_PLAINTEXT_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    /**
     * Returns the unwrapped 64-byte UTF-8 SQLCipher passphrase for [AppDatabase], creating and
     * wrapping a new random 256-bit passphrase under Android Keystore if none exists yet.
     *
     * @param context Any Android [Context]; its application context is used for preference access.
     * @return Unwrapped 64-byte UTF-8 passphrase suitable for `SupportOpenHelperFactory`.
     */
    @Synchronized
    fun getOrCreateDatabasePassphrase(context: Context): ByteArray {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val masterKey = getOrCreateMasterKey()

        val existingCiphertext = prefs.getString(KEY_WRAPPED_DB_KEY, null)
        val existingIv = prefs.getString(KEY_WRAPPED_DB_IV, null)

        if (!existingCiphertext.isNullOrBlank() && !existingIv.isNullOrBlank()) {
            val decoder = Base64.getDecoder()
            return unwrapPassphraseWithKey(
                ciphertext = decoder.decode(existingCiphertext),
                iv = decoder.decode(existingIv),
                masterKey = masterKey
            )
        }

        val randomBytes = ByteArray(RAW_KEY_BYTES)
        SecureRandom().nextBytes(randomBytes)
        val passphrase = encodeHexPassphrase(randomBytes)
        randomBytes.fill(0)

        val (ciphertext, iv) = wrapPassphraseWithKey(passphrase, masterKey)
        val encoder = Base64.getEncoder()
        val persisted = prefs.edit()
            .putString(KEY_WRAPPED_DB_KEY, encoder.encodeToString(ciphertext))
            .putString(KEY_WRAPPED_DB_IV, encoder.encodeToString(iv))
            .commit()

        check(persisted) { "Failed to persist wrapped database encryption key" }
        return passphrase
    }

    /**
     * Returns `true` if [file] exists, has at least 16 bytes, and starts with the standard
     * unencrypted SQLite 3 magic header (`"SQLite format 3\u0000"`).
     *
     * Encrypted SQLCipher database files replace the header with random salt bytes and return `false`.
     *
     * @param file Database file to inspect.
     * @return `true` if [file] is a plaintext SQLite database, `false` otherwise.
     */
    fun isPlaintextSqliteFile(file: File): Boolean {
        if (!file.isFile || file.length() < SQLITE_PLAINTEXT_HEADER.size) return false
        return try {
            val header = ByteArray(SQLITE_PLAINTEXT_HEADER.size)
            val bytesRead = file.inputStream().use { it.read(header) }
            bytesRead == SQLITE_PLAINTEXT_HEADER.size && isPlaintextSqliteHeader(header)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Pure helper checking whether [header] starts with the 16-byte plaintext SQLite 3 header.
     *
     * @param header Leading bytes read from a database file.
     * @return `true` if [header] matches `"SQLite format 3\u0000"`.
     */
    internal fun isPlaintextSqliteHeader(header: ByteArray): Boolean {
        if (header.size < SQLITE_PLAINTEXT_HEADER.size) return false
        for (i in SQLITE_PLAINTEXT_HEADER.indices) {
            if (header[i] != SQLITE_PLAINTEXT_HEADER[i]) return false
        }
        return true
    }

    /**
     * Encodes raw random key bytes into a lowercase ASCII hex UTF-8 passphrase byte array.
     *
     * @param rawBytes Raw random entropy bytes (e.g. 32 bytes for 256-bit security).
     * @return ASCII hex byte array of length `rawBytes.size * 2`.
     */
    internal fun encodeHexPassphrase(rawBytes: ByteArray): ByteArray {
        val hexBytes = ByteArray(rawBytes.size * 2)
        for (i in rawBytes.indices) {
            val v = rawBytes[i].toInt() and 0xFF
            hexBytes[i * 2] = HEX_CHARS[v ushr 4].code.toByte()
            hexBytes[i * 2 + 1] = HEX_CHARS[v and 0x0F].code.toByte()
        }
        return hexBytes
    }

    /**
     * Encrypts [passphrase] with [masterKey] using `AES/GCM/NoPadding` and a fresh random IV.
     *
     * @param passphrase Raw passphrase bytes to wrap.
     * @param masterKey AES-256 [SecretKey] (Android Keystore or test key).
     * @return Pair of `(ciphertextWithTag, iv)`.
     */
    internal fun wrapPassphraseWithKey(passphrase: ByteArray, masterKey: SecretKey): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val ciphertext = cipher.doFinal(passphrase)
        return ciphertext to cipher.iv
    }

    /**
     * Decrypts [ciphertext] using [masterKey] and [iv] via `AES/GCM/NoPadding`.
     *
     * @param ciphertext Encrypted passphrase bytes with appended 128-bit GCM tag.
     * @param iv Initialization vector produced during [wrapPassphraseWithKey].
     * @param masterKey AES-256 [SecretKey] matching the key used to wrap.
     * @return Unwrapped plaintext passphrase bytes.
     */
    internal fun unwrapPassphraseWithKey(
        ciphertext: ByteArray,
        iv: ByteArray,
        masterKey: SecretKey
    ): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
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
