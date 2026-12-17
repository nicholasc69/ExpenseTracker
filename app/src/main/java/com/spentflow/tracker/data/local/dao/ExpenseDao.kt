package com.spentflow.tracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.spentflow.tracker.data.local.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

/**
 * Projection tuple holding an aggregated expense total for a single currency.
 *
 * @property currency ISO 4217 currency code (e.g., `"USD"`, `"EUR"`).
 * @property total Sum of expense amounts recorded in [currency].
 */
data class CurrencySumTuple(
    val currency: String,
    val total: Double
)

/**
 * Room Data Access Object for querying and mutating rows in the `expenses` table.
 */
@Dao
interface ExpenseDao {
    /**
     * Observes all expenses ordered from most recent to oldest by [ExpenseEntity.date].
     *
     * @return A [Flow] emitting the full list of [ExpenseEntity] rows whenever the table changes.
     */
    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<ExpenseEntity>>

    /**
     * Fetches a single expense by its primary key.
     *
     * @param id Unique identifier of the expense.
     * @return The matching [ExpenseEntity], or `null` if no row exists with [id].
     */
    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: Long): ExpenseEntity?

    /**
     * Observes all expenses assigned to a specific report, ordered by date descending.
     *
     * @param reportId Identifier of the parent report.
     * @return A [Flow] emitting the report's expenses on each update.
     */
    @Query("SELECT * FROM expenses WHERE reportId = :reportId ORDER BY date DESC")
    fun getExpensesForReport(reportId: Long): Flow<List<ExpenseEntity>>

    /**
     * Synchronously retrieves a one-shot snapshot of expenses assigned to a report, ordered by date descending.
     *
     * @param reportId Identifier of the parent report.
     * @return List of [ExpenseEntity] rows linked to [reportId].
     */
    @Query("SELECT * FROM expenses WHERE reportId = :reportId ORDER BY date DESC")
    suspend fun getExpensesForReportSync(reportId: Long): List<ExpenseEntity>

    /**
     * Observes all expenses not currently assigned to any report (`reportId IS NULL`), ordered by date descending.
     *
     * @return A [Flow] emitting unreported [ExpenseEntity] rows.
     */
    @Query("SELECT * FROM expenses WHERE reportId IS NULL ORDER BY date DESC")
    fun getUnreportedExpenses(): Flow<List<ExpenseEntity>>

    /**
     * Inserts a new expense or updates an existing one with a matching primary key.
     *
     * @param expense The [ExpenseEntity] to upsert.
     * @return The newly generated row ID if inserted, or `-1L` if an existing row was updated.
     */
    @Upsert
    suspend fun insertExpense(expense: ExpenseEntity): Long

    /**
     * Batch-inserts or updates a list of expenses.
     *
     * @param expenses The [ExpenseEntity] rows to upsert.
     */
    @Upsert
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    /**
     * Updates an existing expense row matched by primary key.
     *
     * @param expense The updated [ExpenseEntity] state.
     */
    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    /**
     * Deletes the specified expense row from the database.
     *
     * @param expense The [ExpenseEntity] to delete.
     */
    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    /**
     * Deletes an expense row by its primary key.
     *
     * @param id Unique identifier of the expense to remove.
     */
    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    /**
     * Observes all expenses assigned to a specific trip, ordered by date descending.
     *
     * @param tripId Identifier of the parent trip.
     * @return A [Flow] emitting the trip's expenses on each update.
     */
    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY date DESC")
    fun getExpensesForTrip(tripId: Long): Flow<List<ExpenseEntity>>

    /**
     * Synchronously retrieves a one-shot snapshot of expenses assigned to a trip, ordered by date descending.
     *
     * @param tripId Identifier of the parent trip.
     * @return List of [ExpenseEntity] rows linked to [tripId].
     */
    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY date DESC")
    suspend fun getExpensesForTripSync(tripId: Long): List<ExpenseEntity>

    /**
     * Bulk-updates the `tripId` foreign key for the specified expense IDs.
     *
     * @param expenseIds List of expense primary keys to update.
     * @param tripId Target trip identifier, or `null` to unassign from any trip.
     */
    @Query("UPDATE expenses SET tripId = :tripId WHERE id IN (:expenseIds)")
    suspend fun assignExpensesToTrip(expenseIds: List<Long>, tripId: Long?)

    /**
     * Bulk-updates the `reportId` foreign key for the specified expense IDs.
     *
     * @param expenseIds List of expense primary keys to update.
     * @param reportId Target report identifier, or `null` to unassign from any report.
     */
    @Query("UPDATE expenses SET reportId = :reportId WHERE id IN (:expenseIds)")
    suspend fun assignExpensesToReport(expenseIds: List<Long>, reportId: Long?)

    /**
     * Clears the `tripId` association for all expenses currently linked to [tripId].
     *
     * @param tripId Identifier of the trip whose expenses should be detached.
     */
    @Query("UPDATE expenses SET tripId = NULL WHERE tripId = :tripId")
    suspend fun unassignExpensesFromTrip(tripId: Long)

    /**
     * Clears the `reportId` association for all expenses currently linked to [reportId].
     *
     * @param reportId Identifier of the report whose expenses should be detached.
     */
    @Query("UPDATE expenses SET reportId = NULL WHERE reportId = :reportId")
    suspend fun unassignExpensesFromReport(reportId: Long)

    /**
     * Observes the summed reimbursable expense amounts grouped by currency code.
     *
     * @return A [Flow] emitting a [CurrencySumTuple] per distinct currency with reimbursable expenses.
     */
    @Query("SELECT currency, SUM(amount) AS total FROM expenses WHERE isReimbursable = 1 GROUP BY currency")
    fun getReimbursableTotalsByCurrency(): Flow<List<CurrencySumTuple>>

    /**
     * Synchronously retrieves all rows in the `expenses` table without ordering guarantees.
     *
     * @return Complete snapshot list of all [ExpenseEntity] rows.
     */
    @Query("SELECT * FROM expenses")
    suspend fun getAllExpensesSync(): List<ExpenseEntity>

    /**
     * Permanently deletes all rows from the `expenses` table.
     */
    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
