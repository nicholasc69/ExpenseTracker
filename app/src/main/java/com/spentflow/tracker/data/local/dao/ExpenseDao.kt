package com.spentflow.tracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.spentflow.tracker.data.local.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

data class CurrencySumTuple(
    val currency: String,
    val total: Double
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: Long): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE reportId = :reportId ORDER BY date DESC")
    fun getExpensesForReport(reportId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE reportId = :reportId ORDER BY date DESC")
    suspend fun getExpensesForReportSync(reportId: Long): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE reportId IS NULL ORDER BY date DESC")
    fun getUnreportedExpenses(): Flow<List<ExpenseEntity>>

    @Upsert
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Upsert
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY date DESC")
    fun getExpensesForTrip(tripId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY date DESC")
    suspend fun getExpensesForTripSync(tripId: Long): List<ExpenseEntity>

    @Query("UPDATE expenses SET tripId = :tripId WHERE id IN (:expenseIds)")
    suspend fun assignExpensesToTrip(expenseIds: List<Long>, tripId: Long?)

    @Query("UPDATE expenses SET reportId = :reportId WHERE id IN (:expenseIds)")
    suspend fun assignExpensesToReport(expenseIds: List<Long>, reportId: Long?)

    @Query("UPDATE expenses SET tripId = NULL WHERE tripId = :tripId")
    suspend fun unassignExpensesFromTrip(tripId: Long)

    @Query("UPDATE expenses SET reportId = NULL WHERE reportId = :reportId")
    suspend fun unassignExpensesFromReport(reportId: Long)

    @Query("SELECT currency, SUM(amount) AS total FROM expenses WHERE isReimbursable = 1 GROUP BY currency")
    fun getReimbursableTotalsByCurrency(): Flow<List<CurrencySumTuple>>

    @Query("SELECT * FROM expenses")
    suspend fun getAllExpensesSync(): List<ExpenseEntity>

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
