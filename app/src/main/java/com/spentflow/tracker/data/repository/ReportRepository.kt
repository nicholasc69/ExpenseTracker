package com.spentflow.tracker.data.repository

import androidx.room.withTransaction
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.local.dao.ReportDao
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.model.ReportStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

class ReportRepository(
    private val database: AppDatabase,
    private val reportDao: ReportDao,
    private val expenseDao: ExpenseDao
) {

    val allReports: Flow<List<Report>> = reportDao.getAllReports()
        .combine(expenseDao.getAllExpenses()) { reports, expenses ->
            val expensesByReportId = expenses
                .asSequence()
                .filter { it.reportId != null }
                .groupBy { it.reportId }
                .mapValues { (_, list) -> list.map { Expense.fromEntity(it) } }

            reports.map { entity ->
                Report.fromEntity(entity, expensesByReportId[entity.id].orEmpty())
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    suspend fun getReportById(id: Long): Report? {
        return database.withTransaction {
            val entity = reportDao.getReportById(id) ?: return@withTransaction null
            val expenses = expenseDao.getExpensesForReportSync(id).map { Expense.fromEntity(it) }
            Report.fromEntity(entity, expenses)
        }
    }

    fun getReportByIdFlow(id: Long): Flow<Report?> {
        return reportDao.getReportByIdFlow(id)
            .combine(expenseDao.getExpensesForReport(id)) { entity, expenses ->
                entity?.let { Report.fromEntity(it, expenses.map { e -> Expense.fromEntity(e) }) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    suspend fun createReport(
        title: String,
        description: String,
        currency: String = "USD",
        initialExpenseIds: List<Long> = emptyList(),
        submitterName: String? = null,
        tripId: Long? = null
    ): Long {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Report title cannot be blank" }
        val normalizedCurrency = currency.trim().uppercase()
        require(normalizedCurrency.length == 3 && normalizedCurrency.all { it in 'A'..'Z' }) {
            "Invalid currency code: $currency"
        }

        val defaultSubmitter = submitterName?.trim()?.takeIf { it.isNotEmpty() }
            ?: ReportSettingsStore.settingsFlow.value.submitterName

        return database.withTransaction {
            val reportId = reportDao.insertReport(
                Report(
                    title = trimmedTitle,
                    description = description.trim(),
                    currency = normalizedCurrency,
                    submitterName = defaultSubmitter,
                    status = ReportStatus.SAVED,
                    tripId = tripId,
                    createdAt = System.currentTimeMillis()
                ).toEntity()
            )

            if (initialExpenseIds.isNotEmpty()) {
                initialExpenseIds.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                    expenseDao.assignExpensesToReport(chunk, reportId)
                }
            }
            reportId
        }
    }

    suspend fun updateReport(report: Report) {
        require(report.title.isNotBlank()) { "Report title cannot be blank" }
        reportDao.updateReport(report.toEntity())
    }

    suspend fun deleteReport(reportId: Long) {
        database.withTransaction {
            expenseDao.unassignExpensesFromReport(reportId)
            reportDao.deleteReportById(reportId)
        }
    }

    suspend fun clearAllData() {
        reportDao.deleteAll()
    }

    companion object {
        private const val SQLITE_BIND_CHUNK_SIZE = 500
    }
}
