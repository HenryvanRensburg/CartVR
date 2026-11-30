package com.cartvr.app.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cartvr.app.CartVRApplication
import com.cartvr.app.data.diagnostics.CrashLogger
import kotlinx.coroutines.CancellationException

/**
 * Ensures widget checkbox ticks made offline are pushed to Supabase as soon as connectivity returns.
 */
class WidgetSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CartVRApplication ?: return Result.success()
        return try {
            app.repository.syncAll()
            WidgetUpdater.refreshAllNow(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(applicationContext, "WidgetSyncWorker", t)
            Result.success()
        }
    }

    companion object {
        private const val WORK_NAME = "cartvr_widget_pending_sync"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
