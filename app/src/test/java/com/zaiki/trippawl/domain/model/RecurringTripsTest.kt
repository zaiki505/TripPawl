package com.zaiki.trippawl.domain.model

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringTripsTest {

    private fun at(day: Int, hour: Int = 8) =
        LocalDateTime.of(2026, 11, 1, hour, 0).plusDays(day - 1L).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun series(
        next: Long? = at(2),
        end: Long? = null,
        unit: RecurrenceUnit = RecurrenceUnit.DAYS,
        riders: Int = 2
    ) = (1L..riders).map { rider ->
        Trip(
            id = rider,
            tripGroupId = "first",
            riderId = rider,
            riderName = "Rider $rider",
            distanceKm = 8.0,
            isShortTrip = true,
            tollAmount = 0.0,
            calculatedFare = 3.0,
            isPaid = true,
            isWaived = rider == 1L,
            settledDate = at(1),
            tripDate = at(1),
            arrivalDate = at(1, hour = 9),
            isRecurring = true,
            recurrenceUnit = unit,
            nextOccurrenceDate = next,
            recurrenceEndDate = end
        )
    }

    private fun List<Trip>.due(now: Long) = dueOccurrences(now) { "ride_$it" }

    @Test
    fun `nothing is logged before the trip is due`() {
        assertTrue(series().due(at(2) - 1).isEmpty())
    }

    @Test
    fun `a due ride is logged for every rider, unpaid and at its scheduled time`() {
        val rides = series().due(now = at(2, hour = 20))

        assertEquals(listOf(1L, 2L), rides.map { it.riderId })
        rides.forEach {
            assertEquals(0L, it.id)
            assertEquals("ride_${at(2)}", it.tripGroupId)
            assertEquals(at(2), it.tripDate)
            assertEquals(at(2, hour = 9), it.arrivalDate)
            assertEquals(PaymentStatus.UNPAID, it.paymentStatus)
            assertNull(it.settledDate)
            assertTrue(it.isRecurring)
            assertEquals(at(3), it.nextOccurrenceDate)
        }
    }

    @Test
    fun `missed rides are all logged and only the last one carries the schedule on`() {
        val rides = series(riders = 1).due(now = at(4))

        assertEquals(listOf(at(2), at(3), at(4)), rides.map { it.tripDate })
        assertEquals(listOf(null, null, at(5)), rides.map { it.nextOccurrenceDate })
        assertTrue(rides.all { it.isRecurring })
    }

    @Test
    fun `a long absence logs a limited number of rides but keeps the schedule`() {
        val rides = series(riders = 1).due(now = at(25))

        assertEquals(MAX_CATCH_UP_TRIPS, rides.size)
        assertEquals(at(26), rides.last().nextOccurrenceDate)
        assertTrue(rides.last().isRecurring)
    }

    @Test
    fun `the last ride before the end date stops the series`() {
        val rides = series(end = at(3), riders = 1).due(now = at(10))

        assertEquals(listOf(at(2), at(3)), rides.map { it.tripDate })
        assertNull(rides.last().nextOccurrenceDate)
        assertFalse(rides.last().isRecurring)
    }

    @Test
    fun `a series that is over or does not repeat logs nothing`() {
        assertTrue(series(end = at(1)).due(at(10)).isEmpty())
        assertTrue(series(unit = RecurrenceUnit.NONE).due(at(10)).isEmpty())
        assertTrue(series(next = null).due(at(10)).isEmpty())
    }
}
