package com.spentflow.tracker

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.BackupManager
import com.spentflow.tracker.utils.EncryptedReceiptFetcher
import com.spentflow.tracker.utils.ExchangeRateApi
import com.spentflow.tracker.utils.ReceiptImageStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Custom [Application] entry point for SpentFlow.
 *
 * Acts as the application-scoped dependency container providing lazily initialized
 * singletons for the SQLCipher-encrypted Room database, domain repositories, backup management,
 * and Coil's [ImageLoader] (configured with [EncryptedReceiptFetcher] for in-memory decryption
 * of encrypted receipt photos). On startup, triggers asynchronous hydration of persisted
 * preferences, in-place encryption of any legacy plaintext receipt photos, and cleanup of
 * temporary camera captures and stale export files.
 */
class ExpenseTrackerApp : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Singleton Room [AppDatabase] instance shared across the application. */
    val database by lazy { AppDatabase.getDatabase(this) }

    /** Repository managing expense records, receipt file lifecycle, and home currency settings. */
    val expenseRepository by lazy { ExpenseRepository(database, database.expenseDao(), this) }

    /** Repository managing expense reports and their linked expenses. */
    val reportRepository by lazy { ReportRepository(database, database.reportDao(), database.expenseDao()) }

    /** Repository managing business trips and their associated expenses and reports. */
    val tripRepository by lazy { TripRepository(database, database.tripDao(), database.expenseDao(), database.reportDao()) }

    /** Manager responsible for exporting and restoring full application backups. */
    val backupManager by lazy { BackupManager(database, this) }

    /**
     * Provides the process-wide Coil [ImageLoader] configured with [EncryptedReceiptFetcher.FileFactory]
     * (primary, handling `file://` URIs mapped to `File` by Coil's `FileUriMapper`) and
     * [EncryptedReceiptFetcher.UriFactory] (defensive fallback) so encrypted receipt images in
     * `filesDir/receipts/` decrypt strictly in memory.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(EncryptedReceiptFetcher.FileFactory(this@ExpenseTrackerApp))
                add(EncryptedReceiptFetcher.UriFactory(this@ExpenseTrackerApp))
            }
            .build()
    }

    /**
     * Initializes application-level state upon process creation.
     *
     * Launches a background coroutine on [Dispatchers.IO] to hydrate report layout settings,
     * expense preferences, and cached exchange rates, encrypt any legacy plaintext receipt
     * photos in place, and purge temporary camera files and stale export artifacts.
     */
    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            ReportSettingsStore.load(this@ExpenseTrackerApp)
            expenseRepository.hydratePreferences()
            ExchangeRateApi.hydrateFromPrefs(this@ExpenseTrackerApp)
            ReceiptImageStorage.migrateLegacyPlaintextReceipts(this@ExpenseTrackerApp)
            ReceiptImageStorage.cleanupTempCameraCaptures(this@ExpenseTrackerApp)
            ReceiptImageStorage.cleanupStaleExports(this@ExpenseTrackerApp)
        }
    }
}
