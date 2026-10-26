package com.spentflow.tracker.ui.screens.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.utils.CsvExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    private val reportRepository: ReportRepository,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private val sortModeState = MutableStateFlow(ReportSortMode.NEWEST)
    private val isCompactLayoutState = MutableStateFlow(false)

    val uiState: StateFlow<ReportListUiState> = combine(
        reportRepository.allReports,
        sortModeState,
        isCompactLayoutState,
        ReportSettingsStore.settingsFlow
    ) { reports, sortMode, isCompact, layoutSettings ->
        val sorted = when (sortMode) {
            ReportSortMode.NEWEST -> reports.sortedByDescending { it.createdAt }
            ReportSortMode.HIGHEST_AMOUNT -> reports.sortedByDescending { it.totalAmount }
            ReportSortMode.MOST_EXPENSES -> reports.sortedByDescending { it.expenseCount }
        }
        ReportListUiState(
            reports = reports,
            filteredReports = sorted,
            sortMode = sortMode,
            isCompactLayout = isCompact,
            reportLayoutSettings = layoutSettings
        )
    }.stateIn(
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

    fun updateReportLayoutSettings(context: Context, updated: ReportLayoutSettings) {
        ReportSettingsStore.save(context, updated)
    }

    fun createReport(title: String, description: String, currency: String, initialExpenseIds: List<Long>, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = reportRepository.createReport(title, description, currency, initialExpenseIds)
            onCreated(id)
        }
    }

    fun deleteReport(reportId: Long) {
        viewModelScope.launch {
            reportRepository.deleteReport(reportId)
        }
    }

    fun exportReportToCsv(context: Context, report: Report): File? {
        return CsvExporter.exportAndShareReportCsv(context, report, report.expenses)
    }
}
