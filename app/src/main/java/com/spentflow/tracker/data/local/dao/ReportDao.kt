package com.spentflow.tracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.spentflow.tracker.data.local.entity.ReportEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun getAllReports(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE id = :id")
    suspend fun getReportById(id: Long): ReportEntity?

    @Query("SELECT * FROM reports WHERE id = :id")
    fun getReportByIdFlow(id: Long): Flow<ReportEntity?>

    @Query("SELECT * FROM reports WHERE status = :status ORDER BY createdAt DESC")
    fun getReportsByStatus(status: String): Flow<List<ReportEntity>>

    @Upsert
    suspend fun insertReport(report: ReportEntity): Long

    @Update
    suspend fun updateReport(report: ReportEntity)

    @Delete
    suspend fun deleteReport(report: ReportEntity)

    @Query("DELETE FROM reports WHERE id = :reportId")
    suspend fun deleteReportById(reportId: Long)

    @Query("UPDATE reports SET tripId = NULL WHERE tripId = :tripId")
    suspend fun unassignReportsFromTrip(tripId: Long)

    @Query("UPDATE reports SET status = :status, submittedAt = :submittedAt WHERE id = :reportId")
    suspend fun updateReportStatus(reportId: Long, status: String, submittedAt: Long?)

    @Upsert
    suspend fun insertReports(reports: List<ReportEntity>)

    @Query("SELECT * FROM reports")
    suspend fun getAllReportsSync(): List<ReportEntity>

    @Query("DELETE FROM reports")
    suspend fun deleteAll()
}
