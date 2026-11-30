package com.cartvr.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.cartvr.app.data.diagnostics.CrashLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinates debounced widget refreshes after Room/Realtime changes and immediate refreshes after widget taps.
 */
object WidgetUpdater {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CrashLogger.coroutineExceptionHandler("WidgetUpdater")
    )
    private var pendingRefreshJob: Job? = null

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        pendingRefreshJob?.cancel()
        pendingRefreshJob = scope.launch {
            delay(250L)
            refreshAllNow(appContext)
        }
    }

    suspend fun refreshAllNow(context: Context) {
        val appContext = context.applicationContext
        try {
            FamilySnapshotWidget().updateAll(appContext)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(appContext, "WidgetUpdater.Snapshot", t)
        }
        try {
            ShoppingListWidget().updateAll(appContext)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(appContext, "WidgetUpdater.Shopping", t)
        }
    }
}
