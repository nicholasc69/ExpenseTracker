package com.spentflow.tracker.utils

import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated passphrase-based encryption (AES-256-GCM + PBKDF2WithHmacSHA256)
 * for optional encrypted SpentFlow backup exports.
 */
object BackupCrypto {

    private const val FORMAT_MARKER = "spentflow-encrypted-backup"
    private const val ENVELOPE_VERSION = 1
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val KDF_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    fun isEncryptedBackup(content: String): Boolean {
        val trimmed = content.trim()
        if (!trimmed.startsWith("{")) return false
        return try {
            val obj = JSONObject(trimmed)
            obj.optString("format") == FORMAT_MARKER
        } catch (_: Exception) {
            false
        }
    }

    fun encrypt(plaintext: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val key = deriveKey(passphrase.toCharArray(), salt, KDF_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        return JSONObject().apply {
            put("format", FORMAT_MARKER)
            put("version", ENVELOPE_VERSION)
            put("kdf", KDF_ALGORITHM)
            put("iterations", KDF_ITERATIONS)
            put("salt", encoder.encodeToString(salt))
            put("iv", encoder.encodeToString(iv))
            put("ciphertext", encoder.encodeToString(ciphertext))
        }.toString(2)
    }

    fun decrypt(envelopeJson: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Passphrase is required to decrypt this backup" }
        val obj = JSONObject(envelopeJson)
        require(obj.optString("format") == FORMAT_MARKER) { "Unsupported encrypted backup format" }
        val iterations = obj.optInt("iterations", KDF_ITERATIONS)
        require(iterations in 10_000..1_000_000) { "Unsupported KDF iteration count" }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(obj.getString("salt"))
        val iv = decoder.decode(obj.getString("iv"))
        val ciphertext = decoder.decode(obj.getString("ciphertext"))

        val key = deriveKey(passphrase.toCharArray(), salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintextBytes = cipher.doFinal(ciphertext)
        return String(plaintextBytes, Charsets.UTF_8)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            return SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
            password.fill('\u0000')
        }
    }
}
