package com.spentflow.tracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.spentflow.tracker.data.local.entity.TripEntity
import kotlinx.coroutines.flow.Flow

/**
 * Room Data Access Object for querying and mutating rows in the `trips` table.
 */
@Dao
interface TripDao {
    /**
     * Observes all trips ordered from latest to earliest by [TripEntity.startDate].
     *
     * @return A [Flow] emitting the full list of [TripEntity] rows on each change.
     */
    @Query("SELECT * FROM trips ORDER BY startDate DESC")
    fun getAllTrips(): Flow<List<TripEntity>>

    /**
     * Fetches a single trip by its primary key.
     *
     * @param id Unique identifier of the trip.
     * @return The matching [TripEntity], or `null` if not found.
     */
    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun getTripById(id: Long): TripEntity?

    /**
     * Observes a single trip by its primary key.
     *
     * @param id Unique identifier of the trip.
     * @return A [Flow] emitting the matching [TripEntity], or `null` when absent or deleted.
     */
    @Query("SELECT * FROM trips WHERE id = :id")
    fun getTripByIdFlow(id: Long): Flow<TripEntity?>

    /**
     * Inserts a new trip or updates an existing one with a matching primary key.
     *
     * @param trip The [TripEntity] to upsert.
     * @return The newly generated row ID if inserted, or `-1L` if an existing row was updated.
     */
    @Upsert
    suspend fun insertTrip(trip: TripEntity): Long

    /**
     * Updates an existing trip row matched by primary key.
     *
     * @param trip The updated [TripEntity] state.
     */
    @Update
    suspend fun updateTrip(trip: TripEntity)

    /**
     * Deletes the specified trip row from the database.
     *
     * @param trip The [TripEntity] to delete.
     */
    @Delete
    suspend fun deleteTrip(trip: TripEntity)

    /**
     * Deletes a trip row by its primary key.
     *
     * @param id Unique identifier of the trip to remove.
     */
    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteTripById(id: Long)

    /**
     * Batch-inserts or updates a list of trips.
     *
     * @param trips The [TripEntity] rows to upsert.
     */
    @Upsert
    suspend fun insertTrips(trips: List<TripEntity>)

    /**
     * Synchronously retrieves all rows in the `trips` table without ordering guarantees.
     *
     * @return Complete snapshot list of all [TripEntity] rows.
     */
    @Query("SELECT * FROM trips")
    suspend fun getAllTripsSync(): List<TripEntity>

    /**
     * Permanently deletes all rows from the `trips` table.
     */
    @Query("DELETE FROM trips")
    suspend fun deleteAll()
}
