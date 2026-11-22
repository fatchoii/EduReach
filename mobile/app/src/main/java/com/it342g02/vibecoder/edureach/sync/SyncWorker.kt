package com.it342g02.vibecoder.edureach.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.it342g02.vibecoder.edureach.EduReachApp
import java.io.IOException
import java.util.concurrent.TimeUnit
import retrofit2.HttpException

/** Uploads the offline queue in the background once the connection is back. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as EduReachApp).container
        if (container.session.state.value == null) return Result.success()
        return try {
            container.repo.syncNow()
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        } catch (e: HttpException) {
            if (e.code() == 401) Result.success() else Result.retry()
        } catch (_: Exception) {
            Result.failure()
        }
    }
}

object SyncScheduler {
    private fun constraints(wifiOnly: Boolean) = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    /** Runs one sync as soon as the network constraint is met. */
    fun enqueueNow(context: Context, wifiOnly: Boolean) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints(wifiOnly))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("edureach-sync", ExistingWorkPolicy.KEEP, request)
    }

    /** Safety net: tries again every 15 minutes (the Android minimum). */
    fun schedulePeriodic(context: Context, wifiOnly: Boolean) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints(wifiOnly))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork("edureach-sync-periodic", ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
