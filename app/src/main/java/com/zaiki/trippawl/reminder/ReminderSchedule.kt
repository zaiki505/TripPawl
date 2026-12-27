package com.zaiki.trippawl.reminder

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Reminders wait for this time of day, so they never arrive in the middle of the night. */
private val ReminderTime: LocalTime = LocalTime.of(10, 0)

/** Whole days are compared, so a reminder that arrived late does not push the next one later. */
internal fun isReminderDue(lastReminder: ZonedDateTime, intervalDays: Int, now: ZonedDateTime): Boolean =
    now.toLocalDate() >= dueDate(lastReminder, intervalDays, now)

/** When to check next. An overdue reminder waits for the next [ReminderTime]. */
internal fun nextReminderCheck(
    lastReminder: ZonedDateTime,
    intervalDays: Int,
    now: ZonedDateTime
): ZonedDateTime {
    val today = now.toLocalDate()
    val firstPossibleDay = if (now.toLocalTime() < ReminderTime) today else today.plusDays(1)
    return maxOf(firstPossibleDay, dueDate(lastReminder, intervalDays, now))
        .atTime(ReminderTime)
        .atZone(now.zone)
}

private fun dueDate(lastReminder: ZonedDateTime, intervalDays: Int, now: ZonedDateTime): LocalDate {
    // A phone whose clock was once set ahead would otherwise stay silent until that date.
    val last = minOf(lastReminder.withZoneSameInstant(now.zone), now)
    return last.toLocalDate().plusDays(intervalDays.toLong())
}
