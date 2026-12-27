package com.zaiki.trippawl.domain.model

/** Keeps a repeating trip with a mistyped old date from filling the history with hundreds of rides. */
internal const val MAX_CATCH_UP_TRIPS = 12

/**
 * The rides of one repeating trip that came due by [nowMillis], as new unpaid shares to save.
 *
 * Receives every rider's share of the latest ride. The last ride returned carries the date of the
 * one after it, so exactly one ride per series is waiting at any time. Empty when the series is over.
 */
internal fun List<Trip>.dueOccurrences(nowMillis: Long, newGroupId: (dateMillis: Long) -> String): List<Trip> {
    val latest = firstOrNull() ?: return emptyList()
    if (!latest.isRecurring || latest.recurrenceUnit == RecurrenceUnit.NONE) return emptyList()

    val interval = latest.recurrenceInterval.coerceAtLeast(1)
    val endDate = latest.recurrenceEndDate
    val schedule = generateSequence(latest.nextOccurrenceDate) {
        computeNextOccurrenceMillis(it, interval, latest.recurrenceUnit)
    }.takeWhile { endDate == null || it <= endDate }

    val dueDates = schedule.takeWhile { it <= nowMillis }.take(MAX_CATCH_UP_TRIPS).toList()
    val nextDate = schedule.firstOrNull { it > nowMillis }
    val duration = latest.arrivalDate?.minus(latest.tripDate)?.takeIf { it > 0L }

    return dueDates.flatMap { date ->
        val groupId = newGroupId(date)
        val isLast = date == dueDates.last()
        map { share ->
            share.copy(
                id = 0L,
                tripGroupId = groupId,
                tripDate = date,
                arrivalDate = duration?.let { date + it },
                // Waiving or paying one ride does not settle the ones after it.
                isPaid = false,
                isWaived = false,
                settledDate = null,
                isRecurring = !isLast || nextDate != null,
                recurrenceInterval = interval,
                nextOccurrenceDate = nextDate.takeIf { isLast }
            )
        }
    }
}
