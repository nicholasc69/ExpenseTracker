package com.spentflow.tracker.`data`.local

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.spentflow.tracker.`data`.local.dao.ExpenseDao
import com.spentflow.tracker.`data`.local.dao.ExpenseDao_Impl
import com.spentflow.tracker.`data`.local.dao.ReportDao
import com.spentflow.tracker.`data`.local.dao.ReportDao_Impl
import com.spentflow.tracker.`data`.local.dao.TripDao
import com.spentflow.tracker.`data`.local.dao.TripDao_Impl
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AppDatabase_Impl : AppDatabase() {
  private val _expenseDao: Lazy<ExpenseDao> = lazy {
    ExpenseDao_Impl(this)
  }

  private val _reportDao: Lazy<ReportDao> = lazy {
    ReportDao_Impl(this)
  }

  private val _tripDao: Lazy<TripDao> = lazy {
    TripDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(3, "a45b49ffaafcfe256f8a0335b45da9f3", "02ffcec36c558470b150dc98752481e2") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `merchant` TEXT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `category` TEXT NOT NULL, `date` INTEGER NOT NULL, `notes` TEXT NOT NULL, `reportId` INTEGER, `tripId` INTEGER, `isReimbursable` INTEGER NOT NULL, `isBusiness` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `receiptUri` TEXT, `receiptOcrConfidence` REAL, `isFlagged` INTEGER NOT NULL, `flagReason` TEXT NOT NULL, FOREIGN KEY(`reportId`) REFERENCES `reports`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_reportId` ON `expenses` (`reportId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_tripId` ON `expenses` (`tripId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `reports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `submittedAt` INTEGER, `approvedAt` INTEGER, `currency` TEXT NOT NULL, `submitterName` TEXT NOT NULL, `approverComment` TEXT NOT NULL, `tripId` INTEGER)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `trips` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `destination` TEXT NOT NULL, `purpose` TEXT NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER NOT NULL, `currency` TEXT NOT NULL, `status` TEXT NOT NULL, `customExchangeRate` REAL, `createdAt` INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'a45b49ffaafcfe256f8a0335b45da9f3')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `expenses`")
        connection.execSQL("DROP TABLE IF EXISTS `reports`")
        connection.execSQL("DROP TABLE IF EXISTS `trips`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        connection.execSQL("PRAGMA foreign_keys = ON")
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection): RoomOpenDelegate.ValidationResult {
        val _columnsExpenses: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsExpenses.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("merchant", TableInfo.Column("merchant", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("amount", TableInfo.Column("amount", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("currency", TableInfo.Column("currency", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("category", TableInfo.Column("category", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("date", TableInfo.Column("date", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("notes", TableInfo.Column("notes", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("reportId", TableInfo.Column("reportId", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("tripId", TableInfo.Column("tripId", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("isReimbursable", TableInfo.Column("isReimbursable", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("isBusiness", TableInfo.Column("isBusiness", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("paymentMethod", TableInfo.Column("paymentMethod", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("receiptUri", TableInfo.Column("receiptUri", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("receiptOcrConfidence", TableInfo.Column("receiptOcrConfidence", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("isFlagged", TableInfo.Column("isFlagged", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsExpenses.put("flagReason", TableInfo.Column("flagReason", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysExpenses: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        _foreignKeysExpenses.add(TableInfo.ForeignKey("reports", "SET NULL", "NO ACTION", listOf("reportId"), listOf("id")))
        val _indicesExpenses: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesExpenses.add(TableInfo.Index("index_expenses_reportId", false, listOf("reportId"), listOf("ASC")))
        _indicesExpenses.add(TableInfo.Index("index_expenses_tripId", false, listOf("tripId"), listOf("ASC")))
        val _infoExpenses: TableInfo = TableInfo("expenses", _columnsExpenses, _foreignKeysExpenses, _indicesExpenses)
        val _existingExpenses: TableInfo = read(connection, "expenses")
        if (!_infoExpenses.equals(_existingExpenses)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |expenses(com.spentflow.tracker.data.local.entity.ExpenseEntity).
              | Expected:
              |""".trimMargin() + _infoExpenses + """
              |
              | Found:
              |""".trimMargin() + _existingExpenses)
        }
        val _columnsReports: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsReports.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("title", TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("description", TableInfo.Column("description", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("status", TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("createdAt", TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("submittedAt", TableInfo.Column("submittedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("approvedAt", TableInfo.Column("approvedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("currency", TableInfo.Column("currency", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("submitterName", TableInfo.Column("submitterName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("approverComment", TableInfo.Column("approverComment", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsReports.put("tripId", TableInfo.Column("tripId", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysReports: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesReports: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoReports: TableInfo = TableInfo("reports", _columnsReports, _foreignKeysReports, _indicesReports)
        val _existingReports: TableInfo = read(connection, "reports")
        if (!_infoReports.equals(_existingReports)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |reports(com.spentflow.tracker.data.local.entity.ReportEntity).
              | Expected:
              |""".trimMargin() + _infoReports + """
              |
              | Found:
              |""".trimMargin() + _existingReports)
        }
        val _columnsTrips: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsTrips.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("destination", TableInfo.Column("destination", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("purpose", TableInfo.Column("purpose", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("startDate", TableInfo.Column("startDate", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("endDate", TableInfo.Column("endDate", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("currency", TableInfo.Column("currency", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("status", TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("customExchangeRate", TableInfo.Column("customExchangeRate", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTrips.put("createdAt", TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysTrips: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesTrips: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoTrips: TableInfo = TableInfo("trips", _columnsTrips, _foreignKeysTrips, _indicesTrips)
        val _existingTrips: TableInfo = read(connection, "trips")
        if (!_infoTrips.equals(_existingTrips)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |trips(com.spentflow.tracker.data.local.entity.TripEntity).
              | Expected:
              |""".trimMargin() + _infoTrips + """
              |
              | Found:
              |""".trimMargin() + _existingTrips)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "expenses", "reports", "trips")
  }

  public override fun clearAllTables() {
    super.performClear(true, "expenses", "reports", "trips")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(ExpenseDao::class, ExpenseDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(ReportDao::class, ReportDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(TripDao::class, TripDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>): List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun expenseDao(): ExpenseDao = _expenseDao.value

  public override fun reportDao(): ReportDao = _reportDao.value

  public override fun tripDao(): TripDao = _tripDao.value
}
