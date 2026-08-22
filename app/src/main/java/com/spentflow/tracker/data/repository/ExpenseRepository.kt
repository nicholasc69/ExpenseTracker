package com.spentflow.tracker.data.repository

import android.content.Context
import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.model.Expense
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    context: Context
) {
    private val prefs = context.getSharedPreferences("spentflow_prefs", Context.MODE_PRIVATE)

    private val _homeCurrencyFlow = MutableStateFlow(homeCurrency)
    val homeCurrencyFlow: StateFlow<String> = _homeCurrencyFlow.asStateFlow()

    var homeCurrency: String
        get() = prefs.getString("home_currency", "USD") ?: "USD"
        set(value) {
            prefs.edit().putString("home_currency", value).apply()
            _homeCurrencyFlow.value = value
        }

    var hasSeededData: Boolean
        get() = prefs.getBoolean("has_seeded_initial_data", false)
        set(value) = prefs.edit().putBoolean("has_seeded_initial_data", value).apply()

    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses().map { list ->
        list.map { Expense.fromEntity(it) }
    }

    val unassignedExpenses: Flow<List<Expense>> = expenseDao.getUnreportedExpenses().map { list ->
        list.map { Expense.fromEntity(it) }
    }

    suspend fun getExpenseById(id: Long): Expense? {
        return expenseDao.getExpenseById(id)?.let { Expense.fromEntity(it) }
    }

    fun getExpensesForReport(reportId: Long): Flow<List<Expense>> {
        return expenseDao.getExpensesForReport(reportId).map { list ->
            list.map { Expense.fromEntity(it) }
        }
    }

    suspend fun getExpensesForReportSync(reportId: Long): List<Expense> {
        return expenseDao.getExpensesForReportSync(reportId).map { Expense.fromEntity(it) }
    }

    suspend fun insertExpense(expense: Expense): Long {
        return expenseDao.insertExpense(expense.toEntity())
    }

    suspend fun insertExpenses(expenses: List<Expense>) {
        expenseDao.insertExpenses(expenses.map { it.toEntity() })
    }

    suspend fun updateExpense(expense: Expense) {
        expenseDao.updateExpense(expense.toEntity())
    }

    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense.toEntity())
    }

    suspend fun deleteExpenseById(id: Long) {
        expenseDao.deleteExpenseById(id)
    }

    suspend fun assignExpensesToReport(expenseIds: List<Long>, reportId: Long?) {
        expenseDao.assignExpensesToReport(expenseIds, reportId)
    }

    suspend fun clearAllData() {
        expenseDao.deleteAll()
        hasSeededData = true
    }
}
