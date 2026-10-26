package com.spentflow.tracker

import android.app.Application
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.BackupManager

class ExpenseTrackerApp : Application() {

    val database by lazy { AppDatabase.getDatabase(this) }
    val expenseRepository by lazy { ExpenseRepository(database.expenseDao(), this) }
    val reportRepository by lazy { ReportRepository(database.reportDao(), database.expenseDao()) }
    val tripRepository by lazy { TripRepository(database.tripDao(), database.expenseDao()) }
    val backupManager by lazy { BackupManager(database) }

    override fun onCreate() {
        super.onCreate()
        ReportSettingsStore.load(this)
    }
}
