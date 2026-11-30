package com.cartvr.app.data.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cartvr.app.CartVRApplication
import com.cartvr.app.data.diagnostics.CrashLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.util.concurrent.TimeUnit

class ListSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CartVRApplication ?: return Result.success()
        return try {
            val notifEnabled = app.preferences.notificationsEnabled.first()
            val hasGoogleCalendars = app.repository.hasEnabledGoogleCalendars()
            if (!notifEnabled && !hasGoogleCalendars) return Result.success()

            if (LiveSyncService.isRunning.value) {
                app.repository.ensureRealtimeSubscribed()
                if (hasGoogleCalendars) {
                    app.repository.syncGoogleCalendarsSilent()
                        .onFailure { CrashLogger.recordNonFatal(applicationContext, "ListSyncWorker.Google", it) }
                }
                return Result.success()
            }

            if (hasGoogleCalendars) {
                app.repository.syncGoogleCalendarsSilent()
                    .onFailure { CrashLogger.recordNonFatal(applicationContext, "ListSyncWorker.Google", it) }
            }
            if (notifEnabled) {
                app.repository.pollAndNotifyBackgroundChanges()
            } else if (hasGoogleCalendars) {
                app.repository.syncAll(force = true)
                ReminderScheduler.rescheduleAll(
                    context = applicationContext,
                    organizerDao = app.database.organizerDao(),
                    prefs = app.preferences
                )
            }
            com.cartvr.app.widget.WidgetUpdater.refreshAllNow(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(applicationContext, "ListSyncWorker", t)
            Result.success()
        }
    }

    companion object WorkScheduler {
        private const val UNIQUE_WORK_NAME = "cartvr_periodic_list_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ListSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
