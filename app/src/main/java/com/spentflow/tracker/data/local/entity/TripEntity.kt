package com.spentflow.tracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing a travel trip row in the `trips` table.
 *
 * Indexed on `startDate` to optimize chronological trip listings.
 *
 * @property id Auto-generated primary key (`0` for unsaved entities).
 * @property destination Travel destination name or city.
 * @property purpose Purpose or description of the trip.
 * @property startDate Trip start date as epoch milliseconds.
 * @property endDate Trip end date as epoch milliseconds.
 * @property currency Primary ISO 4217 3-letter currency code used during the trip (defaults to `"USD"`).
 * @property status Serialized [com.spentflow.tracker.data.model.TripStatus] name (defaults to `"ACTIVE"`).
 * @property customExchangeRate Optional user-defined exchange rate where
 *   `1 [currency] = customExchangeRate [customExchangeRateHomeCurrency]`.
 * @property customExchangeRateHomeCurrency ISO 4217 home currency code that [customExchangeRate]
 *   converts into, or `null` when not specified.
 * @property createdAt Record creation timestamp as epoch milliseconds.
 */
@Entity(
    tableName = "trips",
    indices = [Index(value = ["startDate"])]
)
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
    val customExchangeRateHomeCurrency: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
