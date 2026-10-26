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
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.utils.AppIconManager
import com.spentflow.tracker.utils.AppIconVariant
import com.spentflow.tracker.utils.BackupManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository,
    private val tripRepository: TripRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    val homeCurrency = expenseRepository.homeCurrencyFlow
    val reportLayoutSettings = ReportSettingsStore.settingsFlow

    private val _currentAppIcon = MutableStateFlow(AppIconVariant.FLOW_RECEIPT)
    val currentAppIcon: StateFlow<AppIconVariant> = _currentAppIcon.asStateFlow()

    fun loadAppIcon(context: Context) {
        _currentAppIcon.value = AppIconManager.getCurrentIcon(context)
    }

    fun setAppIcon(context: Context, variant: AppIconVariant) {
        AppIconManager.setIcon(context, variant)
        _currentAppIcon.value = variant
    }

    fun setHomeCurrency(currencyCode: String) {
        expenseRepository.homeCurrency = currencyCode
    }

    fun updateReportLayoutSettings(context: Context, updated: ReportLayoutSettings) {
        ReportSettingsStore.save(context, updated)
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
