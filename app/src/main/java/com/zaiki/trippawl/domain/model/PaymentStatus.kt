package com.zaiki.trippawl.domain.model

enum class PaymentStatus(val label: String) {
    UNPAID("Unpaid"),
    PAID("Paid"),
    WAIVED("Waived")
}

val Trip.paymentStatus: PaymentStatus
    get() = when {
        isWaived -> PaymentStatus.WAIVED
        isPaid -> PaymentStatus.PAID
        else -> PaymentStatus.UNPAID
    }

/** One status for a whole trip: unpaid while anybody still owes, waived only when nobody paid. */
fun List<Trip>.sharedPaymentStatus(): PaymentStatus = when {
    isEmpty() || any { it.paymentStatus == PaymentStatus.UNPAID } -> PaymentStatus.UNPAID
    all { it.paymentStatus == PaymentStatus.WAIVED } -> PaymentStatus.WAIVED
    else -> PaymentStatus.PAID
}

/** Reads "Paid" when every rider has the same status, or "1 paid · 2 waived" when they differ. */
fun List<PaymentStatus>.summaryLabel(): String =
    distinct().singleOrNull()?.label
        ?: listOf(PaymentStatus.PAID, PaymentStatus.UNPAID, PaymentStatus.WAIVED)
            .filter { it in this }
            .joinToString(" · ") { status -> "${count { it == status }} ${status.label.lowercase()}" }

/**
 * The shares that change when a whole trip is set to [target].
 *
 * While somebody still owes, only the unpaid shares change, so waiving the rest of a trip never erases
 * a payment that was already collected. Once everybody is settled, the choice corrects all of them.
 */
fun List<Trip>.sharesToChange(target: PaymentStatus): List<Trip> {
    val current = sharedPaymentStatus()
    return when {
        current == target -> emptyList()
        current == PaymentStatus.UNPAID -> filter { it.paymentStatus == PaymentStatus.UNPAID }
        else -> filter { it.paymentStatus != target }
    }
}
