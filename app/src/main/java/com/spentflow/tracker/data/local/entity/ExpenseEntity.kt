package com.spentflow.tracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing a single persisted expense row in the `expenses` table.
 *
 * Maintains nullable foreign keys to [ReportEntity] (`reportId`) and [TripEntity] (`tripId`)
 * with `ON DELETE SET NULL` cascading so deleting a parent report or trip detaches rather than
 * removes its expenses. Indexed on foreign keys, `date`, composite `(reportId, date)` and
 * `(tripId, date)`, `category`, and `isReimbursable` for fast filtering and aggregation.
 *
 * @property id Auto-generated primary key (`0` for unsaved entities).
 * @property merchant Name of the vendor or merchant.
 * @property amount Monetary amount of the expense in [currency].
 * @property currency ISO 4217 3-letter currency code (defaults to `"USD"`).
 * @property category Serialized [com.spentflow.tracker.data.model.ExpenseCategory] name.
 * @property date Expense transaction date as an epoch timestamp in milliseconds.
 * @property notes Optional free-form notes or description.
 * @property reportId Foreign key referencing [ReportEntity.id], or `null` if unassigned.
 * @property tripId Foreign key referencing [TripEntity.id], or `null` if not tied to a trip.
 * @property isReimbursable Whether this expense is eligible for reimbursement.
 * @property isBusiness Whether this expense is a business expense (`false` for personal).
 * @property paymentMethod Serialized [com.spentflow.tracker.data.model.PaymentMethod] name.
 * @property receiptUri Serialized receipt attachment URI(s): `null` when none, a plain URI
 *   string for a single receipt, or a JSON string array for multiple receipts.
 * @property receiptOcrConfidence Confidence score (`0f..1f`) from receipt OCR extraction, if scanned.
 * @property isFlagged Whether this expense has been flagged for review or policy warnings.
 * @property flagReason Explanation describing why the expense was flagged, if [isFlagged] is `true`.
 */
@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = ReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["reportId"]),
        Index(value = ["tripId"]),
        Index(value = ["date"]),
        Index(value = ["reportId", "date"]),
        Index(value = ["tripId", "date"]),
        Index(value = ["category"]),
        Index(value = ["isReimbursable"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val merchant: String,
    val amount: Double,
    val currency: String = "USD",
    val category: String = "OTHER",
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    val reportId: Long? = null,
    val tripId: Long? = null,
    val isReimbursable: Boolean = true,
    val isBusiness: Boolean = true,
    val paymentMethod: String = "PERSONAL_CASH",
    val receiptUri: String? = null,
    val receiptOcrConfidence: Float? = null,
    val isFlagged: Boolean = false,
    val flagReason: String = ""
)
