package com.spentflow.tracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val destination: String,
    val purpose: String,
    val startDate: Long,
    val endDate: Long,
    val currency: String = "USD",
    val status: String = "ACTIVE",
    val customExchangeRate: Double? = null,
    val createdAt: Long = System.currentTimeMillis()
)
