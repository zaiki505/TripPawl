package com.zaiki.trippawl.domain.usecase

import com.zaiki.trippawl.domain.model.GroupedTrip
import com.zaiki.trippawl.domain.model.RiderDebt
import com.zaiki.trippawl.domain.model.countLabel
import com.zaiki.trippawl.domain.model.formatMoney
import com.zaiki.trippawl.domain.model.unpaidByRider
import com.zaiki.trippawl.domain.repository.SettingsRepository
import com.zaiki.trippawl.domain.repository.TripRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Plain text that lists who still owes what, to send to a carpool group chat.
 *
 * [FormatShareSummaryUseCase] writes the message for a single rider instead.
 */
class FormatUnpaidSummaryUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend fun forAllTrips(): String = summary(
        title = "Carpool payments still open:",
        debts = tripRepository.observeAllTrips().first().unpaidByRider(),
        describe = { " (${countLabel(it.tripCount, "trip")})" }
    )

    suspend fun forTrip(group: GroupedTrip): String {
        val date = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(group.tripDate))
        val name = group.tripName.trim().ifEmpty { "our trip" }
        return summary(
            title = "Still open for $name on $date:",
            debts = group.passengerShares.unpaidByRider()
        )
    }

    private suspend fun summary(
        title: String,
        debts: List<RiderDebt>,
        describe: (RiderDebt) -> String = { "" }
    ): String {
        val currency = settingsRepository.settingsFlow.first().currencySymbol
        return buildString {
            appendLine(title)
            appendLine()
            debts.forEach { appendLine("• ${it.riderName}: ${formatMoney(currency, it.amount)}${describe(it)}") }
            if (debts.size > 1) {
                appendLine()
                appendLine("Total: ${formatMoney(currency, debts.sumOf { it.amount })}")
            }
            appendLine()
            append("Generated via TripPawl")
        }
    }
}
