package com.zaiki.trippawl.domain.usecase

import com.zaiki.trippawl.domain.model.GroupedTrip
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.Rider
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.countLabel
import com.zaiki.trippawl.domain.model.paymentStatus
import com.zaiki.trippawl.domain.model.sharesToChange
import com.zaiki.trippawl.domain.repository.TripRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** A finished status change. [previous] holds the shares as they were, so it can be undone exactly. */
data class PaymentChange(
    val message: String,
    val previous: List<Trip>
)

/** Marks fares as unpaid, paid or waived. Every function returns null when nothing had to change. */
class ChangePaymentStatusUseCase @Inject constructor(
    private val tripRepository: TripRepository
) {
    suspend fun forGroup(group: GroupedTrip, status: PaymentStatus): PaymentChange? {
        // Lists on screen can be cut off by a row limit, so the riders are read again here.
        val groupId = group.passengerShares.firstOrNull()?.tripGroupId.orEmpty()
        val shares = if (groupId.isBlank()) {
            group.passengerShares
        } else {
            tripRepository.getTripsByGroupId(groupId)
        }
        val changed = shares.sharesToChange(status)
        val subject = if (changed.size < shares.size) {
            "${group.displayTitle} (${changed.size} of ${shares.size} riders)"
        } else {
            group.displayTitle
        }
        return change(changed, status, subject)
    }

    suspend fun forShare(
        share: Trip,
        status: PaymentStatus,
        subject: String = share.riderName
    ): PaymentChange? = change(listOf(share).sharesToChange(status), status, subject)

    /** Clears everything [rider] still owes. */
    suspend fun forRiderBalance(rider: Rider, status: PaymentStatus): PaymentChange? {
        val unpaid = tripRepository.observeTripsForRider(rider.id).first()
            .filter { it.paymentStatus == PaymentStatus.UNPAID }
        return change(unpaid, status, "${countLabel(unpaid.size, "trip")} for ${rider.name}")
    }

    suspend fun undo(change: PaymentChange) = tripRepository.restorePaymentStatus(change.previous)

    private suspend fun change(shares: List<Trip>, status: PaymentStatus, subject: String): PaymentChange? {
        if (shares.isEmpty()) return null
        tripRepository.setPaymentStatus(shares.map { it.id }, status)
        val result = when (status) {
            PaymentStatus.UNPAID -> "marked as unpaid"
            PaymentStatus.PAID -> "marked as paid"
            PaymentStatus.WAIVED -> "waived"
        }
        return PaymentChange(message = "$subject $result.", previous = shares)
    }
}
