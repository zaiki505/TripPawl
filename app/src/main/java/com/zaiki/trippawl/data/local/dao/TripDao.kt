package com.zaiki.trippawl.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.zaiki.trippawl.data.local.entity.TripEntity
import com.zaiki.trippawl.data.local.entity.TripWithRider
import com.zaiki.trippawl.domain.model.DashboardMetrics
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [TripEntity] operations, grouped trip queries, and dashboard aggregations.
 */
@Dao
interface TripDao {

    @Transaction
    @Query("SELECT * FROM trips ORDER BY tripDate DESC, id DESC LIMIT :limit")
    fun observeRecentTripsWithRider(limit: Int = 20): Flow<List<TripWithRider>>

    @Transaction
    @Query("SELECT * FROM trips ORDER BY tripDate DESC, id DESC")
    fun observeAllTripsWithRider(): Flow<List<TripWithRider>>

    @Transaction
    @Query("SELECT * FROM trips WHERE riderId = :riderId ORDER BY tripDate DESC, id DESC")
    fun observeTripsForRider(riderId: Long): Flow<List<TripWithRider>>

    @Query(
        """
        SELECT 
            COALESCE(SUM(CASE WHEN isPaid = 0 AND isWaived = 0 THEN calculatedFare ELSE 0.0 END), 0.0) AS totalUncollectedDebt,
            COALESCE(
                (SELECT SUM(groupFuel) FROM (
                    SELECT MAX(fuelCost) AS groupFuel
                    FROM trips
                    WHERE tripDate >= :startTimeMillis AND tripDate <= :endTimeMillis
                    GROUP BY CASE WHEN tripGroupId != '' THEN tripGroupId ELSE CAST(id AS TEXT) END
                )),
                0.0
            ) AS totalFuelSpentCurrentMonth,
            COALESCE(SUM(CASE WHEN isPaid = 1 AND isWaived = 0 AND tripDate >= :startTimeMillis AND tripDate <= :endTimeMillis THEN calculatedFare ELSE 0.0 END), 0.0) AS totalSettledPayments,
            COUNT(CASE WHEN isPaid = 0 AND isWaived = 0 THEN 1 END) AS unpaidTripCount,
            COUNT(DISTINCT CASE WHEN tripDate >= :startTimeMillis AND tripDate <= :endTimeMillis THEN (CASE WHEN tripGroupId != '' THEN tripGroupId ELSE CAST(id AS TEXT) END) END) AS currentMonthTripCount,
            COUNT(CASE WHEN isPaid = 1 AND isWaived = 0 AND tripDate >= :startTimeMillis AND tripDate <= :endTimeMillis THEN 1 END) AS settledTripCount,
            COALESCE(SUM(CASE WHEN isWaived = 1 AND tripDate >= :startTimeMillis AND tripDate <= :endTimeMillis THEN calculatedFare ELSE 0.0 END), 0.0) AS totalWaivedAmount,
            COUNT(CASE WHEN isWaived = 1 AND tripDate >= :startTimeMillis AND tripDate <= :endTimeMillis THEN 1 END) AS waivedTripCount
        FROM trips
        """
    )
    fun observeDashboardMetrics(startTimeMillis: Long, endTimeMillis: Long): Flow<DashboardMetrics>

    @Transaction
    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    suspend fun getTripWithRiderById(tripId: Long): TripWithRider?

    @Transaction
    @Query("SELECT * FROM trips WHERE tripGroupId = :tripGroupId ORDER BY id ASC")
    suspend fun getTripsWithRiderByGroupId(tripGroupId: String): List<TripWithRider>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: TripEntity): Long

    @Update
    suspend fun updateTrip(trip: TripEntity)

    @Query("DELETE FROM trips WHERE id = :tripId")
    suspend fun deleteTripById(tripId: Long)

    @Query("DELETE FROM trips WHERE tripGroupId = :tripGroupId")
    suspend fun deleteTripsByGroupId(tripGroupId: String)

    /** Callers choose the shares, so a status change can never spill over to other riders on the trip. */
    @Query("UPDATE trips SET isPaid = :isPaid, isWaived = :isWaived, settledDate = :settledDate WHERE id IN (:tripIds)")
    suspend fun updatePaymentStatus(tripIds: List<Long>, isPaid: Boolean, isWaived: Boolean, settledDate: Long?)

    @Transaction
    @Query("SELECT * FROM trips WHERE isRecurring = 1 AND nextOccurrenceDate IS NOT NULL AND nextOccurrenceDate <= :nowMillis ORDER BY nextOccurrenceDate ASC, id ASC")
    suspend fun getDueRecurringTripsWithRider(nowMillis: Long): List<TripWithRider>

    /** Null when no trip repeats. */
    @Query("SELECT MIN(nextOccurrenceDate) FROM trips WHERE isRecurring = 1")
    fun observeNextOccurrenceDate(): Flow<Long?>

    @Transaction
    @Query("SELECT * FROM trips ORDER BY id ASC")
    suspend fun getAllTripsWithRiderOnce(): List<TripWithRider>

    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()

    @Query("UPDATE trips SET isRecurring = :isRecurring, nextOccurrenceDate = :nextOccurrenceDate WHERE id = :tripId")
    suspend fun updateTripRecurrenceNextDate(tripId: Long, isRecurring: Boolean, nextOccurrenceDate: Long?)
}
