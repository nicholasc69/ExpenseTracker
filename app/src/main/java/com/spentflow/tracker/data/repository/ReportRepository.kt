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

/**
 * Repository managing [Report] lifecycle operations and assembling reports with their linked [Expense] items.
 *
 * @param database Shared [AppDatabase] instance used for transactional reads and writes.
 * @param reportDao Room DAO for the `reports` table.
 * @param expenseDao Room DAO for querying and reassigning linked expenses.
 */
class ReportRepository(
    private val database: AppDatabase,
    private val reportDao: ReportDao,
    private val expenseDao: ExpenseDao
) {

    /**
     * Reactive stream of all [Report] records, each populated with its assigned [Expense] list,
     * ordered by creation time descending.
     *
     * Combines report and expense tables on [Dispatchers.Default] and emits only on changes.
     */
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

    /**
     * Atomically loads a single [Report] together with its linked expenses inside a transaction.
     *
     * @param id Unique identifier of the report.
     * @return The hydrated [Report], or `null` if no report exists with [id].
     */
    suspend fun getReportById(id: Long): Report? {
        return database.withTransaction {
            val entity = reportDao.getReportById(id) ?: return@withTransaction null
            val expenses = expenseDao.getExpensesForReportSync(id).map { Expense.fromEntity(it) }
            Report.fromEntity(entity, expenses)
        }
    }

    /**
     * Observes a single [Report] and its assigned expenses as a reactive stream.
     *
     * @param id Unique identifier of the report to observe.
     * @return A deduplicated [Flow] emitting the hydrated [Report], or `null` when absent/deleted.
     */
    fun getReportByIdFlow(id: Long): Flow<Report?> {
        return reportDao.getReportByIdFlow(id)
            .combine(expenseDao.getExpensesForReport(id)) { entity, expenses ->
                entity?.let { Report.fromEntity(it, expenses.map { e -> Expense.fromEntity(e) }) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    /**
     * Creates a new saved [Report] and optionally assigns an initial set of expenses to it
     * within a single database transaction.
     *
     * If [submitterName] is `null` or blank, falls back to the default submitter configured in
     * [ReportSettingsStore.settingsFlow]. Large [initialExpenseIds] lists are chunked into batches
     * of 500 to stay within SQLite bind-parameter limits.
     *
     * @param title Non-blank title for the report.
     * @param description Optional description text (trimmed before persistence).
     * @param currency ISO 4217 3-letter reporting currency code (defaults to `"USD"`).
     * @param initialExpenseIds Optional list of existing expense IDs to attach immediately.
     * @param submitterName Optional override for the report's submitter name.
     * @param tripId Optional identifier of a parent [com.spentflow.tracker.data.model.Trip].
     * @return The newly inserted report's primary key ID.
     * @throws IllegalArgumentException If [title] is blank or [currency] is not a valid 3-letter ISO code.
     */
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

    /**
     * Validates and updates an existing [Report]'s metadata row.
     *
     * @param report Updated [Report] model.
     * @throws IllegalArgumentException If [Report.title] is blank.
     */
    suspend fun updateReport(report: Report) {
        require(report.title.isNotBlank()) { "Report title cannot be blank" }
        reportDao.updateReport(report.toEntity())
    }

    /**
     * Deletes a report by its ID inside a transaction after explicitly unassigning its linked expenses.
     *
     * @param reportId Unique identifier of the report to delete.
     */
    suspend fun deleteReport(reportId: Long) {
        database.withTransaction {
            expenseDao.unassignExpensesFromReport(reportId)
            reportDao.deleteReportById(reportId)
        }
    }

    /**
     * Permanently deletes all rows from the `reports` table.
     */
    suspend fun clearAllData() {
        reportDao.deleteAll()
    }

    companion object {
        private const val SQLITE_BIND_CHUNK_SIZE = 500
    }
}
