package com.zaiki.trippawl

import android.app.Application
import com.zaiki.trippawl.recurring.RepeatingTripScheduler
import com.zaiki.trippawl.reminder.UnpaidReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application class for TripPawl enabling Hilt dependency injection.
 */
@HiltAndroidApp
class TripPawlApp : Application() {

    @Inject
    lateinit var unpaidReminderScheduler: UnpaidReminderScheduler

    @Inject
    lateinit var repeatingTripScheduler: RepeatingTripScheduler

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch { unpaidReminderScheduler.followSettings() }
        scope.launch { repeatingTripScheduler.followTrips() }
    }
}
