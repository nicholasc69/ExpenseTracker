package com.spentflow.tracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val status: String = "DRAFT", // DRAFT, SUBMITTED, APPROVED, REIMBURSED, REJECTED
    val createdAt: Long = System.currentTimeMillis(),
    val submittedAt: Long? = null,
    val approvedAt: Long? = null,
    val currency: String = "USD",
    val submitterName: String = "John Doe",
    val approverComment: String = "",
    val tripId: Long? = null
)
