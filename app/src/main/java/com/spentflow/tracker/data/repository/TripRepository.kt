package com.spentflow.tracker.data.repository

import androidx.room.withTransaction
import com.spentflow.tracker.data.local.AppDatabase
import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.local.dao.ReportDao
import com.spentflow.tracker.data.local.dao.TripDao
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.model.TripStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

class TripRepository(
    private val database: AppDatabase,
    private val tripDao: TripDao,
    private val expenseDao: ExpenseDao,
    private val reportDao: ReportDao
) {
    val allTrips: Flow<List<Trip>> = tripDao.getAllTrips()
        .combine(expenseDao.getAllExpenses()) { trips, expenses ->
            val expensesByTripId = expenses
                .asSequence()
                .filter { it.tripId != null }
                .groupBy { it.tripId }
                .mapValues { (_, list) -> list.map { Expense.fromEntity(it) } }

            trips.map { entity ->
                Trip.fromEntity(entity, expensesByTripId[entity.id].orEmpty())
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    suspend fun getTripById(id: Long): Trip? {
        return database.withTransaction {
            val entity = tripDao.getTripById(id) ?: return@withTransaction null
            val expenses = expenseDao.getExpensesForTripSync(id).map { Expense.fromEntity(it) }
            Trip.fromEntity(entity, expenses)
        }
    }

    fun getTripByIdFlow(id: Long): Flow<Trip?> {
        return tripDao.getTripByIdFlow(id)
            .combine(expenseDao.getExpensesForTrip(id)) { entity, expenses ->
                entity?.let { Trip.fromEntity(it, expenses.map { e -> Expense.fromEntity(e) }) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    suspend fun createTrip(
        destination: String,
        purpose: String,
        startDate: Long,
        endDate: Long,
        currency: String = "USD",
        status: TripStatus = TripStatus.ACTIVE,
        customExchangeRate: Double? = null,
        customExchangeRateHomeCurrency: String? = null
    ): Long {
        val trimmedDestination = destination.trim()
        require(trimmedDestination.isNotEmpty()) { "Destination cannot be blank" }
        require(endDate >= startDate) { "End date cannot be before start date" }
        require(customExchangeRate == null || (customExchangeRate.isFinite() && customExchangeRate > 0.0)) {
            "Custom exchange rate must be a finite positive number"
        }

        return tripDao.insertTrip(
            Trip(
                destination = trimmedDestination,
                purpose = purpose.trim(),
                startDate = startDate,
                endDate = endDate,
                currency = currency.trim().uppercase(),
                status = status,
                customExchangeRate = customExchangeRate,
                customExchangeRateHomeCurrency = if (customExchangeRate != null) customExchangeRateHomeCurrency else null
            ).toEntity()
        )
    }

    suspend fun updateTrip(trip: Trip) {
        require(trip.destination.isNotBlank()) { "Destination cannot be blank" }
        require(trip.endDate >= trip.startDate) { "End date cannot be before start date" }
        require(trip.customExchangeRate == null || (trip.customExchangeRate.isFinite() && trip.customExchangeRate > 0.0)) {
            "Custom exchange rate must be a finite positive number"
        }
        tripDao.updateTrip(trip.toEntity())
    }

    suspend fun deleteTrip(tripId: Long) {
        database.withTransaction {
            expenseDao.unassignExpensesFromTrip(tripId)
            reportDao.unassignReportsFromTrip(tripId)
            tripDao.deleteTripById(tripId)
        }
    }

    suspend fun clearAllData() {
        tripDao.deleteAll()
    }
}
