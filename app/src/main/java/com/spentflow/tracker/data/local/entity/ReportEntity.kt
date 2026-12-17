package com.spentflow.tracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing an expense report row in the `reports` table.
 *
 * Maintains a nullable foreign key to [TripEntity] (`tripId`) with `ON DELETE SET NULL`
 * so deleting a trip unlinks its reports without deleting them. Indexed on `createdAt`,
 * `(status, createdAt)`, and `tripId`.
 *
 * @property id Auto-generated primary key (`0` for unsaved entities).
 * @property title Display title of the expense report.
 * @property description Optional summary or notes describing the report.
 * @property status Serialized [com.spentflow.tracker.data.model.ReportStatus] name (defaults to `"SAVED"`).
 * @property createdAt Creation timestamp as epoch milliseconds.
 * @property submittedAt Submission timestamp as epoch milliseconds, or `null` if not submitted.
 * @property approvedAt Approval timestamp as epoch milliseconds, or `null` if not approved.
 * @property currency ISO 4217 3-letter reporting currency code (defaults to `"USD"`).
 * @property submitterName Name of the person submitting the report.
 * @property approverComment Optional reviewer/approver feedback text.
 * @property tripId Foreign key referencing [TripEntity.id], or `null` if not linked to a trip.
 */
@Entity(
    tableName = "reports",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["status", "createdAt"]),
        Index(value = ["tripId"])
    ]
)
data class ReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val status: String = "SAVED",
    val createdAt: Long = System.currentTimeMillis(),
    val submittedAt: Long? = null,
    val approvedAt: Long? = null,
    val currency: String = "USD",
    val submitterName: String = "",
    val approverComment: String = "",
    val tripId: Long? = null
)
