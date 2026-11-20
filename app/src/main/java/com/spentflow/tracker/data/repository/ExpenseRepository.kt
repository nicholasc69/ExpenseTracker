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
    val homeCurrencyFlow: StateFlow<String> = _homeCurrencyFlow.asStateFlow()

    fun hydratePreferences() {
        val stored = prefs.getString("home_currency", "USD")?.trim()?.uppercase()
        _homeCurrencyFlow.value = if (!stored.isNullOrBlank() && CurrencyData.findCurrency(stored) != null) {
            stored
        } else {
            "USD"
        }
    }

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

    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
        .map { list -> list.map { Expense.fromEntity(it) } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val unassignedExpenses: Flow<List<Expense>> = expenseDao.getUnreportedExpenses()
        .map { list -> list.map { Expense.fromEntity(it) } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    suspend fun getExpenseById(id: Long): Expense? {
        return expenseDao.getExpenseById(id)?.let { Expense.fromEntity(it) }
    }

    fun getExpensesForReport(reportId: Long): Flow<List<Expense>> {
        return expenseDao.getExpensesForReport(reportId)
            .map { list -> list.map { Expense.fromEntity(it) } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    suspend fun getExpensesForReportSync(reportId: Long): List<Expense> {
        return expenseDao.getExpensesForReportSync(reportId).map { Expense.fromEntity(it) }
    }

    suspend fun insertExpense(expense: Expense): Long {
        validateExpense(expense)
        return expenseDao.insertExpense(expense.toEntity())
    }

    suspend fun insertExpenses(expenses: List<Expense>) {
        expenses.forEach { validateExpense(it) }
        expenseDao.insertExpenses(expenses.map { it.toEntity() })
    }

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

    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense.toEntity())
        if (expense.receiptUris.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                ReceiptImageStorage.deleteReceiptFiles(appContext, expense.receiptUris)
            }
        }
    }

    suspend fun deleteExpenseById(id: Long) {
        val existing = expenseDao.getExpenseById(id)?.let { Expense.fromEntity(it) }
        expenseDao.deleteExpenseById(id)
        if (existing != null && existing.receiptUris.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                ReceiptImageStorage.deleteReceiptFiles(appContext, existing.receiptUris)
            }
        }
    }

    suspend fun assignExpensesToReport(expenseIds: List<Long>, reportId: Long?) {
        if (expenseIds.isEmpty()) return
        database.withTransaction {
            expenseIds.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                expenseDao.assignExpensesToReport(chunk, reportId)
            }
        }
    }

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
