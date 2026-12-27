package com.zaiki.trippawl.domain.model

/** What one rider still owes across several trips. */
data class RiderDebt(val riderName: String, val amount: Double, val tripCount: Int)

/** Everyone who still owes for these shares, biggest amount first. Paid and waived shares are skipped. */
fun List<Trip>.unpaidByRider(): List<RiderDebt> = filter { !it.isPaid }
    .groupBy { it.riderId }
    .map { (_, shares) ->
        RiderDebt(
            riderName = shares.first().riderName,
            amount = shares.sumOf { it.calculatedFare },
            tripCount = shares.size
        )
    }
    .sortedByDescending { it.amount }
