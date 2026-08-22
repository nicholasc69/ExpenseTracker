package com.spentflow.tracker.data.repository

import com.spentflow.tracker.data.local.dao.ExpenseDao
import com.spentflow.tracker.data.local.dao.TripDao
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.model.TripStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class TripRepository(
    private val tripDao: TripDao,
    private val expenseDao: ExpenseDao
) {
    val allTrips: Flow<List<Trip>> = tripDao.getAllTrips().combine(expenseDao.getAllExpenses()) { trips, expenses ->
        trips.map { entity ->
            val tripExpenses = expenses.filter { it.tripId == entity.id }.map { Expense.fromEntity(it) }
            Trip.fromEntity(entity, tripExpenses)
        }
    }

    suspend fun getTripById(id: Long): Trip? {
        val entity = tripDao.getTripById(id) ?: return null
        val expenses = expenseDao.getExpensesForTripSync(id).map { Expense.fromEntity(it) }
        return Trip.fromEntity(entity, expenses)
    }

    fun getTripByIdFlow(id: Long): Flow<Trip?> {
        return allTrips.map { trips -> trips.find { it.id == id } }
    }

    suspend fun createTrip(
        destination: String,
        purpose: String,
        startDate: Long,
        endDate: Long,
        currency: String = "USD",
        status: TripStatus = TripStatus.ACTIVE,
        customExchangeRate: Double? = null
    ): Long {
        return tripDao.insertTrip(
            Trip(
                destination = destination,
                purpose = purpose,
                startDate = startDate,
                endDate = endDate,
                currency = currency,
                status = status,
                customExchangeRate = customExchangeRate
            ).toEntity()
        )
    }

    suspend fun updateTrip(trip: Trip) {
        tripDao.updateTrip(trip.toEntity())
    }

    suspend fun deleteTrip(tripId: Long) {
        expenseDao.assignExpensesToTrip(
            expenseDao.getExpensesForTripSync(tripId).map { it.id },
            null
        )
        val entity = tripDao.getTripById(tripId)
        if (entity != null) {
            tripDao.deleteTrip(entity)
        }
    }

    suspend fun clearAllData() {
        tripDao.deleteAll()
    }
}
