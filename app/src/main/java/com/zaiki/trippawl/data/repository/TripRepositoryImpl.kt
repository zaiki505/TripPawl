package com.zaiki.trippawl.data.repository

import androidx.room.withTransaction
import com.zaiki.trippawl.data.local.TripPawlDatabase
import com.zaiki.trippawl.data.local.dao.TripDao
import com.zaiki.trippawl.data.local.entity.TripEntity
import com.zaiki.trippawl.domain.model.DashboardMetrics
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.dueOccurrences
import com.zaiki.trippawl.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_IDS_PER_UPDATE = 900

/**
 * Concrete implementation of [TripRepository] backed by Room's [TripDao].
 */
@Singleton
class TripRepositoryImpl @Inject constructor(
    private val database: TripPawlDatabase,
    private val tripDao: TripDao
) : TripRepository {

    override fun observeRecentTrips(limit: Int): Flow<List<Trip>> =
        tripDao.observeRecentTripsWithRider(limit).map { list -> list.map { it.toDomainModel() } }

    override fun observeAllTrips(): Flow<List<Trip>> =
        tripDao.observeAllTripsWithRider().map { list -> list.map { it.toDomainModel() } }

    override fun observeTripsForRider(riderId: Long): Flow<List<Trip>> =
        tripDao.observeTripsForRider(riderId).map { list -> list.map { it.toDomainModel() } }

    override fun observeDashboardMetrics(
        startTimeMillis: Long,
        endTimeMillis: Long
    ): Flow<DashboardMetrics> = tripDao.observeDashboardMetrics(startTimeMillis, endTimeMillis)

    override suspend fun getTripById(tripId: Long): Trip? =
        tripDao.getTripWithRiderById(tripId)?.toDomainModel()

    override suspend fun getTripsByGroupId(tripGroupId: String): List<Trip> =
        if (tripGroupId.isBlank()) {
            emptyList()
        } else {
            tripDao.getTripsWithRiderByGroupId(tripGroupId).map { it.toDomainModel() }
        }

    override suspend fun insertTrip(trip: Trip): Long =
        tripDao.insertTrip(TripEntity.fromDomainModel(trip))

    override suspend fun updateTrip(trip: Trip) =
        tripDao.updateTrip(TripEntity.fromDomainModel(trip))

    override suspend fun deleteTrip(tripId: Long) =
        tripDao.deleteTripById(tripId)

    override suspend fun deleteTripsByGroupId(tripGroupId: String) {
        if (tripGroupId.isNotBlank()) {
            tripDao.deleteTripsByGroupId(tripGroupId)
        }
    }

    override suspend fun setPaymentStatus(tripIds: List<Long>, status: PaymentStatus) {
        writePaymentStatus(
            tripIds = tripIds,
            isPaid = status != PaymentStatus.UNPAID,
            isWaived = status == PaymentStatus.WAIVED,
            settledDate = if (status == PaymentStatus.UNPAID) null else System.currentTimeMillis()
        )
    }

    override suspend fun restorePaymentStatus(previous: List<Trip>) {
        previous
            .groupBy { Triple(it.isPaid, it.isWaived, it.settledDate) }
            .forEach { (status, shares) ->
                val (isPaid, isWaived, settledDate) = status
                writePaymentStatus(shares.map { it.id }, isPaid, isWaived, settledDate)
            }
    }

    private suspend fun writePaymentStatus(
        tripIds: List<Long>,
        isPaid: Boolean,
        isWaived: Boolean,
        settledDate: Long?
    ) {
        // Older Android versions allow at most 999 values in one SQL statement.
        tripIds.chunked(MAX_IDS_PER_UPDATE).forEach { ids ->
            tripDao.updatePaymentStatus(ids, isPaid, isWaived, settledDate)
        }
    }

    override fun observeNextRecurringTripDate(): Flow<Long?> = tripDao.observeNextOccurrenceDate()

    // One transaction, so a trip cannot be logged twice by the app and its background work, and a
    // schedule cannot get lost when Android stops the app halfway.
    override suspend fun processDueRecurringTrips(nowMillis: Long): List<Trip> = database.withTransaction {
        tripDao.getDueRecurringTripsWithRider(nowMillis)
            .map { it.toDomainModel() }
            .groupBy { trip -> trip.tripGroupId.ifBlank { "single_${trip.id}" } }
            .values
            .flatMap { shares ->
                val newShares = shares.dueOccurrences(nowMillis) { date ->
                    "grp_rec_${date}_${UUID.randomUUID().toString().take(8)}"
                }
                // The schedule moves on to the newest ride. A series that is over stops repeating.
                shares.forEach { share ->
                    tripDao.updateTripRecurrenceNextDate(
                        tripId = share.id,
                        isRecurring = newShares.isNotEmpty(),
                        nextOccurrenceDate = null
                    )
                }
                newShares.forEach { tripDao.insertTrip(TripEntity.fromDomainModel(it)) }
                newShares
            }
    }
}
