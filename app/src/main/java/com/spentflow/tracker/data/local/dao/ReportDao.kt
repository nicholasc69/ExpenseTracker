package com.spentflow.tracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.spentflow.tracker.data.local.entity.ReportEntity
import kotlinx.coroutines.flow.Flow

/**
 * Room Data Access Object for querying and mutating rows in the `reports` table.
 */
@Dao
interface ReportDao {
    /**
     * Observes all reports ordered from newest to oldest by [ReportEntity.createdAt].
     *
     * @return A [Flow] emitting the full list of [ReportEntity] rows on each change.
     */
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun getAllReports(): Flow<List<ReportEntity>>

    /**
     * Fetches a single report by its primary key.
     *
     * @param id Unique identifier of the report.
     * @return The matching [ReportEntity], or `null` if not found.
     */
    @Query("SELECT * FROM reports WHERE id = :id")
    suspend fun getReportById(id: Long): ReportEntity?

    /**
     * Observes a single report by its primary key.
     *
     * @param id Unique identifier of the report.
     * @return A [Flow] emitting the matching [ReportEntity], or `null` when absent or deleted.
     */
    @Query("SELECT * FROM reports WHERE id = :id")
    fun getReportByIdFlow(id: Long): Flow<ReportEntity?>

    /**
     * Observes reports matching the given status string, ordered by creation time descending.
     *
     * @param status Serialized report status name (e.g., `"SAVED"`).
     * @return A [Flow] emitting matching [ReportEntity] rows.
     */
    @Query("SELECT * FROM reports WHERE status = :status ORDER BY createdAt DESC")
    fun getReportsByStatus(status: String): Flow<List<ReportEntity>>

    /**
     * Inserts a new report or updates an existing one with a matching primary key.
     *
     * @param report The [ReportEntity] to upsert.
     * @return The newly generated row ID if inserted, or `-1L` if an existing row was updated.
     */
    @Upsert
    suspend fun insertReport(report: ReportEntity): Long

    /**
     * Updates an existing report row matched by primary key.
     *
     * @param report The updated [ReportEntity] state.
     */
    @Update
    suspend fun updateReport(report: ReportEntity)

    /**
     * Deletes the specified report row from the database.
     *
     * @param report The [ReportEntity] to delete.
     */
    @Delete
    suspend fun deleteReport(report: ReportEntity)

    /**
     * Deletes a report row by its primary key.
     *
     * @param reportId Unique identifier of the report to remove.
     */
    @Query("DELETE FROM reports WHERE id = :reportId")
    suspend fun deleteReportById(reportId: Long)

    /**
     * Clears the `tripId` association for all reports currently linked to [tripId].
     *
     * @param tripId Identifier of the trip whose reports should be detached.
     */
    @Query("UPDATE reports SET tripId = NULL WHERE tripId = :tripId")
    suspend fun unassignReportsFromTrip(tripId: Long)

    /**
     * Updates the status and submission timestamp of a specific report.
     *
     * @param reportId Unique identifier of the report to update.
     * @param status New serialized status value.
     * @param submittedAt Epoch timestamp in milliseconds when submitted, or `null`.
     */
    @Query("UPDATE reports SET status = :status, submittedAt = :submittedAt WHERE id = :reportId")
    suspend fun updateReportStatus(reportId: Long, status: String, submittedAt: Long?)

    /**
     * Batch-inserts or updates a list of reports.
     *
     * @param reports The [ReportEntity] rows to upsert.
     */
    @Upsert
    suspend fun insertReports(reports: List<ReportEntity>)

    /**
     * Synchronously retrieves all rows in the `reports` table without ordering guarantees.
     *
     * @return Complete snapshot list of all [ReportEntity] rows.
     */
    @Query("SELECT * FROM reports")
    suspend fun getAllReportsSync(): List<ReportEntity>

    /**
     * Permanently deletes all rows from the `reports` table.
     */
    @Query("DELETE FROM reports")
    suspend fun deleteAll()
}
