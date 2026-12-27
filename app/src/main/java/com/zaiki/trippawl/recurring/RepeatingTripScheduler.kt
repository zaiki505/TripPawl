package com.zaiki.trippawl.recurring

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.zaiki.trippawl.domain.repository.TripRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Logs repeating trips when they come due, even when the app is closed or the phone restarted. */
@Singleton
class RepeatingTripScheduler @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val tripRepository: TripRepository,
    private val notifier: RepeatingTripNotifier
) {
    /**
     * Logging a trip changes the next due date, which would make [followTrips] replace, and so
     * cancel, the very work that is logging it. It waits here until that work is done.
     */
    private val lock = Mutex()
    private var bookedFor: Long? = null

    /** Keeps the booking in line with the saved trips for as long as the app process lives. */
    suspend fun followTrips() {
        // Android may have started this process to log a trip, so the first pass must not replace the
        // work that is about to do so.
        var policy = ExistingWorkPolicy.KEEP
        tripRepository.observeNextRecurringTripDate().distinctUntilChanged().collect {
            lock.withLock { book(policy) }
            policy = ExistingWorkPolicy.REPLACE
        }
    }

    /** Only for the worker. */
    internal suspend fun logDueTrips() = lock.withLock {
        // This booking is used up, so the same date has to be booked again if it is still ahead.
        bookedFor = null
        notifier.show(tripRepository.processDueRecurringTrips())
        book(ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    private suspend fun book(policy: ExistingWorkPolicy) {
        val next = tripRepository.observeNextRecurringTripDate().first()
        if (next == bookedFor) return
        bookedFor = next

        val workManager = WorkManager.getInstance(appContext)
        if (next == null) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val delay = Duration.ofMillis(next - System.currentTimeMillis()).coerceAtLeast(MinDelay)
        workManager.enqueueUniqueWork(
            WORK_NAME,
            policy,
            OneTimeWorkRequestBuilder<RepeatingTripWorker>()
                .setInitialDelay(delay)
                .build()
        )
    }

    private companion object {
        const val WORK_NAME = "repeating_trips"

        /**
         * Saving a trip and restoring a backup write one rider at a time. Logging an overdue trip in
         * the middle of that would split its riders over separate trips.
         */
        val MinDelay: Duration = Duration.ofMinutes(1)
    }
}
