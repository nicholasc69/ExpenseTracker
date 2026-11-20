package com.spentflow.tracker.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.utils.AppIconManager
import com.spentflow.tracker.utils.AppIconVariant
import com.spentflow.tracker.utils.BackupManager
import com.spentflow.tracker.utils.ExchangeRateApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    appContext: Context,
    private val expenseRepository: ExpenseRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    private val context = appContext.applicationContext

    val homeCurrency: StateFlow<String> = expenseRepository.homeCurrencyFlow
    val reportLayoutSettings: StateFlow<ReportLayoutSettings> = ReportSettingsStore.settingsFlow
    val lastRateUpdateTimestamp: StateFlow<Long> = ExchangeRateApi.lastUpdateTimestamp

    private val _currentAppIcon = MutableStateFlow(AppIconVariant.FLOW_RECEIPT)
    val currentAppIcon: StateFlow<AppIconVariant> = _currentAppIcon.asStateFlow()

    private val _isSyncingRates = MutableStateFlow(false)
    val isSyncingRates: StateFlow<Boolean> = _isSyncingRates.asStateFlow()

    private val _isBackupProcessing = MutableStateFlow(false)
    val isBackupProcessing: StateFlow<Boolean> = _isBackupProcessing.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            _currentAppIcon.value = AppIconManager.getCurrentIconAsync(context)
        }
    }

    fun setAppIcon(variant: AppIconVariant) {
        if (_currentAppIcon.value == variant) return
        viewModelScope.launch {
            val changed = AppIconManager.setIconAsync(context, variant)
            if (changed) {
                _currentAppIcon.value = variant
                _messages.tryEmit("Icon changed to ${variant.label}")
            } else {
                _messages.tryEmit("Unable to change launcher icon")
            }
        }
    }

    fun setHomeCurrency(currencyCode: String) {
        runCatching {
            expenseRepository.homeCurrency = currencyCode
        }
    }

    fun updateReportLayoutSettings(updated: ReportLayoutSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            ReportSettingsStore.save(context, updated)
        }
    }

    fun refreshExchangeRates() {
        if (_isSyncingRates.value) return
        viewModelScope.launch {
            _isSyncingRates.value = true
            try {
                val success = ExchangeRateApi.fetchAndCacheLatestRates(context)
                _messages.tryEmit(if (success) "Live rates updated!" else "Failed to update exchange rates")
            } finally {
                _isSyncingRates.value = false
            }
        }
    }

    fun exportBackup(uri: Uri, passphrase: String? = null) {
        if (_isBackupProcessing.value) return
        viewModelScope.launch {
            _isBackupProcessing.value = true
            try {
                val success = backupManager.exportBackupToUri(context, uri, passphrase)
                val label = if (!passphrase.isNullOrEmpty()) "Encrypted backup exported!" else "Backup exported!"
                _messages.tryEmit(if (success) label else "Failed to export backup")
            } finally {
                _isBackupProcessing.value = false
            }
        }
    }

    suspend fun isBackupEncrypted(uri: Uri): Boolean {
        return backupManager.peekIsEncrypted(context, uri)
    }

    fun restoreBackup(uri: Uri, passphrase: String? = null) {
        if (_isBackupProcessing.value) return
        viewModelScope.launch {
            _isBackupProcessing.value = true
            try {
                val success = backupManager.restoreBackupFromUri(context, uri, passphrase)
                _messages.tryEmit(
                    if (success) "Database successfully restored from backup!"
                    else "Failed to restore backup (invalid file or incorrect passphrase)"
                )
            } finally {
                _isBackupProcessing.value = false
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            expenseRepository.clearAllData()
            _messages.tryEmit("All database records and stored receipts cleared")
        }
    }
}
