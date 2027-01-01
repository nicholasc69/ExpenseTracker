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
import com.spentflow.tracker.utils.BackupCrypto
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

/**
 * ViewModel backing [SettingsScreen], coordinating app preferences, launcher icon switching,
 * exchange rate refreshes, encrypted/plain JSON database backups, and destructive data clearing.
 *
 * @param appContext Context from which the application context is retained for system and storage calls.
 * @param expenseRepository Repository managing home currency preference and full database wipe operations.
 * @param backupManager Manager responsible for inspecting, exporting, and restoring backup archives.
 */
class SettingsViewModel(
    appContext: Context,
    private val expenseRepository: ExpenseRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    private val context = appContext.applicationContext

    /** Current user-configured ISO 4217 home currency code. */
    val homeCurrency: StateFlow<String> = expenseRepository.homeCurrencyFlow

    /** Persisted PDF and report export layout settings. */
    val reportLayoutSettings: StateFlow<ReportLayoutSettings> = ReportSettingsStore.settingsFlow

    /** Epoch millisecond timestamp of the most recent successful exchange rate sync, or `0L` if never synced. */
    val lastRateUpdateTimestamp: StateFlow<Long> = ExchangeRateApi.lastUpdateTimestamp

    private val _currentAppIcon = MutableStateFlow(AppIconVariant.FLOW_RECEIPT)

    /** Currently active app launcher icon variant, loaded asynchronously on initialization. */
    val currentAppIcon: StateFlow<AppIconVariant> = _currentAppIcon.asStateFlow()

    private val _isSyncingRates = MutableStateFlow(false)

    /** Emits `true` while an exchange rate API refresh is in progress. */
    val isSyncingRates: StateFlow<Boolean> = _isSyncingRates.asStateFlow()

    private val _isBackupProcessing = MutableStateFlow(false)

    /** Emits `true` while a backup export or restore operation is in progress. */
    val isBackupProcessing: StateFlow<Boolean> = _isBackupProcessing.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** One-shot user-facing status messages intended for toast notifications. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            _currentAppIcon.value = AppIconManager.getCurrentIconAsync(context)
        }
    }

    /**
     * Switches the active launcher icon alias to [variant] if it differs from the current icon
     * and emits a status message via [messages].
     *
     * @param variant Desired [AppIconVariant] to enable.
     */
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

    /**
     * Updates the persisted default home currency code.
     *
     * @param currencyCode ISO 4217 currency code to store as the home currency.
     */
    fun setHomeCurrency(currencyCode: String) {
        try {
            expenseRepository.homeCurrency = currencyCode
        } catch (_: IllegalArgumentException) {
            _messages.tryEmit("Invalid currency code: $currencyCode")
        }
    }

    /**
     * Persists updated PDF and report layout preferences asynchronously on [Dispatchers.IO].
     *
     * @param updated New [ReportLayoutSettings] configuration to save.
     */
    fun updateReportLayoutSettings(updated: ReportLayoutSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            ReportSettingsStore.save(context, updated)
        }
    }

    /**
     * Fetches and caches the latest exchange rates from [ExchangeRateApi], emitting a status
     * message upon completion. Ignored if a sync is already running.
     */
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

    /**
     * Exports the local database to [uri], encrypted with [passphrase] (`AES-256-GCM`).
     *
     * Rejects passphrases shorter than [BackupCrypto.MIN_PASSPHRASE_LENGTH] and ignores the
     * request if another backup or restore job is already running.
     *
     * @param uri Destination document [Uri] created via Storage Access Framework.
     * @param passphrase Mandatory passphrase for AES-256-GCM encryption.
     */
    fun exportBackup(uri: Uri, passphrase: String) {
        if (_isBackupProcessing.value) return
        if (passphrase.length < BackupCrypto.MIN_PASSPHRASE_LENGTH) {
            _messages.tryEmit("Passphrase must be at least ${BackupCrypto.MIN_PASSPHRASE_LENGTH} characters")
            return
        }
        viewModelScope.launch {
            _isBackupProcessing.value = true
            try {
                val success = backupManager.exportBackupToUri(context, uri, passphrase)
                _messages.tryEmit(if (success) "Encrypted backup exported!" else "Failed to export encrypted backup")
            } finally {
                _isBackupProcessing.value = false
            }
        }
    }

    /**
     * Inspects the backup file at [uri] to determine whether it requires a decryption passphrase.
     *
     * @param uri Source document [Uri] selected by the user.
     * @return `true` if the backup payload is encrypted, `false` otherwise.
     */
    suspend fun isBackupEncrypted(uri: Uri): Boolean {
        return backupManager.peekIsEncrypted(context, uri)
    }

    /**
     * Restores the local database from the backup file at [uri], replacing existing records.
     *
     * Ignored if another backup or restore job is already running.
     *
     * @param uri Source backup document [Uri].
     * @param passphrase Optional decryption passphrase required when restoring an encrypted backup.
     */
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

    /**
     * Permanently deletes all stored expenses, reports, trips, and receipt files, then emits a
     * confirmation message via [messages].
     */
    fun clearAllData() {
        viewModelScope.launch {
            expenseRepository.clearAllData()
            _messages.tryEmit("All database records and stored receipts cleared")
        }
    }
}
