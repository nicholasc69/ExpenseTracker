package com.spentflow.tracker

import android.app.Application
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.BackupManager
import com.spentflow.tracker.utils.ExchangeRateApi
import com.spentflow.tracker.utils.ReceiptImageStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExpenseTrackerApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AppDatabase.getDatabase(this) }
    val expenseRepository by lazy { ExpenseRepository(database, database.expenseDao(), this) }
    val reportRepository by lazy { ReportRepository(database, database.reportDao(), database.expenseDao()) }
    val tripRepository by lazy { TripRepository(database, database.tripDao(), database.expenseDao(), database.reportDao()) }
    val backupManager by lazy { BackupManager(database, this) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            ReportSettingsStore.load(this@ExpenseTrackerApp)
            expenseRepository.hydratePreferences()
            ExchangeRateApi.hydrateFromPrefs(this@ExpenseTrackerApp)
            ReceiptImageStorage.cleanupTempCameraCaptures(this@ExpenseTrackerApp)
            ReceiptImageStorage.cleanupStaleExports(this@ExpenseTrackerApp)
        }
    }
}
