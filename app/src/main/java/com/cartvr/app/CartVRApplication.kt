package com.cartvr.app

import android.app.Application
import com.cartvr.app.data.diagnostics.CrashLogger
import com.cartvr.app.data.local.CartVrDatabase
import com.cartvr.app.data.notifications.ListSyncWorker
import com.cartvr.app.data.notifications.LiveSyncService
import com.cartvr.app.data.notifications.NotificationBundler
import com.cartvr.app.data.notifications.NotificationHelper
import com.cartvr.app.data.notifications.ReminderScheduler
import com.cartvr.app.data.preferences.AppPreferences
import com.cartvr.app.data.sync.CartVrRepository
import com.cartvr.app.data.sync.NetworkMonitor
import com.cartvr.app.data.updater.GitHubUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CartVRApplication : Application() {

    private val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CrashLogger.coroutineExceptionHandler("CartVRApplication") { this }
    )

    lateinit var preferences: AppPreferences
        private set

    lateinit var database: CartVrDatabase
        private set

    lateinit var networkMonitor: NetworkMonitor
        private set

    lateinit var notificationBundler: NotificationBundler
        private set

    lateinit var repository: CartVrRepository
        private set

    lateinit var updater: GitHubUpdater
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        preferences = AppPreferences(this)
        database = CartVrDatabase.getInstance(this)
        networkMonitor = NetworkMonitor(this)
        NotificationHelper.ensureChannels(this)
        notificationBundler = NotificationBundler(this, preferences)
        repository = CartVrRepository(
            dao = database.cartVrDao(),
            organizerDao = database.organizerDao(),
            storeDao = database.storeDao(),
            kitchenDao = database.kitchenDao(),
            householdDao = database.householdDao(),
            prefs = preferences,
            networkMonitor = networkMonitor,
            notificationBundler = notificationBundler,
            appContext = this
        )
        updater = GitHubUpdater(this)

        appScope.launch {
            try {
                if (preferences.notificationsEnabled.first() || repository.hasEnabledGoogleCalendars()) {
                    ListSyncWorker.WorkScheduler.schedule(this@CartVRApplication)
                }
                ReminderScheduler.rescheduleAll(
                    context = this@CartVRApplication,
                    organizerDao = database.organizerDao(),
                    prefs = preferences
                )
                // Never call startForegroundService from Application.onCreate(): Android 12–15
                // throws ForegroundServiceStartNotAllowedException on background wakeups.
                if (preferences.liveModeEnabled.first() && !LiveSyncService.isRunning.value) {
                    preferences.setLiveMode(enabled = false, stopAtMs = 0L)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                CrashLogger.recordNonFatal(this@CartVRApplication, "AppStartup", t)
            }
        }
    }
}
