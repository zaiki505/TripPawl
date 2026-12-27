package com.zaiki.trippawl.reminder

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderScheduleTest {

    private val zone = ZoneId.of("Asia/Kuala_Lumpur")

    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone)

    @Test
    fun `the next reminder comes a full interval later at ten`() {
        assertEquals(at(8, 10), nextReminderCheck(lastReminder = at(1, 10), intervalDays = 7, now = at(1, 10)))
        assertFalse(isReminderDue(at(1, 10), 7, at(7, 23)))
        assertTrue(isReminderDue(at(1, 10), 7, at(8, 10)))
    }

    @Test
    fun `a late reminder does not push the next one later in the day`() {
        assertEquals(at(8, 10), nextReminderCheck(at(1, 22), 7, at(1, 22)))
        assertTrue(isReminderDue(at(1, 22), 7, at(8, 10)))
    }

    @Test
    fun `an overdue reminder waits for the next morning instead of the middle of the night`() {
        assertEquals(at(20, 10), nextReminderCheck(at(1, 10), 7, at(20, 3)))
        assertEquals(at(21, 10), nextReminderCheck(at(1, 10), 7, at(20, 10)))
        assertEquals(at(21, 10), nextReminderCheck(at(1, 10), 7, at(20, 18)))
    }

    @Test
    fun `a last reminder in the future counts as now`() {
        assertEquals(at(8, 10), nextReminderCheck(at(1, 9).plusYears(5), 7, at(1, 9)))
    }

    @Test
    fun `it stays at ten when the clocks change`() {
        val before = ZonedDateTime.of(2026, 3, 27, 10, 0, 0, 0, ZoneId.of("Europe/Berlin"))
        val next = nextReminderCheck(before, 7, before)
        assertEquals(10, next.hour)
        assertEquals(167, Duration.between(before, next).toHours())
    }
}
