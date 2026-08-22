package com.spentflow.tracker.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.spentflow.tracker.`data`.local.entity.TripEntity
import javax.`annotation`.processing.Generated
import kotlin.Double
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
public class TripDao_Impl(
  __db: RoomDatabase,
) : TripDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfTripEntity: EntityInsertAdapter<TripEntity>

  private val __deleteAdapterOfTripEntity: EntityDeleteOrUpdateAdapter<TripEntity>

  private val __updateAdapterOfTripEntity: EntityDeleteOrUpdateAdapter<TripEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfTripEntity = object : EntityInsertAdapter<TripEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `trips` (`id`,`destination`,`purpose`,`startDate`,`endDate`,`currency`,`status`,`customExchangeRate`,`createdAt`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: TripEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.destination)
        statement.bindText(3, entity.purpose)
        statement.bindLong(4, entity.startDate)
        statement.bindLong(5, entity.endDate)
        statement.bindText(6, entity.currency)
        statement.bindText(7, entity.status)
        val _tmpCustomExchangeRate: Double? = entity.customExchangeRate
        if (_tmpCustomExchangeRate == null) {
          statement.bindNull(8)
        } else {
          statement.bindDouble(8, _tmpCustomExchangeRate)
        }
        statement.bindLong(9, entity.createdAt)
      }
    }
    this.__deleteAdapterOfTripEntity = object : EntityDeleteOrUpdateAdapter<TripEntity>() {
      protected override fun createQuery(): String = "DELETE FROM `trips` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: TripEntity) {
        statement.bindLong(1, entity.id)
      }
    }
    this.__updateAdapterOfTripEntity = object : EntityDeleteOrUpdateAdapter<TripEntity>() {
      protected override fun createQuery(): String = "UPDATE OR ABORT `trips` SET `id` = ?,`destination` = ?,`purpose` = ?,`startDate` = ?,`endDate` = ?,`currency` = ?,`status` = ?,`customExchangeRate` = ?,`createdAt` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: TripEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.destination)
        statement.bindText(3, entity.purpose)
        statement.bindLong(4, entity.startDate)
        statement.bindLong(5, entity.endDate)
        statement.bindText(6, entity.currency)
        statement.bindText(7, entity.status)
        val _tmpCustomExchangeRate: Double? = entity.customExchangeRate
        if (_tmpCustomExchangeRate == null) {
          statement.bindNull(8)
        } else {
          statement.bindDouble(8, _tmpCustomExchangeRate)
        }
        statement.bindLong(9, entity.createdAt)
        statement.bindLong(10, entity.id)
      }
    }
  }

  public override suspend fun insertTrip(trip: TripEntity): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfTripEntity.insertAndReturnId(_connection, trip)
    _result
  }

  public override suspend fun deleteTrip(trip: TripEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfTripEntity.handle(_connection, trip)
  }

  public override suspend fun updateTrip(trip: TripEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfTripEntity.handle(_connection, trip)
  }

  public override fun getAllTrips(): Flow<List<TripEntity>> {
    val _sql: String = "SELECT * FROM trips ORDER BY startDate DESC"
    return createFlow(__db, false, arrayOf("trips")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDestination: Int = getColumnIndexOrThrow(_stmt, "destination")
        val _columnIndexOfPurpose: Int = getColumnIndexOrThrow(_stmt, "purpose")
        val _columnIndexOfStartDate: Int = getColumnIndexOrThrow(_stmt, "startDate")
        val _columnIndexOfEndDate: Int = getColumnIndexOrThrow(_stmt, "endDate")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfCustomExchangeRate: Int = getColumnIndexOrThrow(_stmt, "customExchangeRate")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _result: MutableList<TripEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TripEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDestination: String
          _tmpDestination = _stmt.getText(_columnIndexOfDestination)
          val _tmpPurpose: String
          _tmpPurpose = _stmt.getText(_columnIndexOfPurpose)
          val _tmpStartDate: Long
          _tmpStartDate = _stmt.getLong(_columnIndexOfStartDate)
          val _tmpEndDate: Long
          _tmpEndDate = _stmt.getLong(_columnIndexOfEndDate)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpCustomExchangeRate: Double?
          if (_stmt.isNull(_columnIndexOfCustomExchangeRate)) {
            _tmpCustomExchangeRate = null
          } else {
            _tmpCustomExchangeRate = _stmt.getDouble(_columnIndexOfCustomExchangeRate)
          }
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          _item = TripEntity(_tmpId,_tmpDestination,_tmpPurpose,_tmpStartDate,_tmpEndDate,_tmpCurrency,_tmpStatus,_tmpCustomExchangeRate,_tmpCreatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getTripById(id: Long): TripEntity? {
    val _sql: String = "SELECT * FROM trips WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDestination: Int = getColumnIndexOrThrow(_stmt, "destination")
        val _columnIndexOfPurpose: Int = getColumnIndexOrThrow(_stmt, "purpose")
        val _columnIndexOfStartDate: Int = getColumnIndexOrThrow(_stmt, "startDate")
        val _columnIndexOfEndDate: Int = getColumnIndexOrThrow(_stmt, "endDate")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfCustomExchangeRate: Int = getColumnIndexOrThrow(_stmt, "customExchangeRate")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _result: TripEntity?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDestination: String
          _tmpDestination = _stmt.getText(_columnIndexOfDestination)
          val _tmpPurpose: String
          _tmpPurpose = _stmt.getText(_columnIndexOfPurpose)
          val _tmpStartDate: Long
          _tmpStartDate = _stmt.getLong(_columnIndexOfStartDate)
          val _tmpEndDate: Long
          _tmpEndDate = _stmt.getLong(_columnIndexOfEndDate)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpCustomExchangeRate: Double?
          if (_stmt.isNull(_columnIndexOfCustomExchangeRate)) {
            _tmpCustomExchangeRate = null
          } else {
            _tmpCustomExchangeRate = _stmt.getDouble(_columnIndexOfCustomExchangeRate)
          }
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          _result = TripEntity(_tmpId,_tmpDestination,_tmpPurpose,_tmpStartDate,_tmpEndDate,_tmpCurrency,_tmpStatus,_tmpCustomExchangeRate,_tmpCreatedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteTripById(id: Long) {
    val _sql: String = "DELETE FROM trips WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM trips"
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
