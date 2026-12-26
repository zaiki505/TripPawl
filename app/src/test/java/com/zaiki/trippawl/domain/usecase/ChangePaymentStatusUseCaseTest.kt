package com.zaiki.trippawl.domain.usecase

import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.Rider
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.TripFilter
import com.zaiki.trippawl.domain.model.groupByTripSession
import com.zaiki.trippawl.domain.model.paymentStatus
import com.zaiki.trippawl.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.lang.reflect.Proxy

class ChangePaymentStatusUseCaseTest {

    @Test
    fun `waiving a trip keeps the riders who already paid`() = runTest {
        val repository = FakeTripRepository(share(1, PaymentStatus.PAID), share(2, PaymentStatus.UNPAID))

        val change = ChangePaymentStatusUseCase(repository).forGroup(repository.group(), PaymentStatus.WAIVED)

        assertEquals(listOf(PaymentStatus.PAID, PaymentStatus.WAIVED), repository.statuses())
        assertEquals("Campus Run (1 of 2 riders) waived.", change?.message)
    }

    @Test
    fun `marking a trip as paid keeps the riders who were waived`() = runTest {
        val repository = FakeTripRepository(share(1, PaymentStatus.WAIVED), share(2, PaymentStatus.UNPAID))

        ChangePaymentStatusUseCase(repository).forGroup(repository.group(), PaymentStatus.PAID)

        assertEquals(listOf(PaymentStatus.WAIVED, PaymentStatus.PAID), repository.statuses())
    }

    @Test
    fun `a fully settled trip can be corrected for everybody`() = runTest {
        val repository = FakeTripRepository(share(1, PaymentStatus.PAID), share(2, PaymentStatus.WAIVED))

        ChangePaymentStatusUseCase(repository).forGroup(repository.group(), PaymentStatus.UNPAID)

        assertEquals(listOf(PaymentStatus.UNPAID, PaymentStatus.UNPAID), repository.statuses())
    }

    @Test
    fun `choosing the status a trip already shows changes nothing`() = runTest {
        // Paid and waived riders together show as paid.
        val repository = FakeTripRepository(share(1, PaymentStatus.PAID), share(2, PaymentStatus.WAIVED))

        assertNull(ChangePaymentStatusUseCase(repository).forGroup(repository.group(), PaymentStatus.PAID))
        assertEquals(listOf(PaymentStatus.PAID, PaymentStatus.WAIVED), repository.statuses())
    }

    @Test
    fun `waiving a balance only touches unpaid trips and undo restores them exactly`() = runTest {
        val before = listOf(
            share(1, PaymentStatus.PAID),
            share(2, PaymentStatus.UNPAID),
            share(3, PaymentStatus.UNPAID)
        )
        val repository = FakeTripRepository(*before.toTypedArray())
        val useCase = ChangePaymentStatusUseCase(repository)

        val change = useCase.forRiderBalance(Rider(id = 1, name = "Mei", phone = null), PaymentStatus.WAIVED)

        assertEquals(
            listOf(PaymentStatus.PAID, PaymentStatus.WAIVED, PaymentStatus.WAIVED),
            repository.statuses()
        )
        assertEquals("2 trips for Mei waived.", change?.message)

        useCase.undo(requireNotNull(change))
        assertEquals(before, repository.trips)
    }

    @Test
    fun `waived shares are settled but never count as received`() {
        fun groupOf(vararg statuses: PaymentStatus) =
            statuses.mapIndexed { index, status -> share(index + 1L, status) }.groupByTripSession().single()

        val partlyWaived = groupOf(PaymentStatus.PAID, PaymentStatus.WAIVED, PaymentStatus.WAIVED)
        assertEquals(partlyWaived.passengerShares.first().calculatedFare, partlyWaived.receivedTotalFare, 0.001)
        assertEquals(true, partlyWaived.isSettledWithWaivedShares)
        assertEquals(false, groupOf(PaymentStatus.WAIVED, PaymentStatus.WAIVED).isSettledWithWaivedShares)
        assertEquals(false, groupOf(PaymentStatus.UNPAID, PaymentStatus.WAIVED).isSettledWithWaivedShares)
        assertEquals(false, groupOf(PaymentStatus.PAID, PaymentStatus.PAID).isSettledWithWaivedShares)
    }

    @Test
    fun `each trip is under exactly one status filter`() {
        fun filtersFor(vararg statuses: PaymentStatus): List<TripFilter> {
            val group = statuses.mapIndexed { index, status -> share(index + 1L, status) }
                .groupByTripSession()
                .single()
            return TripFilter.entries.filter { it.matches(group) }
        }

        assertEquals(
            listOf(TripFilter.ALL, TripFilter.WAIVED_ONLY),
            filtersFor(PaymentStatus.WAIVED, PaymentStatus.WAIVED)
        )
        assertEquals(
            listOf(TripFilter.ALL, TripFilter.PAID_ONLY),
            filtersFor(PaymentStatus.PAID, PaymentStatus.WAIVED)
        )
        assertEquals(
            listOf(TripFilter.ALL, TripFilter.UNPAID_ONLY),
            filtersFor(PaymentStatus.UNPAID, PaymentStatus.PAID, PaymentStatus.WAIVED)
        )
    }

    private fun share(id: Long, status: PaymentStatus) = Trip(
        id = id,
        tripGroupId = "group",
        tripName = "Campus Run",
        riderId = id,
        riderName = "Rider $id",
        distanceKm = 8.0,
        isShortTrip = true,
        tollAmount = 0.0,
        calculatedFare = 5.0,
        isPaid = status != PaymentStatus.UNPAID,
        isWaived = status == PaymentStatus.WAIVED,
        tripDate = 1_000L,
        settledDate = if (status == PaymentStatus.UNPAID) null else 2_000L
    )
}

private class FakeTripRepository(vararg shares: Trip) : TripRepository by unusedTripRepository() {
    var trips: List<Trip> = shares.toList()
        private set

    fun statuses() = trips.map { it.paymentStatus }

    fun group() = trips.groupByTripSession().single()

    override fun observeTripsForRider(riderId: Long): Flow<List<Trip>> = flowOf(trips)

    override suspend fun getTripsByGroupId(tripGroupId: String): List<Trip> = trips

    override suspend fun setPaymentStatus(tripIds: List<Long>, status: PaymentStatus) {
        trips = trips.map { trip ->
            if (trip.id !in tripIds) return@map trip
            trip.copy(
                isPaid = status != PaymentStatus.UNPAID,
                isWaived = status == PaymentStatus.WAIVED,
                settledDate = if (status == PaymentStatus.UNPAID) null else 9_000L
            )
        }
    }

    override suspend fun restorePaymentStatus(previous: List<Trip>) {
        val previousById = previous.associateBy { it.id }
        trips = trips.map { previousById[it.id] ?: it }
    }
}

/** Fails loudly if the code under test starts using a function the fake does not provide. */
private fun unusedTripRepository(): TripRepository = Proxy.newProxyInstance(
    TripRepository::class.java.classLoader,
    arrayOf(TripRepository::class.java)
) { _, method, _ -> error("Unexpected call to ${method.name}") } as TripRepository
