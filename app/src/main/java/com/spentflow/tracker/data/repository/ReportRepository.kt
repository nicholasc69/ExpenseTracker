package com.spentflow.tracker.data.repository

import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.local.dao.ReportDao
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class ReportRepository(
    private val reportDao: ReportDao,
    private val expenseDao: ExpenseDao
) {

    val allReports: Flow<List<Report>> = reportDao.getAllReports().combine(expenseDao.getAllExpenses()) { reports, expenses ->
        reports.map { entity ->
            val reportExpenses = expenses.filter { it.reportId == entity.id }.map { Expense.fromEntity(it) }
            Report.fromEntity(entity, reportExpenses)
        }
    }

    suspend fun getReportById(id: Long): Report? {
        val entity = reportDao.getReportById(id) ?: return null
        val expenses = expenseDao.getExpensesForReportSync(id).map { Expense.fromEntity(it) }
        return Report.fromEntity(entity, expenses)
    }

    fun getReportByIdFlow(id: Long): Flow<Report?> {
        return allReports.map { reports -> reports.find { it.id == id } }
    }

    suspend fun createReport(
        title: String,
        description: String,
        currency: String = "USD",
        initialExpenseIds: List<Long> = emptyList(),
        submitterName: String? = null
    ): Long {
        val defaultSubmitter = submitterName?.takeIf { it.isNotBlank() }
            ?: com.spentflow.tracker.data.model.ReportSettingsStore.settingsFlow.value.submitterName
        val reportId = reportDao.insertReport(
            Report(
                title = title,
                description = description,
                currency = currency,
                submitterName = defaultSubmitter,
                status = ReportStatus.SAVED,
                createdAt = System.currentTimeMillis()
            ).toEntity()
        )

        if (initialExpenseIds.isNotEmpty()) {
            expenseDao.assignExpensesToReport(initialExpenseIds, reportId)
        }
        return reportId
    }

    suspend fun updateReport(report: Report) {
        reportDao.updateReport(report.toEntity())
    }

    suspend fun deleteReport(reportId: Long) {
        expenseDao.assignExpensesToReport(
            expenseDao.getExpensesForReportSync(reportId).map { it.id },
            null
        )
        val entity = reportDao.getReportById(reportId)
        if (entity != null) {
            reportDao.deleteReport(entity)
        }
    }

    suspend fun clearAllData() {
        reportDao.deleteAll()
    }
}
