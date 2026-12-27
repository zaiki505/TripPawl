package com.zaiki.trippawl.recurring

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Runs when the next repeating trip comes due. */
class RepeatingTripWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    /** WorkManager creates workers itself, so they cannot take injected constructor parameters. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun repeatingTripScheduler(): RepeatingTripScheduler
    }

    override suspend fun doWork(): Result {
        EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
            .repeatingTripScheduler()
            .logDueTrips()
        return Result.success()
    }
}
