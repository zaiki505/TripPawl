package com.zaiki.trippawl.recurring

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zaiki.trippawl.domain.model.GroupedTrip
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.countLabel
import com.zaiki.trippawl.domain.model.formatMoney
import com.zaiki.trippawl.domain.model.groupByTripSession
import com.zaiki.trippawl.domain.repository.SettingsRepository
import com.zaiki.trippawl.notification.openAppIntent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Says which trips were logged without the driver, who may have to correct a ride that never happened. */
class RepeatingTripNotifier @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val settingsRepository: SettingsRepository
) {
    // areNotificationsEnabled() covers the notification permission.
    @SuppressLint("MissingPermission")
    suspend fun show(loggedShares: List<Trip>) {
        val notifications = NotificationManagerCompat.from(appContext)
        if (loggedShares.isEmpty() || !notifications.areNotificationsEnabled()) return

        val trips = loggedShares.groupByTripSession()
        val currency = settingsRepository.settingsFlow.first().currencySymbol
        val title = trips.singleOrNull()?.let { "Logged ${it.displayTitle}" }
            ?: "Logged ${countLabel(trips.size, "repeating trip")}"
        val text = trips.singleOrNull()?.summary(currency)
            ?: "${formatMoney(currency, loggedShares.sumOf { it.calculatedFare })} to collect"
        val lines = if (trips.size == 1) text else trips.joinToString("\n") { "${it.displayTitle}: ${it.summary(currency)}" }

        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Repeating trips", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tells you when a repeating trip was logged for you"
            }
        )
        notifications.notify(
            // One per ride, so a new trip does not hide one that has not been read yet.
            trips.first().groupKey,
            NOTIFICATION_ID,
            NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setContentIntent(appContext.openAppIntent())
                .build()
        )
    }

    private fun GroupedTrip.summary(currency: String): String {
        val date = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(tripDate))
        return "$date, ${formatMoney(currency, unpaidTotalFare)} from ${countLabel(passengerCount, "rider")}"
    }

    private companion object {
        const val CHANNEL_ID = "trippawl_repeating_trips"
        const val NOTIFICATION_ID = 4204
    }
}
