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

/**
 * Repository managing [Trip] lifecycle operations and assembling trips with their linked [Expense] items.
 *
 * @param database Shared [AppDatabase] instance used for transactional reads and deletes.
 * @param tripDao Room DAO for the `trips` table.
 * @param expenseDao Room DAO for querying and detaching trip-linked expenses.
 * @param reportDao Room DAO for detaching trip-linked reports upon trip deletion.
 */
class TripRepository(
    private val database: AppDatabase,
    private val tripDao: TripDao,
    private val expenseDao: ExpenseDao,
    private val reportDao: ReportDao
) {
    /**
     * Reactive stream of all [Trip] records, each populated with its assigned [Expense] list,
     * ordered by [Trip.startDate] descending.
     *
     * Combines trip and expense tables on [Dispatchers.Default] and emits only on changes.
     */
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

    /**
     * Atomically loads a single [Trip] together with its linked expenses inside a transaction.
     *
     * @param id Unique identifier of the trip.
     * @return The hydrated [Trip], or `null` if no trip exists with [id].
     */
    suspend fun getTripById(id: Long): Trip? {
        return database.withTransaction {
            val entity = tripDao.getTripById(id) ?: return@withTransaction null
            val expenses = expenseDao.getExpensesForTripSync(id).map { Expense.fromEntity(it) }
            Trip.fromEntity(entity, expenses)
        }
    }

    /**
     * Observes a single [Trip] and its assigned expenses as a reactive stream.
     *
     * @param id Unique identifier of the trip to observe.
     * @return A deduplicated [Flow] emitting the hydrated [Trip], or `null` when absent/deleted.
     */
    fun getTripByIdFlow(id: Long): Flow<Trip?> {
        return tripDao.getTripByIdFlow(id)
            .combine(expenseDao.getExpensesForTrip(id)) { entity, expenses ->
                entity?.let { Trip.fromEntity(it, expenses.map { e -> Expense.fromEntity(e) }) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    /**
     * Validates and creates a new [Trip] record.
     *
     * Clears [customExchangeRateHomeCurrency] to `null` when [customExchangeRate] is `null`.
     *
     * @param destination Non-blank destination name or city.
     * @param purpose Optional trip purpose or description (trimmed before persistence).
     * @param startDate Trip start timestamp as epoch milliseconds.
     * @param endDate Trip end timestamp as epoch milliseconds (must be `>= startDate`).
     * @param currency Primary ISO 4217 currency code for the trip (defaults to `"USD"`).
     * @param status Initial [TripStatus] (defaults to [TripStatus.ACTIVE]).
     * @param customExchangeRate Optional finite positive exchange rate (`1 trip currency = X home currency`).
     * @param customExchangeRateHomeCurrency Optional ISO 4217 home currency code for [customExchangeRate].
     * @return The newly inserted trip's primary key ID.
     * @throws IllegalArgumentException If [destination] is blank, [endDate] precedes [startDate],
     *   or [customExchangeRate] is non-null and not a finite positive number.
     */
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

    /**
     * Validates and updates an existing [Trip] record.
     *
     * @param trip Updated [Trip] domain model.
     * @throws IllegalArgumentException If [Trip.destination] is blank, [Trip.endDate] precedes
     *   [Trip.startDate], or [Trip.customExchangeRate] is non-null and not a finite positive number.
     */
    suspend fun updateTrip(trip: Trip) {
        require(trip.destination.isNotBlank()) { "Destination cannot be blank" }
        require(trip.endDate >= trip.startDate) { "End date cannot be before start date" }
        require(trip.customExchangeRate == null || (trip.customExchangeRate.isFinite() && trip.customExchangeRate > 0.0)) {
            "Custom exchange rate must be a finite positive number"
        }
        tripDao.updateTrip(trip.toEntity())
    }

    /**
     * Deletes a trip by its ID inside a transaction after explicitly detaching all linked
     * expenses and reports.
     *
     * @param tripId Unique identifier of the trip to delete.
     */
    suspend fun deleteTrip(tripId: Long) {
        database.withTransaction {
            expenseDao.unassignExpensesFromTrip(tripId)
            reportDao.unassignReportsFromTrip(tripId)
            tripDao.deleteTripById(tripId)
        }
    }

    /**
     * Permanently deletes all rows from the `trips` table.
     */
    suspend fun clearAllData() {
        tripDao.deleteAll()
    }
}
