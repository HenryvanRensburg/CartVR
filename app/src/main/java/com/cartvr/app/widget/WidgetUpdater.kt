package com.cartvr.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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
        runCatching { FamilySnapshotWidget().updateAll(appContext) }
        runCatching { ShoppingListWidget().updateAll(appContext) }
    }
}
