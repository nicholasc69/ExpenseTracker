package com.spentflow.tracker.ui.screens.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.utils.CsvExporter
import com.spentflow.tracker.utils.ExchangeRateApi
import com.spentflow.tracker.utils.PdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class ReportSortMode(val label: String) {
    NEWEST("Newest First"),
    HIGHEST_AMOUNT("Highest Total"),
    MOST_EXPENSES("Most Expenses")
}

data class ReportListUiState(
    val reports: List<Report> = emptyList(),
    val filteredReports: List<Report> = emptyList(),
    val sortMode: ReportSortMode = ReportSortMode.NEWEST,
    val isCompactLayout: Boolean = false,
    val reportLayoutSettings: ReportLayoutSettings = ReportLayoutSettings(),
    val isLoading: Boolean = false
)

class ReportViewModel(
    appContext: Context,
    private val reportRepository: ReportRepository
) : ViewModel() {

    private val context = appContext.applicationContext
    private val sortModeState = MutableStateFlow(ReportSortMode.NEWEST)
    private val isCompactLayoutState = MutableStateFlow(false)

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    val uiState: StateFlow<ReportListUiState> = combine(
        reportRepository.allReports,
        sortModeState,
        isCompactLayoutState,
        ReportSettingsStore.settingsFlow,
        ExchangeRateApi.rateSyncSignal
    ) { reports, sortMode, isCompact, layoutSettings, _ ->
        val sorted = when (sortMode) {
            ReportSortMode.NEWEST -> reports.sortedByDescending { it.createdAt }
            ReportSortMode.HIGHEST_AMOUNT -> reports
                .map { it to it.totalAmount }
                .sortedByDescending { it.second }
                .map { it.first }
            ReportSortMode.MOST_EXPENSES -> reports.sortedByDescending { it.expenseCount }
        }
        ReportListUiState(
            reports = reports,
            filteredReports = sorted,
            sortMode = sortMode,
            isCompactLayout = isCompact,
            reportLayoutSettings = layoutSettings,
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ReportListUiState(isLoading = true)
        )

    fun setSortMode(sortMode: ReportSortMode) {
        sortModeState.value = sortMode
    }

    fun toggleCompactLayout() {
        isCompactLayoutState.value = !isCompactLayoutState.value
    }

    fun updateReportLayoutSettings(updated: ReportLayoutSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            ReportSettingsStore.save(context, updated)
        }
    }

    fun createReport(
        title: String,
        description: String,
        currency: String,
        initialExpenseIds: List<Long>,
        tripId: Long? = null,
        onCreated: (Long?) -> Unit
    ) {
        viewModelScope.launch {
            val id = runCatching {
                reportRepository.createReport(
                    title = title,
                    description = description,
                    currency = currency,
                    initialExpenseIds = initialExpenseIds,
                    tripId = tripId
                )
            }.getOrNull()
            onCreated(id)
        }
    }

    fun deleteReport(reportId: Long) {
        viewModelScope.launch {
            reportRepository.deleteReport(reportId)
        }
    }

    fun exportReportToCsv(report: Report, onResult: (File?) -> Unit) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = CsvExporter.exportReportCsv(context, report, report.expenses)
                onResult(file)
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportReportToPdf(
        report: Report,
        layoutOverride: ReportLayoutSettings? = null,
        onResult: (File?) -> Unit
    ) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = PdfExporter.generatePdfReport(context, report, report.expenses, layoutOverride)
                onResult(file)
            } finally {
                _isExporting.value = false
            }
        }
    }
}
