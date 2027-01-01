package com.spentflow.tracker.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.local.dao.ReportDao
import com.spentflow.tracker.data.local.dao.TripDao
import com.spentflow.tracker.data.local.entity.ExpenseEntity
import com.spentflow.tracker.data.local.entity.ReportEntity
import com.spentflow.tracker.data.local.entity.TripEntity
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

/**
 * Room persistence database for SpentFlow (schema version 4).
 *
 * Stores local records for [ExpenseEntity], [ReportEntity], and [TripEntity] in the
 * `spentflow_tracker.db` SQLite file with schema export enabled. Access the singleton
 * instance via [AppDatabase.getDatabase].
 */
@Database(
    entities = [ExpenseEntity::class, ReportEntity::class, TripEntity::class],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    /**
     * Provides the Data Access Object for expense persistence operations.
     *
     * @return The [ExpenseDao] bound to this database.
     */
    abstract fun expenseDao(): ExpenseDao

    /**
     * Provides the Data Access Object for expense report persistence operations.
     *
     * @return The [ReportDao] bound to this database.
     */
    abstract fun reportDao(): ReportDao

    /**
     * Provides the Data Access Object for trip persistence operations.
     *
     * @return The [TripDao] bound to this database.
     */
    abstract fun tripDao(): TripDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DATABASE_NAME = "spentflow_tracker.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        @Volatile
        private var sqlCipherLoaded = false

        /**
         * Room migration upgrading the database schema from version 3 to version 4.
         *
         * Performs three schema updates:
         * 1. Adds the nullable `customExchangeRateHomeCurrency` column and a `startDate`
         *    index to the `trips` table.
         * 2. Rebuilds the `reports` table with a foreign key to `trips(id)` (`ON DELETE SET NULL`),
         *    normalizes legacy `DRAFT` statuses to `SAVED`, clears orphaned `tripId` references,
         *    and adds indices on `createdAt`, `(status, createdAt)`, and `tripId`.
         * 3. Rebuilds the `expenses` table with foreign keys to `reports(id)` and `trips(id)`
         *    (`ON DELETE SET NULL`), clears orphaned `reportId`/`tripId` references, and adds
         *    indices on `reportId`, `tripId`, `date`, `(reportId, date)`, `(tripId, date)`,
         *    `category`, and `isReimbursable`.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Add customExchangeRateHomeCurrency column and startDate index to trips
                db.execSQL("ALTER TABLE trips ADD COLUMN customExchangeRateHomeCurrency TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_trips_startDate ON trips(startDate)")

                // 2. Rebuild reports table with FK to trips(id) ON DELETE SET NULL and indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reports_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        submittedAt INTEGER,
                        approvedAt INTEGER,
                        currency TEXT NOT NULL,
                        submitterName TEXT NOT NULL,
                        approverComment TEXT NOT NULL,
                        tripId INTEGER,
                        FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO reports_new (
                        id, title, description, status, createdAt, submittedAt, approvedAt,
                        currency, submitterName, approverComment, tripId
                    )
                    SELECT
                        id, title, description,
                        CASE WHEN status = 'DRAFT' THEN 'SAVED' ELSE status END,
                        createdAt, submittedAt, approvedAt,
                        currency, submitterName, approverComment,
                        CASE WHEN tripId IN (SELECT id FROM trips) THEN tripId ELSE NULL END
                    FROM reports
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE reports")
                db.execSQL("ALTER TABLE reports_new RENAME TO reports")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reports_createdAt ON reports(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reports_status_createdAt ON reports(status, createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reports_tripId ON reports(tripId)")

                // 3. Rebuild expenses table with FKs to both reports(id) and trips(id) + indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        merchant TEXT NOT NULL,
                        amount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        category TEXT NOT NULL,
                        date INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        reportId INTEGER,
                        tripId INTEGER,
                        isReimbursable INTEGER NOT NULL,
                        isBusiness INTEGER NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        receiptUri TEXT,
                        receiptOcrConfidence REAL,
                        isFlagged INTEGER NOT NULL,
                        flagReason TEXT NOT NULL,
                        FOREIGN KEY(reportId) REFERENCES reports(id) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO expenses_new (
                        id, merchant, amount, currency, category, date, notes,
                        reportId, tripId, isReimbursable, isBusiness, paymentMethod,
                        receiptUri, receiptOcrConfidence, isFlagged, flagReason
                    )
                    SELECT
                        id, merchant, amount, currency, category, date, notes,
                        CASE WHEN reportId IN (SELECT id FROM reports) THEN reportId ELSE NULL END,
                        CASE WHEN tripId IN (SELECT id FROM trips) THEN tripId ELSE NULL END,
                        isReimbursable, isBusiness, paymentMethod,
                        receiptUri, receiptOcrConfidence, isFlagged, flagReason
                    FROM expenses
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE expenses")
                db.execSQL("ALTER TABLE expenses_new RENAME TO expenses")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_reportId ON expenses(reportId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_tripId ON expenses(tripId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_date ON expenses(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_reportId_date ON expenses(reportId, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_tripId_date ON expenses(tripId, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_category ON expenses(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_isReimbursable ON expenses(isReimbursable)")
            }
        }

        /**
         * Returns the process-wide singleton [AppDatabase] instance, creating it lazily if needed.
         *
         * Encrypts the SQLite database at rest using SQLCipher (`net.zetetic:sqlcipher-android`)
         * with a 256-bit passphrase wrapped in Android Keystore via [DatabaseKeyManager]. Any
         * pre-existing plaintext `spentflow_tracker.db` on upgrading devices is migrated in-place
         * via `sqlcipher_export` (preserving `PRAGMA user_version`) before Room opens it.
         *
         * @param context Any Android [Context]; its application context is retained.
         * @return The initialized [AppDatabase] singleton.
         */
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    ensureSqlCipherLoaded()
                    val passphraseBytes = DatabaseKeyManager.getOrCreateDatabasePassphrase(appContext)
                    migrateLegacyPlaintextDatabaseIfNeeded(appContext, DATABASE_NAME, passphraseBytes)
                    val factory = SupportOpenHelperFactory(passphraseBytes)
                    Room.databaseBuilder(
                        appContext,
                        AppDatabase::class.java,
                        DATABASE_NAME
                    )
                        .openHelperFactory(factory)
                        .addMigrations(MIGRATION_3_4)
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }

        private fun ensureSqlCipherLoaded() {
            if (!sqlCipherLoaded) {
                System.loadLibrary("sqlcipher")
                sqlCipherLoaded = true
            }
        }

        /**
         * Detects an unencrypted legacy SQLite database file and converts it in-place into a
         * SQLCipher-encrypted database while preserving schema `user_version`.
         */
        private fun migrateLegacyPlaintextDatabaseIfNeeded(
            context: Context,
            dbName: String,
            passphraseBytes: ByteArray
        ) {
            val dbFile = context.getDatabasePath(dbName)
            if (!DatabaseKeyManager.isPlaintextSqliteFile(dbFile)) return

            val parentDir = dbFile.parentFile ?: return
            val tempEncryptedFile = File(parentDir, "$dbName.encrypting.tmp")
            if (tempEncryptedFile.exists()) {
                tempEncryptedFile.delete()
            }

            val passphraseStr = String(passphraseBytes, Charsets.UTF_8)
            var plaintextDb: SQLiteDatabase? = null
            try {
                plaintextDb = SQLiteDatabase.openDatabase(
                    dbFile.absolutePath,
                    ByteArray(0),
                    null,
                    SQLiteDatabase.OPEN_READWRITE,
                    null
                )
                val currentVersion = plaintextDb.version

                // Flush any pending WAL frames into the main DB file before exporting
                plaintextDb.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }

                plaintextDb.execSQL(
                    "ATTACH DATABASE ? AS encrypted KEY ?",
                    arrayOf<Any>(tempEncryptedFile.absolutePath, passphraseStr)
                )
                plaintextDb.rawQuery("SELECT sqlcipher_export('encrypted')", null).use { it.moveToFirst() }
                plaintextDb.execSQL("PRAGMA encrypted.user_version = $currentVersion")
                plaintextDb.execSQL("DETACH DATABASE encrypted")
                plaintextDb.close()
                plaintextDb = null

                check(tempEncryptedFile.isFile && tempEncryptedFile.length() > 0L) {
                    "Encrypted database export produced an empty file"
                }
                check(!DatabaseKeyManager.isPlaintextSqliteFile(tempEncryptedFile)) {
                    "Migrated database unexpectedly retained plaintext SQLite header"
                }

                // Verify the newly encrypted database opens cleanly with the target passphrase
                val verifyDb = SQLiteDatabase.openDatabase(
                    tempEncryptedFile.absolutePath,
                    passphraseBytes,
                    null,
                    SQLiteDatabase.OPEN_READONLY,
                    null
                )
                try {
                    check(verifyDb.version == currentVersion) {
                        "Migrated database user_version mismatch: expected $currentVersion, got ${verifyDb.version}"
                    }
                } finally {
                    verifyDb.close()
                }

                // Remove old plaintext DB and any stale journal/WAL sidecars, then swap in encrypted DB
                deleteSqliteSidecars(dbFile)
                check(dbFile.delete()) { "Failed to remove legacy plaintext database file" }
                if (!tempEncryptedFile.renameTo(dbFile)) {
                    tempEncryptedFile.copyTo(dbFile, overwrite = true)
                    tempEncryptedFile.delete()
                }
                deleteSqliteSidecars(tempEncryptedFile)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Failed to migrate plaintext database to SQLCipher: ${e.javaClass.simpleName}", e)
                }
                tempEncryptedFile.delete()
                deleteSqliteSidecars(tempEncryptedFile)
                throw IllegalStateException("Unable to encrypt existing local database", e)
            } finally {
                try {
                    plaintextDb?.close()
                } catch (_: Exception) {
                    // Ignore close error on cleanup
                }
            }
        }

        private fun deleteSqliteSidecars(baseFile: File) {
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                val sidecar = File("${baseFile.absolutePath}$suffix")
                if (sidecar.exists()) {
                    sidecar.delete()
                }
            }
        }
    }
}
