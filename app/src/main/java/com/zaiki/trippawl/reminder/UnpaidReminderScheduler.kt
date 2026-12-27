package com.zaiki.trippawl.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.zaiki.trippawl.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Books [UnpaidReminderWorker], which Android runs even when the app is closed or the phone restarted. */
@Singleton
class UnpaidReminderScheduler @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val settingsRepository: SettingsRepository
) {
    /** Keeps the booking in line with Settings for as long as the app process lives. */
    suspend fun followSettings() {
        // Android may have started this process to deliver the reminder, so the first pass must not
        // replace the one that is running.
        var policy = ExistingWorkPolicy.KEEP
        settingsRepository.settingsFlow
            .map { it.unpaidReminderEnabled to it.unpaidReminderInterval }
            .distinctUntilChanged()
            .collect {
                book(policy)
                policy = ExistingWorkPolicy.REPLACE
            }
    }

    /** Only for the worker itself: replacing the booking would cancel the work that asks for it. */
    internal suspend fun bookNext() = book(ExistingWorkPolicy.APPEND_OR_REPLACE)

    private suspend fun book(policy: ExistingWorkPolicy) {
        val workManager = WorkManager.getInstance(appContext)
        val settings = settingsRepository.settingsFlow.first()
        if (!settings.unpaidReminderEnabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val now = ZonedDateTime.now()
        val next = nextReminderCheck(settings.lastReminder(now), settings.unpaidReminderInterval.days, now)
        workManager.enqueueUniqueWork(
            WORK_NAME,
            policy,
            OneTimeWorkRequestBuilder<UnpaidReminderWorker>()
                .setInitialDelay(Duration.between(now, next))
                .build()
        )
    }

    private companion object {
        const val WORK_NAME = "unpaid_reminder"
    }
}
