package com.spentflow.tracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
