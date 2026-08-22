package com.spentflow.tracker.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.spentflow.tracker.`data`.local.entity.ReportEntity
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class ReportDao_Impl(
  __db: RoomDatabase,
) : ReportDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfReportEntity: EntityInsertAdapter<ReportEntity>

  private val __deleteAdapterOfReportEntity: EntityDeleteOrUpdateAdapter<ReportEntity>

  private val __updateAdapterOfReportEntity: EntityDeleteOrUpdateAdapter<ReportEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfReportEntity = object : EntityInsertAdapter<ReportEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `reports` (`id`,`title`,`description`,`status`,`createdAt`,`submittedAt`,`approvedAt`,`currency`,`submitterName`,`approverComment`,`tripId`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ReportEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.title)
        statement.bindText(3, entity.description)
        statement.bindText(4, entity.status)
        statement.bindLong(5, entity.createdAt)
        val _tmpSubmittedAt: Long? = entity.submittedAt
        if (_tmpSubmittedAt == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpSubmittedAt)
        }
        val _tmpApprovedAt: Long? = entity.approvedAt
        if (_tmpApprovedAt == null) {
          statement.bindNull(7)
        } else {
          statement.bindLong(7, _tmpApprovedAt)
        }
        statement.bindText(8, entity.currency)
        statement.bindText(9, entity.submitterName)
        statement.bindText(10, entity.approverComment)
        val _tmpTripId: Long? = entity.tripId
        if (_tmpTripId == null) {
          statement.bindNull(11)
        } else {
          statement.bindLong(11, _tmpTripId)
        }
      }
    }
    this.__deleteAdapterOfReportEntity = object : EntityDeleteOrUpdateAdapter<ReportEntity>() {
      protected override fun createQuery(): String = "DELETE FROM `reports` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ReportEntity) {
        statement.bindLong(1, entity.id)
      }
    }
    this.__updateAdapterOfReportEntity = object : EntityDeleteOrUpdateAdapter<ReportEntity>() {
      protected override fun createQuery(): String = "UPDATE OR ABORT `reports` SET `id` = ?,`title` = ?,`description` = ?,`status` = ?,`createdAt` = ?,`submittedAt` = ?,`approvedAt` = ?,`currency` = ?,`submitterName` = ?,`approverComment` = ?,`tripId` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ReportEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.title)
        statement.bindText(3, entity.description)
        statement.bindText(4, entity.status)
        statement.bindLong(5, entity.createdAt)
        val _tmpSubmittedAt: Long? = entity.submittedAt
        if (_tmpSubmittedAt == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpSubmittedAt)
        }
        val _tmpApprovedAt: Long? = entity.approvedAt
        if (_tmpApprovedAt == null) {
          statement.bindNull(7)
        } else {
          statement.bindLong(7, _tmpApprovedAt)
        }
        statement.bindText(8, entity.currency)
        statement.bindText(9, entity.submitterName)
        statement.bindText(10, entity.approverComment)
        val _tmpTripId: Long? = entity.tripId
        if (_tmpTripId == null) {
          statement.bindNull(11)
        } else {
          statement.bindLong(11, _tmpTripId)
        }
        statement.bindLong(12, entity.id)
      }
    }
  }

  public override suspend fun insertReport(report: ReportEntity): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfReportEntity.insertAndReturnId(_connection, report)
    _result
  }

  public override suspend fun deleteReport(report: ReportEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfReportEntity.handle(_connection, report)
  }

  public override suspend fun updateReport(report: ReportEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfReportEntity.handle(_connection, report)
  }

  public override fun getAllReports(): Flow<List<ReportEntity>> {
    val _sql: String = "SELECT * FROM reports ORDER BY createdAt DESC"
    return createFlow(__db, false, arrayOf("reports")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfDescription: Int = getColumnIndexOrThrow(_stmt, "description")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSubmittedAt: Int = getColumnIndexOrThrow(_stmt, "submittedAt")
        val _columnIndexOfApprovedAt: Int = getColumnIndexOrThrow(_stmt, "approvedAt")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfSubmitterName: Int = getColumnIndexOrThrow(_stmt, "submitterName")
        val _columnIndexOfApproverComment: Int = getColumnIndexOrThrow(_stmt, "approverComment")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _result: MutableList<ReportEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ReportEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpDescription: String
          _tmpDescription = _stmt.getText(_columnIndexOfDescription)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpSubmittedAt: Long?
          if (_stmt.isNull(_columnIndexOfSubmittedAt)) {
            _tmpSubmittedAt = null
          } else {
            _tmpSubmittedAt = _stmt.getLong(_columnIndexOfSubmittedAt)
          }
          val _tmpApprovedAt: Long?
          if (_stmt.isNull(_columnIndexOfApprovedAt)) {
            _tmpApprovedAt = null
          } else {
            _tmpApprovedAt = _stmt.getLong(_columnIndexOfApprovedAt)
          }
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpSubmitterName: String
          _tmpSubmitterName = _stmt.getText(_columnIndexOfSubmitterName)
          val _tmpApproverComment: String
          _tmpApproverComment = _stmt.getText(_columnIndexOfApproverComment)
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          _item = ReportEntity(_tmpId,_tmpTitle,_tmpDescription,_tmpStatus,_tmpCreatedAt,_tmpSubmittedAt,_tmpApprovedAt,_tmpCurrency,_tmpSubmitterName,_tmpApproverComment,_tmpTripId)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getReportById(id: Long): ReportEntity? {
    val _sql: String = "SELECT * FROM reports WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfDescription: Int = getColumnIndexOrThrow(_stmt, "description")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSubmittedAt: Int = getColumnIndexOrThrow(_stmt, "submittedAt")
        val _columnIndexOfApprovedAt: Int = getColumnIndexOrThrow(_stmt, "approvedAt")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfSubmitterName: Int = getColumnIndexOrThrow(_stmt, "submitterName")
        val _columnIndexOfApproverComment: Int = getColumnIndexOrThrow(_stmt, "approverComment")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _result: ReportEntity?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpDescription: String
          _tmpDescription = _stmt.getText(_columnIndexOfDescription)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpSubmittedAt: Long?
          if (_stmt.isNull(_columnIndexOfSubmittedAt)) {
            _tmpSubmittedAt = null
          } else {
            _tmpSubmittedAt = _stmt.getLong(_columnIndexOfSubmittedAt)
          }
          val _tmpApprovedAt: Long?
          if (_stmt.isNull(_columnIndexOfApprovedAt)) {
            _tmpApprovedAt = null
          } else {
            _tmpApprovedAt = _stmt.getLong(_columnIndexOfApprovedAt)
          }
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpSubmitterName: String
          _tmpSubmitterName = _stmt.getText(_columnIndexOfSubmitterName)
          val _tmpApproverComment: String
          _tmpApproverComment = _stmt.getText(_columnIndexOfApproverComment)
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          _result = ReportEntity(_tmpId,_tmpTitle,_tmpDescription,_tmpStatus,_tmpCreatedAt,_tmpSubmittedAt,_tmpApprovedAt,_tmpCurrency,_tmpSubmitterName,_tmpApproverComment,_tmpTripId)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getReportsByStatus(status: String): Flow<List<ReportEntity>> {
    val _sql: String = "SELECT * FROM reports WHERE status = ? ORDER BY createdAt DESC"
    return createFlow(__db, false, arrayOf("reports")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, status)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfDescription: Int = getColumnIndexOrThrow(_stmt, "description")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSubmittedAt: Int = getColumnIndexOrThrow(_stmt, "submittedAt")
        val _columnIndexOfApprovedAt: Int = getColumnIndexOrThrow(_stmt, "approvedAt")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfSubmitterName: Int = getColumnIndexOrThrow(_stmt, "submitterName")
        val _columnIndexOfApproverComment: Int = getColumnIndexOrThrow(_stmt, "approverComment")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _result: MutableList<ReportEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ReportEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpDescription: String
          _tmpDescription = _stmt.getText(_columnIndexOfDescription)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpSubmittedAt: Long?
          if (_stmt.isNull(_columnIndexOfSubmittedAt)) {
            _tmpSubmittedAt = null
          } else {
            _tmpSubmittedAt = _stmt.getLong(_columnIndexOfSubmittedAt)
          }
          val _tmpApprovedAt: Long?
          if (_stmt.isNull(_columnIndexOfApprovedAt)) {
            _tmpApprovedAt = null
          } else {
            _tmpApprovedAt = _stmt.getLong(_columnIndexOfApprovedAt)
          }
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpSubmitterName: String
          _tmpSubmitterName = _stmt.getText(_columnIndexOfSubmitterName)
          val _tmpApproverComment: String
          _tmpApproverComment = _stmt.getText(_columnIndexOfApproverComment)
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          _item = ReportEntity(_tmpId,_tmpTitle,_tmpDescription,_tmpStatus,_tmpCreatedAt,_tmpSubmittedAt,_tmpApprovedAt,_tmpCurrency,_tmpSubmitterName,_tmpApproverComment,_tmpTripId)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateReportStatus(
    reportId: Long,
    status: String,
    submittedAt: Long?,
  ) {
    val _sql: String = "UPDATE reports SET status = ?, submittedAt = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, status)
        _argIndex = 2
        if (submittedAt == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindLong(_argIndex, submittedAt)
        }
        _argIndex = 3
        _stmt.bindLong(_argIndex, reportId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM reports"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
