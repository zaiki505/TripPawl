package com.zaiki.trippawl.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zaiki.trippawl.domain.model.PricingSettings
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.countLabel
import com.zaiki.trippawl.domain.model.formatMoney
import com.zaiki.trippawl.domain.model.groupByTripSession
import com.zaiki.trippawl.domain.model.unpaidByRider
import com.zaiki.trippawl.domain.repository.SettingsRepository
import com.zaiki.trippawl.domain.repository.TripRepository
import com.zaiki.trippawl.notification.openAppIntent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

sealed interface ReminderResult {
    data class Sent(val unpaidTripCount: Int) : ReminderResult
    data object NothingUnpaid : ReminderResult
    data object NotificationsOff : ReminderResult
}

/**
 * Tells the driver what is still unpaid. Riders are never contacted.
 *
 * Kept apart from the drive tracker because creating that starts watching the location, which a
 * background reminder has no business doing.
 */
@Singleton
class UnpaidReminder @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val tripRepository: TripRepository,
    private val settingsRepository: SettingsRepository
) {
    private val notifications = NotificationManagerCompat.from(appContext)

    fun canNotify(): Boolean = notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Sends the scheduled reminder. When nothing could be sent, it stays due for the next check. */
    suspend fun sendIfDue(now: ZonedDateTime = ZonedDateTime.now()) {
        val settings = settingsRepository.settingsFlow.first()
        if (!settings.unpaidReminderEnabled) return
        if (!isReminderDue(settings.lastReminder(now), settings.unpaidReminderInterval.days, now)) return
        if (send() is ReminderResult.Sent) {
            settingsRepository.setLastUnpaidReminderTimestamp(now.toInstant().toEpochMilli())
        }
    }

    suspend fun send(): ReminderResult {
        val unpaid = tripRepository.observeAllTrips().first().filter { !it.isPaid }
        if (unpaid.isEmpty()) return ReminderResult.NothingUnpaid
        if (!canNotify()) return ReminderResult.NotificationsOff

        val tripCount = unpaid.groupByTripSession().size
        post(unpaid, tripCount, settingsRepository.settingsFlow.first().currencySymbol)
        return ReminderResult.Sent(tripCount)
    }

    // canNotify() covers the notification permission.
    @SuppressLint("MissingPermission")
    private fun post(unpaid: List<Trip>, tripCount: Int, currency: String) {
        createChannel()
        val riders = unpaid.unpaidByRider()
        val title = "${formatMoney(currency, unpaid.sumOf { it.calculatedFare })} still to collect"
        val lines = riders.take(MAX_RIDERS_LISTED).map {
            "${it.riderName}: ${formatMoney(currency, it.amount)} (${countLabel(it.tripCount, "trip")})"
        } + listOfNotNull((riders.size - MAX_RIDERS_LISTED).takeIf { it > 0 }?.let { "and $it more" })

        notifications.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText("${countLabel(tripCount, "unpaid trip")} from ${countLabel(riders.size, "rider")}")
                .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(appContext.openAppIntent())
                .build()
        )
    }

    private fun createChannel() {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Payment reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminds you about trips that riders have not paid for yet"
            }
        )
    }

    private companion object {
        const val CHANNEL_ID = "trippawl_payment_reminders"
        const val NOTIFICATION_ID = 4203
        const val MAX_RIDERS_LISTED = 5
    }
}

internal fun PricingSettings.lastReminder(now: ZonedDateTime): ZonedDateTime =
    Instant.ofEpochMilli(lastUnpaidReminderTimestamp).atZone(now.zone)
