package com.spentflow.tracker.data.repository

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.utils.ReceiptImageStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repository coordinating expense persistence, domain mapping, receipt image file cleanup,
 * and the user's persisted home currency preference.
 *
 * @param database Shared [AppDatabase] instance used for multi-statement transactions.
 * @param expenseDao Room DAO backing `expenses` table operations.
 * @param context Android [Context] whose application context is used for `SharedPreferences`
 *   and receipt file management.
 */
class ExpenseRepository(
    private val database: AppDatabase,
    private val expenseDao: ExpenseDao,
    context: Context
) {
    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences("spentflow_prefs", Context.MODE_PRIVATE)
    }

    private val _homeCurrencyFlow = MutableStateFlow("USD")

    /** Reactive [StateFlow] emitting the user's current ISO 4217 home currency code. */
    val homeCurrencyFlow: StateFlow<String> = _homeCurrencyFlow.asStateFlow()

    /**
     * Loads the persisted home currency code from private `SharedPreferences` into [homeCurrencyFlow].
     *
     * Falls back to `"USD"` if the stored value is missing or not present in [CurrencyData].
     */
    fun hydratePreferences() {
        val stored = prefs.getString("home_currency", "USD")?.trim()?.uppercase()
        _homeCurrencyFlow.value = if (!stored.isNullOrBlank() && CurrencyData.findCurrency(stored) != null) {
            stored
        } else {
            "USD"
        }
    }

    /**
     * The user's active ISO 4217 3-letter home currency code.
     *
     * Setting this property trims and uppercases the input, validates that it consists of
     * exactly three ASCII letters, persists it to `SharedPreferences`, and updates [homeCurrencyFlow].
     *
     * @throws IllegalArgumentException If the assigned value is not a valid 3-letter ISO currency code.
     */
    var homeCurrency: String
        get() = _homeCurrencyFlow.value
        set(value) {
            val normalized = value.trim().uppercase()
            require(normalized.length == 3 && normalized.all { it in 'A'..'Z' }) {
                "Invalid ISO currency code: $value"
            }
            prefs.edit { putString("home_currency", normalized) }
            _homeCurrencyFlow.value = normalized
        }

    /**
     * Reactive stream of all persisted [Expense] records ordered by date descending.
     *
     * Mapped off the main thread on [Dispatchers.Default] and deduplicated via [distinctUntilChanged].
     */
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
        .map { list -> list.map { Expense.fromEntity(it) } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    /**
     * Reactive stream of [Expense] records not assigned to any report (`reportId == null`),
     * ordered by date descending.
     */
    val unassignedExpenses: Flow<List<Expense>> = expenseDao.getUnreportedExpenses()
        .map { list -> list.map { Expense.fromEntity(it) } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    /**
     * Fetches a single [Expense] by its unique identifier.
     *
     * @param id Primary key of the expense.
     * @return The matching [Expense], or `null` if not found.
     */
    suspend fun getExpenseById(id: Long): Expense? {
        return expenseDao.getExpenseById(id)?.let { Expense.fromEntity(it) }
    }

    /**
     * Observes all expenses belonging to a specific report, ordered by date descending.
     *
     * @param reportId Identifier of the parent report.
     * @return A deduplicated [Flow] of [Expense] items mapped on [Dispatchers.Default].
     */
    fun getExpensesForReport(reportId: Long): Flow<List<Expense>> {
        return expenseDao.getExpensesForReport(reportId)
            .map { list -> list.map { Expense.fromEntity(it) } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    /**
     * Retrieves a one-shot snapshot of all expenses belonging to a specific report.
     *
     * @param reportId Identifier of the parent report.
     * @return List of [Expense] domain objects linked to [reportId].
     */
    suspend fun getExpensesForReportSync(reportId: Long): List<Expense> {
        return expenseDao.getExpensesForReportSync(reportId).map { Expense.fromEntity(it) }
    }

    /**
     * Validates and inserts (or upserts) a single [Expense].
     *
     * @param expense The [Expense] to persist.
     * @return The newly generated row ID, or `-1L` if an existing row was updated.
     * @throws IllegalArgumentException If the merchant is blank, the amount is non-positive or
     *   non-finite, or the currency code is not a 3-letter ISO code.
     */
    suspend fun insertExpense(expense: Expense): Long {
        validateExpense(expense)
        return expenseDao.insertExpense(expense.toEntity())
    }

    /**
     * Validates every item in [expenses] and batch-upserts them into the database.
     *
     * @param expenses List of [Expense] models to persist.
     * @throws IllegalArgumentException If any expense fails validation.
     */
    suspend fun insertExpenses(expenses: List<Expense>) {
        expenses.forEach { validateExpense(it) }
        expenseDao.insertExpenses(expenses.map { it.toEntity() })
    }

    /**
     * Validates and updates an existing [Expense], deleting any previously attached receipt image
     * files that are no longer referenced by the updated record.
     *
     * @param expense The updated [Expense] model.
     * @throws IllegalArgumentException If [expense] fails validation.
     */
    suspend fun updateExpense(expense: Expense) {
        validateExpense(expense)
        val previous = expenseDao.getExpenseById(expense.id)?.let { Expense.fromEntity(it) }
        expenseDao.updateExpense(expense.toEntity())
        if (previous != null) {
            val removedUris = previous.receiptUris.filterNot { it in expense.receiptUris }
            if (removedUris.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    ReceiptImageStorage.deleteReceiptFiles(appContext, removedUris)
                }
            }
        }
    }

    /**
     * Deletes an [Expense] record and removes any associated local receipt image files on [Dispatchers.IO].
     *
     * @param expense The [Expense] to delete.
     */
    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense.toEntity())
        if (expense.receiptUris.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                ReceiptImageStorage.deleteReceiptFiles(appContext, expense.receiptUris)
            }
        }
    }

    /**
     * Deletes an expense by its primary key and removes any associated local receipt image files
     * on [Dispatchers.IO].
     *
     * @param id Unique identifier of the expense to delete.
     */
    suspend fun deleteExpenseById(id: Long) {
        val existing = expenseDao.getExpenseById(id)?.let { Expense.fromEntity(it) }
        expenseDao.deleteExpenseById(id)
        if (existing != null && existing.receiptUris.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                ReceiptImageStorage.deleteReceiptFiles(appContext, existing.receiptUris)
            }
        }
    }

    /**
     * Assigns (or unassigns) a batch of expenses to a report within a single database transaction.
     *
     * Chunks [expenseIds] into batches of 500 to stay safely below SQLite's bind-parameter
     * limit. No-ops immediately if [expenseIds] is empty.
     *
     * @param expenseIds Primary keys of the expenses to update.
     * @param reportId Target report ID, or `null` to detach the expenses from any report.
     */
    suspend fun assignExpensesToReport(expenseIds: List<Long>, reportId: Long?) {
        if (expenseIds.isEmpty()) return
        database.withTransaction {
            expenseIds.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                expenseDao.assignExpensesToReport(chunk, reportId)
            }
        }
    }

    /**
     * Permanently clears all database tables (`expenses`, `reports`, and `trips`) in a single
     * transaction and deletes all stored receipt files and temporary camera captures on [Dispatchers.IO].
     */
    suspend fun clearAllData() {
        database.withTransaction {
            database.expenseDao().deleteAll()
            database.reportDao().deleteAll()
            database.tripDao().deleteAll()
        }
        withContext(Dispatchers.IO) {
            ReceiptImageStorage.clearAllReceipts(appContext)
            ReceiptImageStorage.cleanupTempCameraCaptures(appContext)
        }
    }

    private fun validateExpense(expense: Expense) {
        require(expense.merchant.isNotBlank()) { "Merchant name cannot be blank" }
        require(expense.amount.isFinite() && expense.amount > 0.0) { "Amount must be a finite positive number" }
        val normalizedCurrency = expense.currency.trim().uppercase()
        require(normalizedCurrency.length == 3 && normalizedCurrency.all { it in 'A'..'Z' }) {
            "Invalid currency code: ${expense.currency}"
        }
    }

    companion object {
        private const val SQLITE_BIND_CHUNK_SIZE = 500
    }
}
