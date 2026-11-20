package com.spentflow.tracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.local.dao.ReportDao
import com.spentflow.tracker.data.local.dao.TripDao
import com.spentflow.tracker.data.local.entity.ExpenseEntity
import com.spentflow.tracker.data.local.entity.ReportEntity
import com.spentflow.tracker.data.local.entity.TripEntity

@Database(
    entities = [ExpenseEntity::class, ReportEntity::class, TripEntity::class],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun reportDao(): ReportDao
    abstract fun tripDao(): TripDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Add customExchangeRateHomeCurrency column and startDate index to trips
                db.execSQL("ALTER TABLE trips ADD COLUMN customExchangeRateHomeCurrency TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_trips_startDate ON trips(startDate)")

                // 2. Rebuild reports table with FK to trips(id) ON DELETE SET NULL and indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reports_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        submittedAt INTEGER,
                        approvedAt INTEGER,
                        currency TEXT NOT NULL,
                        submitterName TEXT NOT NULL,
                        approverComment TEXT NOT NULL,
                        tripId INTEGER,
                        FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO reports_new (
                        id, title, description, status, createdAt, submittedAt, approvedAt,
                        currency, submitterName, approverComment, tripId
                    )
                    SELECT
                        id, title, description,
                        CASE WHEN status = 'DRAFT' THEN 'SAVED' ELSE status END,
                        createdAt, submittedAt, approvedAt,
                        currency, submitterName, approverComment,
                        CASE WHEN tripId IN (SELECT id FROM trips) THEN tripId ELSE NULL END
                    FROM reports
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE reports")
                db.execSQL("ALTER TABLE reports_new RENAME TO reports")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reports_createdAt ON reports(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reports_status_createdAt ON reports(status, createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reports_tripId ON reports(tripId)")

                // 3. Rebuild expenses table with FKs to both reports(id) and trips(id) + indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        merchant TEXT NOT NULL,
                        amount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        category TEXT NOT NULL,
                        date INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        reportId INTEGER,
                        tripId INTEGER,
                        isReimbursable INTEGER NOT NULL,
                        isBusiness INTEGER NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        receiptUri TEXT,
                        receiptOcrConfidence REAL,
                        isFlagged INTEGER NOT NULL,
                        flagReason TEXT NOT NULL,
                        FOREIGN KEY(reportId) REFERENCES reports(id) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO expenses_new (
                        id, merchant, amount, currency, category, date, notes,
                        reportId, tripId, isReimbursable, isBusiness, paymentMethod,
                        receiptUri, receiptOcrConfidence, isFlagged, flagReason
                    )
                    SELECT
                        id, merchant, amount, currency, category, date, notes,
                        CASE WHEN reportId IN (SELECT id FROM reports) THEN reportId ELSE NULL END,
                        CASE WHEN tripId IN (SELECT id FROM trips) THEN tripId ELSE NULL END,
                        isReimbursable, isBusiness, paymentMethod,
                        receiptUri, receiptOcrConfidence, isFlagged, flagReason
                    FROM expenses
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE expenses")
                db.execSQL("ALTER TABLE expenses_new RENAME TO expenses")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_reportId ON expenses(reportId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_tripId ON expenses(tripId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_date ON expenses(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_reportId_date ON expenses(reportId, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_tripId_date ON expenses(tripId, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_category ON expenses(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_isReimbursable ON expenses(isReimbursable)")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "spentflow_tracker.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
