package com.zaiki.trippawl.data.repository

import com.zaiki.trippawl.data.local.dao.TripDao
import com.zaiki.trippawl.data.local.entity.TripEntity
import com.zaiki.trippawl.domain.model.DashboardMetrics
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.RecurrenceUnit
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.computeNextOccurrenceMillis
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

    override suspend fun processDueRecurringTrips(nowMillis: Long): Int {
        val dueRows = tripDao.getDueRecurringTripsWithRider(nowMillis).map { it.toDomainModel() }
        if (dueRows.isEmpty()) return 0

        val dueGroups = dueRows.groupBy { trip ->
            trip.tripGroupId.takeIf { it.isNotBlank() } ?: "single_${trip.id}"
        }
        var spawnedGroupsCount = 0

        for ((_, shares) in dueGroups) {
            val first = shares.firstOrNull() ?: continue
            val unit = first.recurrenceUnit
            val interval = first.recurrenceInterval.coerceAtLeast(1)
            val endDate = first.recurrenceEndDate

            if (!first.isRecurring || unit == RecurrenceUnit.NONE) {
                shares.forEach { share ->
                    tripDao.updateTripRecurrenceNextDate(share.id, isRecurring = false, nextOccurrenceDate = null)
                }
                continue
            }

            var currentOccurrenceMillis = first.nextOccurrenceDate ?: continue
            if (endDate != null && currentOccurrenceMillis > endDate) {
                shares.forEach { share ->
                    tripDao.updateTripRecurrenceNextDate(share.id, isRecurring = false, nextOccurrenceDate = null)
                }
                continue
            }

            // Clear the old template's pending nextOccurrenceDate so only the newest spawned occurrence schedules the next one
            shares.forEach { share ->
                tripDao.updateTripRecurrenceNextDate(share.id, isRecurring = true, nextOccurrenceDate = null)
            }

            var safetyCounter = 0

            while (currentOccurrenceMillis <= nowMillis && safetyCounter < 12) {
                safetyCounter++
                val nextFollowingMillis = computeNextOccurrenceMillis(
                    fromMillis = currentOccurrenceMillis,
                    interval = interval,
                    unit = unit
                )
                val isNextPastEnd = endDate != null && nextFollowingMillis != null && nextFollowingMillis > endDate
                val scheduledNext = if (isNextPastEnd) null else nextFollowingMillis
                val isLastCatchup = scheduledNext == null || scheduledNext > nowMillis
                val newGroupId = "grp_rec_${currentOccurrenceMillis}_${UUID.randomUUID().toString().take(8)}"
                val durationDelta = if (first.arrivalDate != null && first.arrivalDate > first.tripDate) {
                    first.arrivalDate - first.tripDate
                } else {
                    null
                }

                shares.forEach { templateShare ->
                    val spawned = templateShare.copy(
                        id = 0L,
                        tripGroupId = newGroupId,
                        tripDate = currentOccurrenceMillis,
                        arrivalDate = durationDelta?.let { currentOccurrenceMillis + it },
                        // Waiving or paying one ride does not settle the ones after it.
                        isPaid = false,
                        isWaived = false,
                        settledDate = null,
                        isRecurring = !isNextPastEnd,
                        recurrenceInterval = interval,
                        recurrenceUnit = unit,
                        nextOccurrenceDate = if (isLastCatchup) scheduledNext else null,
                        recurrenceEndDate = endDate
                    )
                    tripDao.insertTrip(TripEntity.fromDomainModel(spawned))
                }
                spawnedGroupsCount++

                if (scheduledNext == null) break
                currentOccurrenceMillis = scheduledNext
            }
        }

        return spawnedGroupsCount
    }
}
