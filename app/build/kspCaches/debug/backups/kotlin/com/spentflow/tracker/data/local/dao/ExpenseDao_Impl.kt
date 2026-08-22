package com.spentflow.tracker.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.spentflow.tracker.`data`.local.entity.ExpenseEntity
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Double
import kotlin.Float
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class ExpenseDao_Impl(
  __db: RoomDatabase,
) : ExpenseDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfExpenseEntity: EntityInsertAdapter<ExpenseEntity>

  private val __deleteAdapterOfExpenseEntity: EntityDeleteOrUpdateAdapter<ExpenseEntity>

  private val __updateAdapterOfExpenseEntity: EntityDeleteOrUpdateAdapter<ExpenseEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfExpenseEntity = object : EntityInsertAdapter<ExpenseEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `expenses` (`id`,`merchant`,`amount`,`currency`,`category`,`date`,`notes`,`reportId`,`tripId`,`isReimbursable`,`isBusiness`,`paymentMethod`,`receiptUri`,`receiptOcrConfidence`,`isFlagged`,`flagReason`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ExpenseEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.merchant)
        statement.bindDouble(3, entity.amount)
        statement.bindText(4, entity.currency)
        statement.bindText(5, entity.category)
        statement.bindLong(6, entity.date)
        statement.bindText(7, entity.notes)
        val _tmpReportId: Long? = entity.reportId
        if (_tmpReportId == null) {
          statement.bindNull(8)
        } else {
          statement.bindLong(8, _tmpReportId)
        }
        val _tmpTripId: Long? = entity.tripId
        if (_tmpTripId == null) {
          statement.bindNull(9)
        } else {
          statement.bindLong(9, _tmpTripId)
        }
        val _tmp: Int = if (entity.isReimbursable) 1 else 0
        statement.bindLong(10, _tmp.toLong())
        val _tmp_1: Int = if (entity.isBusiness) 1 else 0
        statement.bindLong(11, _tmp_1.toLong())
        statement.bindText(12, entity.paymentMethod)
        val _tmpReceiptUri: String? = entity.receiptUri
        if (_tmpReceiptUri == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpReceiptUri)
        }
        val _tmpReceiptOcrConfidence: Float? = entity.receiptOcrConfidence
        if (_tmpReceiptOcrConfidence == null) {
          statement.bindNull(14)
        } else {
          statement.bindDouble(14, _tmpReceiptOcrConfidence.toDouble())
        }
        val _tmp_2: Int = if (entity.isFlagged) 1 else 0
        statement.bindLong(15, _tmp_2.toLong())
        statement.bindText(16, entity.flagReason)
      }
    }
    this.__deleteAdapterOfExpenseEntity = object : EntityDeleteOrUpdateAdapter<ExpenseEntity>() {
      protected override fun createQuery(): String = "DELETE FROM `expenses` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ExpenseEntity) {
        statement.bindLong(1, entity.id)
      }
    }
    this.__updateAdapterOfExpenseEntity = object : EntityDeleteOrUpdateAdapter<ExpenseEntity>() {
      protected override fun createQuery(): String = "UPDATE OR ABORT `expenses` SET `id` = ?,`merchant` = ?,`amount` = ?,`currency` = ?,`category` = ?,`date` = ?,`notes` = ?,`reportId` = ?,`tripId` = ?,`isReimbursable` = ?,`isBusiness` = ?,`paymentMethod` = ?,`receiptUri` = ?,`receiptOcrConfidence` = ?,`isFlagged` = ?,`flagReason` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ExpenseEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.merchant)
        statement.bindDouble(3, entity.amount)
        statement.bindText(4, entity.currency)
        statement.bindText(5, entity.category)
        statement.bindLong(6, entity.date)
        statement.bindText(7, entity.notes)
        val _tmpReportId: Long? = entity.reportId
        if (_tmpReportId == null) {
          statement.bindNull(8)
        } else {
          statement.bindLong(8, _tmpReportId)
        }
        val _tmpTripId: Long? = entity.tripId
        if (_tmpTripId == null) {
          statement.bindNull(9)
        } else {
          statement.bindLong(9, _tmpTripId)
        }
        val _tmp: Int = if (entity.isReimbursable) 1 else 0
        statement.bindLong(10, _tmp.toLong())
        val _tmp_1: Int = if (entity.isBusiness) 1 else 0
        statement.bindLong(11, _tmp_1.toLong())
        statement.bindText(12, entity.paymentMethod)
        val _tmpReceiptUri: String? = entity.receiptUri
        if (_tmpReceiptUri == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpReceiptUri)
        }
        val _tmpReceiptOcrConfidence: Float? = entity.receiptOcrConfidence
        if (_tmpReceiptOcrConfidence == null) {
          statement.bindNull(14)
        } else {
          statement.bindDouble(14, _tmpReceiptOcrConfidence.toDouble())
        }
        val _tmp_2: Int = if (entity.isFlagged) 1 else 0
        statement.bindLong(15, _tmp_2.toLong())
        statement.bindText(16, entity.flagReason)
        statement.bindLong(17, entity.id)
      }
    }
  }

  public override suspend fun insertExpense(expense: ExpenseEntity): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfExpenseEntity.insertAndReturnId(_connection, expense)
    _result
  }

  public override suspend fun insertExpenses(expenses: List<ExpenseEntity>): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfExpenseEntity.insert(_connection, expenses)
  }

  public override suspend fun deleteExpense(expense: ExpenseEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfExpenseEntity.handle(_connection, expense)
  }

  public override suspend fun updateExpense(expense: ExpenseEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfExpenseEntity.handle(_connection, expense)
  }

  public override fun getAllExpenses(): Flow<List<ExpenseEntity>> {
    val _sql: String = "SELECT * FROM expenses ORDER BY date DESC"
    return createFlow(__db, false, arrayOf("expenses")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: MutableList<ExpenseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ExpenseEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _item = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getExpenseById(id: Long): ExpenseEntity? {
    val _sql: String = "SELECT * FROM expenses WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: ExpenseEntity?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _result = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getExpensesForReport(reportId: Long): Flow<List<ExpenseEntity>> {
    val _sql: String = "SELECT * FROM expenses WHERE reportId = ? ORDER BY date DESC"
    return createFlow(__db, false, arrayOf("expenses")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, reportId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: MutableList<ExpenseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ExpenseEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _item = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getExpensesForReportSync(reportId: Long): List<ExpenseEntity> {
    val _sql: String = "SELECT * FROM expenses WHERE reportId = ? ORDER BY date DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, reportId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: MutableList<ExpenseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ExpenseEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _item = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getUnreportedExpenses(): Flow<List<ExpenseEntity>> {
    val _sql: String = "SELECT * FROM expenses WHERE reportId IS NULL ORDER BY date DESC"
    return createFlow(__db, false, arrayOf("expenses")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: MutableList<ExpenseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ExpenseEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _item = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getExpensesForTrip(tripId: Long): Flow<List<ExpenseEntity>> {
    val _sql: String = "SELECT * FROM expenses WHERE tripId = ? ORDER BY date DESC"
    return createFlow(__db, false, arrayOf("expenses")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, tripId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: MutableList<ExpenseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ExpenseEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _item = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getExpensesForTripSync(tripId: Long): List<ExpenseEntity> {
    val _sql: String = "SELECT * FROM expenses WHERE tripId = ? ORDER BY date DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, tripId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfMerchant: Int = getColumnIndexOrThrow(_stmt, "merchant")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfCurrency: Int = getColumnIndexOrThrow(_stmt, "currency")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfNotes: Int = getColumnIndexOrThrow(_stmt, "notes")
        val _columnIndexOfReportId: Int = getColumnIndexOrThrow(_stmt, "reportId")
        val _columnIndexOfTripId: Int = getColumnIndexOrThrow(_stmt, "tripId")
        val _columnIndexOfIsReimbursable: Int = getColumnIndexOrThrow(_stmt, "isReimbursable")
        val _columnIndexOfIsBusiness: Int = getColumnIndexOrThrow(_stmt, "isBusiness")
        val _columnIndexOfPaymentMethod: Int = getColumnIndexOrThrow(_stmt, "paymentMethod")
        val _columnIndexOfReceiptUri: Int = getColumnIndexOrThrow(_stmt, "receiptUri")
        val _columnIndexOfReceiptOcrConfidence: Int = getColumnIndexOrThrow(_stmt, "receiptOcrConfidence")
        val _columnIndexOfIsFlagged: Int = getColumnIndexOrThrow(_stmt, "isFlagged")
        val _columnIndexOfFlagReason: Int = getColumnIndexOrThrow(_stmt, "flagReason")
        val _result: MutableList<ExpenseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ExpenseEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpMerchant: String
          _tmpMerchant = _stmt.getText(_columnIndexOfMerchant)
          val _tmpAmount: Double
          _tmpAmount = _stmt.getDouble(_columnIndexOfAmount)
          val _tmpCurrency: String
          _tmpCurrency = _stmt.getText(_columnIndexOfCurrency)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpDate: Long
          _tmpDate = _stmt.getLong(_columnIndexOfDate)
          val _tmpNotes: String
          _tmpNotes = _stmt.getText(_columnIndexOfNotes)
          val _tmpReportId: Long?
          if (_stmt.isNull(_columnIndexOfReportId)) {
            _tmpReportId = null
          } else {
            _tmpReportId = _stmt.getLong(_columnIndexOfReportId)
          }
          val _tmpTripId: Long?
          if (_stmt.isNull(_columnIndexOfTripId)) {
            _tmpTripId = null
          } else {
            _tmpTripId = _stmt.getLong(_columnIndexOfTripId)
          }
          val _tmpIsReimbursable: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsReimbursable).toInt()
          _tmpIsReimbursable = _tmp != 0
          val _tmpIsBusiness: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBusiness).toInt()
          _tmpIsBusiness = _tmp_1 != 0
          val _tmpPaymentMethod: String
          _tmpPaymentMethod = _stmt.getText(_columnIndexOfPaymentMethod)
          val _tmpReceiptUri: String?
          if (_stmt.isNull(_columnIndexOfReceiptUri)) {
            _tmpReceiptUri = null
          } else {
            _tmpReceiptUri = _stmt.getText(_columnIndexOfReceiptUri)
          }
          val _tmpReceiptOcrConfidence: Float?
          if (_stmt.isNull(_columnIndexOfReceiptOcrConfidence)) {
            _tmpReceiptOcrConfidence = null
          } else {
            _tmpReceiptOcrConfidence = _stmt.getDouble(_columnIndexOfReceiptOcrConfidence).toFloat()
          }
          val _tmpIsFlagged: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsFlagged).toInt()
          _tmpIsFlagged = _tmp_2 != 0
          val _tmpFlagReason: String
          _tmpFlagReason = _stmt.getText(_columnIndexOfFlagReason)
          _item = ExpenseEntity(_tmpId,_tmpMerchant,_tmpAmount,_tmpCurrency,_tmpCategory,_tmpDate,_tmpNotes,_tmpReportId,_tmpTripId,_tmpIsReimbursable,_tmpIsBusiness,_tmpPaymentMethod,_tmpReceiptUri,_tmpReceiptOcrConfidence,_tmpIsFlagged,_tmpFlagReason)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getTotalReimbursableAmount(): Flow<Double?> {
    val _sql: String = "SELECT SUM(amount) FROM expenses WHERE isReimbursable = 1"
    return createFlow(__db, false, arrayOf("expenses")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Double?
        if (_stmt.step()) {
          val _tmp: Double?
          if (_stmt.isNull(0)) {
            _tmp = null
          } else {
            _tmp = _stmt.getDouble(0)
          }
          _result = _tmp
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteExpenseById(id: Long) {
    val _sql: String = "DELETE FROM expenses WHERE id = ?"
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

  public override suspend fun assignExpensesToTrip(expenseIds: List<Long>, tripId: Long?) {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("UPDATE expenses SET tripId = ")
    _stringBuilder.append("?")
    _stringBuilder.append(" WHERE id IN (")
    val _inputSize: Int = expenseIds.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        if (tripId == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindLong(_argIndex, tripId)
        }
        _argIndex = 2
        for (_item: Long in expenseIds) {
          _stmt.bindLong(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun assignExpensesToReport(expenseIds: List<Long>, reportId: Long?) {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("UPDATE expenses SET reportId = ")
    _stringBuilder.append("?")
    _stringBuilder.append(" WHERE id IN (")
    val _inputSize: Int = expenseIds.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        if (reportId == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindLong(_argIndex, reportId)
        }
        _argIndex = 2
        for (_item: Long in expenseIds) {
          _stmt.bindLong(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM expenses"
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
