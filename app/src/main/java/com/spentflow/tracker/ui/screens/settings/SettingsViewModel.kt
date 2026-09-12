package com.spentflow.tracker.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import kotlinx.coroutines.launch

import android.content.Context
import com.spentflow.tracker.utils.ExchangeRateApi

import android.net.Uri
import com.spentflow.tracker.utils.BackupManager

class SettingsViewModel(
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository,
    private val tripRepository: TripRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    val homeCurrency = expenseRepository.homeCurrencyFlow

    fun setHomeCurrency(currencyCode: String) {
        expenseRepository.homeCurrency = currencyCode
    }

    fun refreshExchangeRates(context: Context, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val success = ExchangeRateApi.fetchAndCacheLatestRates(context)
            onComplete(success)
        }
    }

    fun exportBackup(context: Context, uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = backupManager.exportBackupToUri(context, uri)
            onResult(success)
        }
    }

    fun restoreBackup(context: Context, uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = backupManager.restoreBackupFromUri(context, uri)
            onResult(success)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            expenseRepository.clearAllData()
            reportRepository.clearAllData()
            tripRepository.clearAllData()
        }
    }
}
