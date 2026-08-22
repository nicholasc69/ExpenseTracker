package com.spentflow.tracker.ui.screens.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.utils.CsvExporter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class ReportListUiState(
    val reports: List<Report> = emptyList(),
    val filteredReports: List<Report> = emptyList(),
    val isLoading: Boolean = false
)

class ReportViewModel(
    private val reportRepository: ReportRepository,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    val uiState: StateFlow<ReportListUiState> = reportRepository.allReports
        .map { reports ->
            ReportListUiState(
                reports = reports,
                filteredReports = reports
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ReportListUiState(isLoading = true)
        )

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
