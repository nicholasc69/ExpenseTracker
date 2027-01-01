package com.spentflow.tracker.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.local.entity.ExpenseEntity
import com.spentflow.tracker.data.local.entity.ReportEntity
import com.spentflow.tracker.data.local.entity.TripEntity
import com.spentflow.tracker.data.model.Expense
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStreamWriter

/**
 * Manages full-database JSON backup export and atomic restore for trips, reports, and expenses.
 *
 * Security and data-integrity guarantees:
 * - Supports optional passphrase-based AES-256-GCM encryption via [BackupCrypto].
 * - Caps all URI reads at 25 MB ([MAX_BACKUP_BYTES]) to guard against memory exhaustion.
 * - Validates schema version (`1..2`), required collections, numeric finiteness, foreign-key
 *   references, currency codes, and canonical `filesDir/receipts/` containment for receipt URIs
 *   *before* starting the destructive Room transaction so invalid files never wipe existing data.
 *
 * @param database Room [AppDatabase] backing trips, reports, and expenses.
 * @param context Optional Android [Context] (stored as `applicationContext`) used to enforce
 *   canonical `filesDir/receipts/` path containment when restoring receipt URIs.
 */
class BackupManager(
    private val database: AppDatabase,
    context: Context? = null
) {
    private val appContext: Context? = context?.applicationContext

    /**
     * Snapshots all trips, reports, and expenses inside a single Room transaction on [Dispatchers.IO]
     * and serializes them into a pretty-printed version-2 backup JSON string.
     *
     * Omits non-finite/non-positive custom exchange rates and emits both the multi-photo
     * `receiptUris` JSON array and the legacy serialized `receiptUri` field for compatibility.
     *
     * @return Pretty-printed UTF-8 JSON backup document.
     */
    suspend fun createBackupJson(): String = withContext(Dispatchers.IO) {
        val (trips, reports, expenses) = database.withTransaction {
            Triple(
                database.tripDao().getAllTripsSync(),
                database.reportDao().getAllReportsSync(),
                database.expenseDao().getAllExpensesSync()
            )
        }

        val root = JSONObject()
        root.put("version", CURRENT_BACKUP_VERSION)
        root.put("exportTimestamp", System.currentTimeMillis())

        val tripsArray = JSONArray()
        trips.forEach { trip ->
            val obj = JSONObject()
            obj.put("id", trip.id)
            obj.put("destination", trip.destination)
            obj.put("purpose", trip.purpose)
            obj.put("startDate", trip.startDate)
            obj.put("endDate", trip.endDate)
            obj.put("currency", trip.currency)
            obj.put("status", trip.status)
            trip.customExchangeRate?.takeIf { it.isFinite() && it > 0.0 }?.let {
                obj.put("customExchangeRate", it)
            }
            trip.customExchangeRateHomeCurrency?.let {
                obj.put("customExchangeRateHomeCurrency", it)
            }
            obj.put("createdAt", trip.createdAt)
            tripsArray.put(obj)
        }
        root.put("trips", tripsArray)

        val reportsArray = JSONArray()
        reports.forEach { report ->
            val obj = JSONObject()
            obj.put("id", report.id)
            obj.put("title", report.title)
            obj.put("description", report.description)
            obj.put("status", report.status)
            obj.put("createdAt", report.createdAt)
            report.submittedAt?.let { obj.put("submittedAt", it) }
            report.approvedAt?.let { obj.put("approvedAt", it) }
            obj.put("currency", report.currency)
            obj.put("submitterName", report.submitterName)
            obj.put("approverComment", report.approverComment)
            report.tripId?.let { obj.put("tripId", it) }
            reportsArray.put(obj)
        }
        root.put("reports", reportsArray)

        val expensesArray = JSONArray()
        expenses.forEach { exp ->
            val obj = JSONObject()
            obj.put("id", exp.id)
            obj.put("merchant", exp.merchant)
            obj.put("amount", exp.amount)
            obj.put("currency", exp.currency)
            obj.put("category", exp.category)
            obj.put("date", exp.date)
            obj.put("notes", exp.notes)
            exp.reportId?.let { obj.put("reportId", it) }
            exp.tripId?.let { obj.put("tripId", it) }
            obj.put("isReimbursable", exp.isReimbursable)
            obj.put("isBusiness", exp.isBusiness)
            obj.put("paymentMethod", exp.paymentMethod)
            exp.receiptUri?.let { raw ->
                val uris = Expense.deserializeReceiptUris(raw)
                if (uris.isNotEmpty()) {
                    val urisArray = JSONArray()
                    uris.forEach { urisArray.put(it) }
                    obj.put("receiptUris", urisArray)
                    obj.put("receiptUri", raw)
                }
            }
            exp.receiptOcrConfidence?.takeIf { it.isFinite() }?.let {
                obj.put("receiptOcrConfidence", it)
            }
            obj.put("isFlagged", exp.isFlagged)
            obj.put("flagReason", exp.flagReason)
            expensesArray.put(obj)
        }
        root.put("expenses", expensesArray)

        return@withContext root.toString(2)
    }

    /**
     * Parses, validates, and atomically restores a SpentFlow backup JSON string into [database]
     * on [Dispatchers.IO].
     *
     * If [jsonContent] is detected as an encrypted envelope via [BackupCrypto.isEncryptedBackup],
     * it is decrypted with [passphrase] first. Existing database rows are only cleared and replaced
     * inside a single Room transaction after [parseAndValidateBackup] succeeds in full.
     *
     * @param jsonContent Plaintext backup JSON or an encrypted [BackupCrypto] envelope string.
     * @param passphrase Optional passphrase required when [jsonContent] is encrypted.
     * @return `true` if the database was successfully restored, or `false` if decryption,
     *   validation, database insertion, or memory allocation failed.
     */
    suspend fun restoreBackupJson(
        jsonContent: String,
        passphrase: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val plainJson = if (BackupCrypto.isEncryptedBackup(jsonContent)) {
                val activePassphrase = passphrase?.takeIf { it.isNotEmpty() } ?: return@withContext false
                BackupCrypto.decrypt(jsonContent, activePassphrase)
            } else {
                jsonContent
            }

            val parsed = parseAndValidateBackup(plainJson, appContext) ?: return@withContext false

            database.withTransaction {
                database.expenseDao().deleteAll()
                database.reportDao().deleteAll()
                database.tripDao().deleteAll()

                if (parsed.trips.isNotEmpty()) {
                    database.tripDao().insertTrips(parsed.trips)
                }
                if (parsed.reports.isNotEmpty()) {
                    database.reportDao().insertReports(parsed.reports)
                }
                if (parsed.expenses.isNotEmpty()) {
                    database.expenseDao().insertExpenses(parsed.expenses)
                }
            }

            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Backup restore failed: ${e.javaClass.simpleName}")
            }
            false
        } catch (_: OutOfMemoryError) {
            false
        }
    }

    /**
     * Generates a full database backup, encrypts it with [BackupCrypto.encrypt] (`AES-256-GCM`),
     * and writes it as UTF-8 to the destination document [uri] on [Dispatchers.IO].
     *
     * Encryption is mandatory for all new backup exports; requests with a passphrase shorter than
     * [BackupCrypto.MIN_PASSPHRASE_LENGTH] are rejected without writing to [uri].
     *
     * @param context Context whose `ContentResolver` is used to open [uri] for writing.
     * @param uri Target Storage Access Framework (or content) URI.
     * @param passphrase Mandatory encryption passphrase (at least [BackupCrypto.MIN_PASSPHRASE_LENGTH] chars).
     * @return `true` if the encrypted backup was written and flushed successfully, or `false` on error.
     */
    suspend fun exportBackupToUri(
        context: Context,
        uri: Uri,
        passphrase: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (passphrase.length < BackupCrypto.MIN_PASSPHRASE_LENGTH) {
            return@withContext false
        }
        try {
            val plainJson = createBackupJson()
            val payload = BackupCrypto.encrypt(plainJson, passphrase)
            val outputStream = context.contentResolver.openOutputStream(uri) ?: return@withContext false
            outputStream.use { stream ->
                OutputStreamWriter(stream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
            }
            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Backup export failed: ${e.javaClass.simpleName}")
            }
            false
        }
    }

    /**
     * Inspects a backup document at [uri] on [Dispatchers.IO] to determine whether it requires a
     * decryption passphrase before restoring.
     *
     * @param context Context whose `ContentResolver` is used to read [uri].
     * @param uri Source backup document URI.
     * @return `true` if the file is a valid encrypted SpentFlow backup envelope within [MAX_PEEK_BYTES],
     *   or `false` otherwise.
     */
    suspend fun peekIsEncrypted(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val text = readBoundedUtf8(context, uri, MAX_PEEK_BYTES) ?: return@withContext false
            BackupCrypto.isEncryptedBackup(text)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Reads a backup document from [uri] (capped at [MAX_BACKUP_BYTES]) on [Dispatchers.IO] and
     * restores it into [database] via [restoreBackupJson].
     *
     * @param context Context whose `ContentResolver` is used to read [uri].
     * @param uri Source backup document URI.
     * @param passphrase Optional decryption passphrase if the document is encrypted.
     * @return `true` if the backup was read, validated, and restored, or `false` on error or oversize file.
     */
    suspend fun restoreBackupFromUri(
        context: Context,
        uri: Uri,
        passphrase: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val content = readBoundedUtf8(context, uri, MAX_BACKUP_BYTES) ?: return@withContext false
            restoreBackupJson(content, passphrase)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Backup restore from URI failed: ${e.javaClass.simpleName}")
            }
            false
        } catch (_: OutOfMemoryError) {
            false
        }
    }

    /**
     * Reads UTF-8 text from [uri] in 8 KB chunks, aborting and returning `null` if the stream
     * exceeds [maxBytes] to protect against memory exhaustion on oversized files.
     *
     * @param context Context providing `ContentResolver`.
     * @param uri Source content URI to read.
     * @param maxBytes Hard upper limit on bytes read.
     * @return Decoded UTF-8 string, or `null` if the stream could not be opened or exceeded [maxBytes].
     */
    private fun readBoundedUtf8(context: Context, uri: Uri, maxBytes: Int): String? {
        val inputStream: InputStream = context.contentResolver.openInputStream(uri) ?: return null
        return inputStream.use { stream ->
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            var totalRead = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                totalRead += read
                if (totalRead > maxBytes) {
                    return null
                }
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }

    /**
     * Validated, sanitized entity collections produced by [parseAndValidateBackup] and ready for
     * atomic Room insertion.
     *
     * @property trips Validated [TripEntity] records.
     * @property reports Validated [ReportEntity] records with verified `tripId` references.
     * @property expenses Validated [ExpenseEntity] records with verified foreign keys and safe receipt URIs.
     */
    internal data class ParsedBackup(
        val trips: List<TripEntity>,
        val reports: List<ReportEntity>,
        val expenses: List<ExpenseEntity>
    )

    companion object {
        private const val TAG = "BackupManager"
        private const val CURRENT_BACKUP_VERSION = 2
        private const val MAX_BACKUP_BYTES = 25 * 1024 * 1024 // 25 MB
        private const val MAX_PEEK_BYTES = 25 * 1024 * 1024

        /**
         * Parses and strictly validates a plaintext SpentFlow backup JSON payload.
         *
         * Validation and normalization rules:
         * - Requires `version` in `1..CURRENT_BACKUP_VERSION` and non-null `trips`, `reports`, and
         *   `expenses` JSON arrays (rejecting arbitrary unrelated JSON objects).
         * - Rejects trips with blank destinations, reports with blank titles, or expenses with
         *   negative or non-finite amounts.
         * - Clamps trip `endDate >= startDate` and expense `receiptOcrConfidence` to `0f..1f`.
         * - Nullifies dangling `tripId` and `reportId` foreign keys that do not reference restored IDs.
         * - Migrates legacy report status `"DRAFT"` to `"SAVED"` and strips placeholder `"John Doe"` submitters.
         * - Sanitizes 3-letter ISO currency codes (defaulting invalid values to `"USD"`).
         * - Filters restored receipt URIs through [isSafeReceiptUri] against `filesDir/receipts/`.
         *
         * @param jsonContent Plaintext backup JSON string.
         * @param context Optional context used to resolve the canonical `filesDir/receipts/` boundary.
         * @return Validated [ParsedBackup], or `null` if the payload fails structural or field validation.
         * @throws org.json.JSONException if [jsonContent] is syntactically malformed JSON.
         */
        internal fun parseAndValidateBackup(jsonContent: String, context: Context?): ParsedBackup? {
            if (jsonContent.isBlank()) return null
            val root = JSONObject(jsonContent)

            // Reject arbitrary unrelated JSON files (e.g. "{}") so restore never wipes data silently
            val version = root.optInt("version", -1)
            val hasRequiredStructure = version in 1..CURRENT_BACKUP_VERSION &&
                root.has("trips") && !root.isNull("trips") &&
                root.has("reports") && !root.isNull("reports") &&
                root.has("expenses") && !root.isNull("expenses")
            if (!hasRequiredStructure) return null

            val tripsArray = root.optJSONArray("trips") ?: return null
            val reportsArray = root.optJSONArray("reports") ?: return null
            val expensesArray = root.optJSONArray("expenses") ?: return null

            val now = System.currentTimeMillis()
            val tripsList = ArrayList<TripEntity>(tripsArray.length())
            val validTripIds = HashSet<Long>(tripsArray.length())

            for (i in 0 until tripsArray.length()) {
                val obj = tripsArray.optJSONObject(i) ?: return null
                val id = obj.optLong("id", 0L)
                val destination = obj.optString("destination", "").trim()
                if (destination.isEmpty()) return null

                val startDate = obj.optLong("startDate", now)
                val endDate = obj.optLong("endDate", startDate).coerceAtLeast(startDate)
                val rawRate = if (!obj.isNull("customExchangeRate")) {
                    obj.optDouble("customExchangeRate", Double.NaN)
                        .takeIf { it.isFinite() && it > 0.0 }
                } else {
                    null
                }
                val rateHome = if (!obj.isNull("customExchangeRateHomeCurrency")) {
                    sanitizeCurrencyOrNull(obj.optString("customExchangeRateHomeCurrency", ""))
                } else {
                    null
                }

                if (id > 0L) validTripIds.add(id)
                tripsList.add(
                    TripEntity(
                        id = id,
                        destination = destination,
                        purpose = obj.optString("purpose", "").trim(),
                        startDate = startDate,
                        endDate = endDate,
                        currency = sanitizeCurrency(obj.optString("currency", "USD")),
                        status = obj.optString("status", "ACTIVE"),
                        customExchangeRate = rawRate,
                        customExchangeRateHomeCurrency = if (rawRate != null) rateHome else null,
                        createdAt = obj.optLong("createdAt", now)
                    )
                )
            }

            val reportsList = ArrayList<ReportEntity>(reportsArray.length())
            val validReportIds = HashSet<Long>(reportsArray.length())

            for (i in 0 until reportsArray.length()) {
                val obj = reportsArray.optJSONObject(i) ?: return null
                val id = obj.optLong("id", 0L)
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) return null

                val submittedAt = if (!obj.isNull("submittedAt")) obj.optLong("submittedAt") else null
                val approvedAt = if (!obj.isNull("approvedAt")) obj.optLong("approvedAt") else null
                val rawTripId = if (!obj.isNull("tripId")) obj.optLong("tripId", -1L).takeIf { it > 0L } else null
                val safeTripId = rawTripId?.takeIf { it in validTripIds }
                val rawSubmitter = obj.optString("submitterName", "").trim()
                val rawStatus = obj.optString("status", "SAVED")

                if (id > 0L) validReportIds.add(id)
                reportsList.add(
                    ReportEntity(
                        id = id,
                        title = title,
                        description = obj.optString("description", ""),
                        status = if (rawStatus == "DRAFT") "SAVED" else rawStatus,
                        createdAt = obj.optLong("createdAt", now),
                        submittedAt = submittedAt,
                        approvedAt = approvedAt,
                        currency = sanitizeCurrency(obj.optString("currency", "USD")),
                        submitterName = if (rawSubmitter == "John Doe") "" else rawSubmitter,
                        approverComment = obj.optString("approverComment", ""),
                        tripId = safeTripId
                    )
                )
            }

            val allowedReceiptsDir = context?.let { File(it.filesDir, "receipts").canonicalFile }
            val expensesList = ArrayList<ExpenseEntity>(expensesArray.length())

            for (i in 0 until expensesArray.length()) {
                val obj = expensesArray.optJSONObject(i) ?: return null
                val amount = obj.optDouble("amount", Double.NaN)
                if (!amount.isFinite() || amount < 0.0) return null

                val rawUris = mutableListOf<String>()
                if (!obj.isNull("receiptUris")) {
                    val arr = obj.optJSONArray("receiptUris")
                    if (arr != null) {
                        for (j in 0 until arr.length()) {
                            if (!arr.isNull(j)) {
                                val item = arr.optString(j, "").trim()
                                if (item.isNotEmpty()) rawUris.add(item)
                            }
                        }
                    }
                } else if (!obj.isNull("receiptUri")) {
                    val single = obj.optString("receiptUri", "").trim()
                    if (single.isNotEmpty()) {
                        rawUris.addAll(Expense.deserializeReceiptUris(single))
                    }
                }

                val safeUris = rawUris.filter { isSafeReceiptUri(it, allowedReceiptsDir) }
                val restoredReceiptUri = Expense.serializeReceiptUris(safeUris)

                val rawReportId = if (!obj.isNull("reportId")) obj.optLong("reportId", -1L).takeIf { it > 0L } else null
                val rawTripId = if (!obj.isNull("tripId")) obj.optLong("tripId", -1L).takeIf { it > 0L } else null
                val rawConfidence = if (!obj.isNull("receiptOcrConfidence")) {
                    obj.optDouble("receiptOcrConfidence", Double.NaN)
                        .takeIf { it.isFinite() }
                        ?.toFloat()
                        ?.coerceIn(0f, 1f)
                } else {
                    null
                }

                expensesList.add(
                    ExpenseEntity(
                        id = obj.optLong("id", 0L),
                        merchant = obj.optString("merchant", "").trim(),
                        amount = amount,
                        currency = sanitizeCurrency(obj.optString("currency", "USD")),
                        category = obj.optString("category", "OTHER"),
                        date = obj.optLong("date", now),
                        notes = obj.optString("notes", ""),
                        reportId = rawReportId?.takeIf { it in validReportIds },
                        tripId = rawTripId?.takeIf { it in validTripIds },
                        isReimbursable = obj.optBoolean("isReimbursable", true),
                        isBusiness = obj.optBoolean("isBusiness", true),
                        paymentMethod = obj.optString("paymentMethod", "PERSONAL_CASH"),
                        receiptUri = restoredReceiptUri,
                        receiptOcrConfidence = rawConfidence,
                        isFlagged = obj.optBoolean("isFlagged", false),
                        flagReason = obj.optString("flagReason", "")
                    )
                )
            }

            return ParsedBackup(tripsList, reportsList, expensesList)
        }

        /**
         * Validates that a restored receipt URI uses the `file://` scheme, contains no `..`
         * traversal segments, and—when [allowedReceiptsDir] is provided—resolves canonically inside
         * `filesDir/receipts/`.
         *
         * Prevents malicious backup files from referencing arbitrary internal app files (e.g.
         * databases or shared preferences) as receipt attachments.
         *
         * @param uriString Candidate receipt URI string from the backup JSON.
         * @param allowedReceiptsDir Canonical `filesDir/receipts/` directory, or `null` in context-free unit tests.
         * @return `true` if [uriString] is safe to restore, or `false` otherwise.
         */
        internal fun isSafeReceiptUri(uriString: String, allowedReceiptsDir: File?): Boolean {
            if (!uriString.startsWith("file://")) return false
            val rawPath = uriString.removePrefix("file://")
            if (rawPath.isBlank() || rawPath.contains("..")) return false
            if (allowedReceiptsDir == null) return true
            return try {
                val targetCanonical = File(rawPath).canonicalFile
                val baseCanonical = allowedReceiptsDir.canonicalFile
                val basePath = baseCanonical.path.let {
                    if (it.endsWith(File.separator)) it else it + File.separator
                }
                targetCanonical.path.startsWith(basePath)
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Normalizes [code] to a valid 3-letter uppercase ASCII currency code, falling back to `"USD"`.
         *
         * @param code Raw currency string from backup JSON.
         * @return Validated 3-letter uppercase currency code, or `"USD"`.
         */
        private fun sanitizeCurrency(code: String): String {
            return sanitizeCurrencyOrNull(code) ?: "USD"
        }

        /**
         * Normalizes [code] to a 3-letter uppercase ASCII currency code if valid.
         *
         * @param code Raw currency string from backup JSON.
         * @return Uppercase 3-letter ASCII code, or `null` if invalid.
         */
        private fun sanitizeCurrencyOrNull(code: String): String? {
            val cleaned = code.trim().uppercase()
            return if (cleaned.length == 3 && cleaned.all { it in 'A'..'Z' }) cleaned else null
        }
    }
}
