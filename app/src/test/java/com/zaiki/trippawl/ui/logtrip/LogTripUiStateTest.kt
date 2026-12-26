package com.zaiki.trippawl.ui.logtrip

import com.zaiki.trippawl.domain.model.FareCalculationResult
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.Rider
import com.zaiki.trippawl.domain.model.Trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogTripUiStateTest {

    private val aiman = Rider(id = 1L, name = "Aiman")
    private val siti = Rider(id = 2L, name = "Siti")

    private fun stateOf(form: LogTripFormState, share: Double = 5.0) = LogTripUiState(
        form = form,
        savedRiders = listOf(aiman, siti),
        liveFareResult = FareCalculationResult(riderShare = share)
    )

    @Test
    fun `no rider is on the trip until one is selected or typed`() {
        assertFalse(stateOf(LogTripFormState()).hasAnyRider)
        assertFalse(stateOf(LogTripFormState(riderNameInput = "   ")).hasAnyRider)
        assertTrue(stateOf(LogTripFormState(selectedRiderIds = setOf(1L))).hasAnyRider)
        assertTrue(stateOf(LogTripFormState(riderNameInput = "Mei")).hasAnyRider)
    }

    @Test
    fun `typed name is trimmed and ignored when that rider is already selected`() {
        assertEquals("Mei", stateOf(LogTripFormState(riderNameInput = " Mei ")).pendingNewRiderName)
        assertNull(
            stateOf(LogTripFormState(selectedRiderIds = setOf(1L), riderNameInput = "aiman")).pendingNewRiderName
        )
        assertEquals(
            "Aiman",
            stateOf(LogTripFormState(selectedRiderIds = setOf(2L), riderNameInput = "Aiman")).pendingNewRiderName
        )
    }

    @Test
    fun `new rider is charged together with the selected riders`() {
        val state = stateOf(LogTripFormState(selectedRiderIds = setOf(1L, 2L), riderNameInput = "Mei"))
        assertEquals(15.0, state.totalYouWillCollect, 0.001)
    }

    @Test
    fun `total adds up a separate fare for each rider`() {
        val state = stateOf(
            LogTripFormState(
                selectedRiderIds = setOf(1L, 2L),
                isCustomSplitOverride = true,
                customFarePerRiderInput = "4",
                customRiderFareMap = mapOf(2L to "10")
            )
        )
        assertEquals(14.0, state.totalYouWillCollect, 0.001)
    }

    @Test
    fun `waived trip collects nothing`() {
        val state = stateOf(LogTripFormState(selectedRiderIds = setOf(1L), isWaived = true))
        assertEquals(0.0, state.totalYouWillCollect, 0.0)
    }

    @Test
    fun `editing a mixed trip leaves waived riders out of the total`() {
        val form = editing(PaymentStatus.PAID, PaymentStatus.UNPAID, PaymentStatus.WAIVED)
        val state = stateOf(form)
        assertEquals(10.0, state.totalYouWillCollect, 0.001)
        assertEquals("1 paid · 1 unpaid · 1 waived", state.paymentSummaryLabel)
        assertTrue(state.mixedStatusHint!!.contains("still owe"))

        val waivedRest = stateOf(form.copy(isPaid = true, isWaived = true))
        assertEquals(PaymentStatus.PAID, waivedRest.statusAfterSave(1L))
        assertEquals(PaymentStatus.WAIVED, waivedRest.statusAfterSave(2L))
        assertEquals(5.0, waivedRest.totalYouWillCollect, 0.001)
        assertFalse(waivedRest.isFreeForEveryone)
    }

    @Test
    fun `a rider added to an edited trip gets the chosen status`() {
        val form = editing(PaymentStatus.PAID, PaymentStatus.UNPAID).copy(riderNameInput = "Mei")
        assertEquals("1 paid · 2 unpaid", stateOf(form).paymentSummaryLabel)
        assertEquals("1 paid · 2 waived", stateOf(form.copy(isPaid = true, isWaived = true)).paymentSummaryLabel)
    }

    @Test
    fun `a trip whose riders agree has one status and no hint`() {
        val state = stateOf(editing(PaymentStatus.WAIVED, PaymentStatus.WAIVED).copy(isPaid = true, isWaived = true))
        assertEquals("Waived (Free Ride)", state.paymentSummaryLabel)
        assertEquals(0.0, state.totalYouWillCollect, 0.0)
        assertNull(state.mixedStatusHint)
    }

    private fun editing(vararg statuses: PaymentStatus): LogTripFormState {
        val shares = statuses.mapIndexed { index, status ->
            Trip(
                id = index + 10L,
                riderId = index + 1L,
                riderName = "Rider ${index + 1}",
                distanceKm = 10.0,
                isShortTrip = false,
                tollAmount = 0.0,
                calculatedFare = 5.0,
                isPaid = status != PaymentStatus.UNPAID,
                isWaived = status == PaymentStatus.WAIVED
            )
        }
        return LogTripFormState(
            editingTripId = 10L,
            existingGroupTrips = shares,
            selectedRiderIds = shares.map { it.riderId }.toSet()
        )
    }

    @Test
    fun `deletion warning names everyone who loses a record`() {
        assertFalse(tripDeletionWarning(listOf("Aiman")).contains("Aiman"))
        assertTrue(tripDeletionWarning(listOf("Aiman", "Siti", "Mei")).contains("for Aiman, Siti and Mei"))
    }
}
