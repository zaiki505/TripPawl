package com.zaiki.trippawl.domain.repository

import com.zaiki.trippawl.domain.model.DashboardMetrics
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.Trip
import kotlinx.coroutines.flow.Flow

/**
 * Repository contract for logging, querying, updating, and settling carpool trips.
 */
interface TripRepository {
    fun observeRecentTrips(limit: Int = 20): Flow<List<Trip>>
    fun observeAllTrips(): Flow<List<Trip>>
    fun observeTripsForRider(riderId: Long): Flow<List<Trip>>
    fun observeDashboardMetrics(startTimeMillis: Long, endTimeMillis: Long): Flow<DashboardMetrics>
    suspend fun getTripById(tripId: Long): Trip?
    suspend fun getTripsByGroupId(tripGroupId: String): List<Trip>
    suspend fun insertTrip(trip: Trip): Long
    suspend fun updateTrip(trip: Trip)
    suspend fun deleteTrip(tripId: Long)
    suspend fun deleteTripsByGroupId(tripGroupId: String)
    suspend fun setPaymentStatus(tripIds: List<Long>, status: PaymentStatus)
    /** Puts each share back to the payment status and settled date it has in [previous]. */
    suspend fun restorePaymentStatus(previous: List<Trip>)
    /** When the next repeating trip comes due, or null when none repeats. */
    fun observeNextRecurringTripDate(): Flow<Long?>
    /** Logs every repeating trip that came due and returns the new shares. */
    suspend fun processDueRecurringTrips(nowMillis: Long = System.currentTimeMillis()): List<Trip>
}
