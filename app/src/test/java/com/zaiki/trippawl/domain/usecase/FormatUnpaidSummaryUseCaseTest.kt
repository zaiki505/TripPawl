package com.zaiki.trippawl.domain.usecase

import com.zaiki.trippawl.domain.model.PricingSettings
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.groupByTripSession
import com.zaiki.trippawl.domain.repository.SettingsRepository
import com.zaiki.trippawl.domain.repository.TripRepository
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUnpaidSummaryUseCaseTest {

    @Test
    fun `lists who owes what, biggest first, without paid or waived shares`() = runTest {
        val summary = useCase(
            share(rider = 1, name = "Aiman", fare = 5.0),
            share(rider = 2, name = "Sarah", fare = 4.0, group = "b"),
            share(rider = 2, name = "Sarah", fare = 6.5, group = "c"),
            share(rider = 3, name = "Danish", fare = 9.0, isPaid = true),
            share(rider = 1, name = "Aiman", fare = 7.0, isPaid = true, isWaived = true)
        ).forAllTrips()

        assertEquals(
            """
            Carpool payments still open:

            • Sarah: RM 10.50 (2 trips)
            • Aiman: RM 5.00 (1 trip)

            Total: RM 15.50

            Generated via TripPawl
            """.trimIndent(),
            summary
        )
    }

    @Test
    fun `one trip names the trip and skips a total for a single rider`() = runTest {
        val shares = arrayOf(
            share(rider = 1, name = "Aiman", fare = 5.0),
            share(rider = 2, name = "Sarah", fare = 5.0, isPaid = true)
        )
        assertEquals(
            """
            Still open for Monday Class on 26 Dec 2026:

            • Aiman: RM 5.00

            Generated via TripPawl
            """.trimIndent(),
            useCase(*shares).forTrip(shares.toList().groupByTripSession().single())
        )
    }

    private fun useCase(vararg shares: Trip) = FormatUnpaidSummaryUseCase(
        tripRepository = object : TripRepository by unused() {
            override fun observeAllTrips(): Flow<List<Trip>> = flowOf(shares.toList())
        },
        settingsRepository = object : SettingsRepository by unused() {
            override val settingsFlow: Flow<PricingSettings> = flowOf(PricingSettings())
        }
    )

    private inline fun <reified T : Any> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java)
    ) { _, method, _ -> error("${method.name} is not used in this test") } as T

    private fun share(
        rider: Long,
        name: String,
        fare: Double,
        group: String = "a",
        isPaid: Boolean = false,
        isWaived: Boolean = false
    ) = Trip(
        tripGroupId = group,
        tripName = "Monday Class",
        riderId = rider,
        riderName = name,
        distanceKm = 8.0,
        isShortTrip = true,
        tollAmount = 0.0,
        calculatedFare = fare,
        isPaid = isPaid,
        isWaived = isWaived,
        tripDate = LocalDate.of(2026, 12, 26).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    )
}
