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
 * Authenticated passphrase-based encryption (`AES-256-GCM` with `PBKDF2WithHmacSHA256`)
 * for optional encrypted SpentFlow backup exports.
 *
 * Security parameters:
 * - Cipher: `AES/GCM/NoPadding` with a 256-bit key, random 12-byte (96-bit) IV, and 128-bit authentication tag.
 * - KDF: `PBKDF2WithHmacSHA256` with a random 16-byte salt and `120_000` default iterations.
 * - Envelope: Pretty-printed version-1 JSON object containing `format`, `version`, `kdf`, `iterations`,
 *   and Base64-encoded `salt`, `iv`, and `ciphertext`.
 */
object BackupCrypto {

    /** Minimum required passphrase length when creating new encrypted backup exports. */
    const val MIN_PASSPHRASE_LENGTH = 8

    private const val FORMAT_MARKER = "spentflow-encrypted-backup"
    private const val ENVELOPE_VERSION = 1
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val KDF_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    /**
     * Checks whether [content] is a JSON envelope formatted by [encrypt].
     *
     * Performs a lightweight prefix check before parsing JSON and verifying the `format` marker.
     *
     * @param content Raw backup document text to inspect.
     * @return `true` if [content] is a valid JSON object whose `format` equals `"spentflow-encrypted-backup"`,
     *   or `false` otherwise.
     */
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

    /**
     * Encrypts [plaintext] using a key derived from [passphrase] and wraps it in a versioned JSON envelope.
     *
     * Generates a fresh cryptographically strong random salt (16 bytes) and GCM IV (12 bytes) on
     * every call via [SecureRandom].
     *
     * @param plaintext UTF-8 backup JSON string to encrypt.
     * @param passphrase User passphrase (at least [MIN_PASSPHRASE_LENGTH] characters) used to derive the 256-bit AES key.
     * @return Pretty-printed JSON envelope containing KDF metadata and Base64-encoded salt, IV, and ciphertext.
     * @throws IllegalArgumentException if [passphrase] is shorter than [MIN_PASSPHRASE_LENGTH].
     * @throws java.security.GeneralSecurityException if the underlying JCA cipher or KDF provider fails.
     */
    fun encrypt(plaintext: String, passphrase: String): String {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters"
        }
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

    /**
     * Decrypts and authenticates an encrypted backup envelope produced by [encrypt].
     *
     * Enforces that the envelope's `format` marker matches and that the KDF iteration count falls
     * within the safe range `10_000..1_000_000` (preventing both weak-KDF downgrade and CPU DoS).
     *
     * @param envelopeJson JSON envelope string containing KDF parameters and Base64-encoded payload fields.
     * @param passphrase Non-empty user passphrase matching the one used during encryption.
     * @return Decrypted UTF-8 plaintext backup JSON.
     * @throws IllegalArgumentException if [passphrase] is empty, the format marker is unrecognized,
     *   the iteration count is out of bounds, or any Base64 field is malformed.
     * @throws org.json.JSONException if [envelopeJson] is invalid JSON or missing required fields (`salt`, `iv`, `ciphertext`).
     * @throws javax.crypto.AEADBadTagException if [passphrase] is incorrect or the ciphertext/IV was tampered with.
     * @throws java.security.GeneralSecurityException if key derivation or decryption fails.
     */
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

    /**
     * Derives a 256-bit AES [SecretKeySpec] from [password] and [salt] using `PBKDF2WithHmacSHA256`.
     *
     * Clears both the internal [PBEKeySpec] copy and the caller-supplied [password] character array
     * in a `finally` block to minimize sensitive material lifetime in heap memory.
     *
     * @param password Mutable passphrase character array (zeroed out before returning).
     * @param salt Random salt bytes for key derivation.
     * @param iterations PBKDF2 iteration count.
     * @return Derived 256-bit AES [SecretKeySpec].
     */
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
