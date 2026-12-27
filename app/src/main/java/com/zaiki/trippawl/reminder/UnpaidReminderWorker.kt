package com.zaiki.trippawl.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Sends the reminder when it is due, then books the next check. */
class UnpaidReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    /** WorkManager creates workers itself, so they cannot take injected constructor parameters. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun unpaidReminder(): UnpaidReminder
        fun unpaidReminderScheduler(): UnpaidReminderScheduler
    }

    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        dependencies.unpaidReminder().sendIfDue()
        dependencies.unpaidReminderScheduler().bookNext()
        return Result.success()
    }
}
