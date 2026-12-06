package com.cartvr.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.cartvr.app.data.notifications.NotificationHelper
import com.cartvr.app.ui.CartVrApp
import com.cartvr.app.ui.CartVrViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: CartVrViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as CartVRApplication
        viewModel = ViewModelProvider(this, CartVrViewModel.factory(app))[CartVrViewModel::class.java]
        handleIntent(intent)

        setContent {
            CartVrApp(viewModel = viewModel)
        }
    }

    override fun onStart() {
        super.onStart()
        (application as CartVRApplication).repository.setAppForeground(true)
    }

    override fun onStop() {
        (application as CartVRApplication).repository.setAppForeground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        if (Intent.ACTION_SEND == intent.action && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            intent.removeExtra(Intent.EXTRA_TEXT)
            intent.action = null
            if (!sharedText.isNullOrBlank()) {
                viewModel.handleIncomingSharedText(sharedText)
            }
            return
        }

        if (Intent.ACTION_SEND == intent.action && intent.type?.startsWith("image/") == true) {
            val streamUri = readSharedUri(intent)
            intent.removeExtra(Intent.EXTRA_STREAM)
            intent.action = null
            if (streamUri != null) {
                viewModel.handleIncomingSharedMedia(imageUris = listOf(streamUri), videoUri = null)
            }
            return
        }

        if (Intent.ACTION_SEND_MULTIPLE == intent.action && intent.type?.startsWith("image/") == true) {
            val streamUris = readSharedUriList(intent)
            intent.removeExtra(Intent.EXTRA_STREAM)
            intent.action = null
            if (streamUris.isNotEmpty()) {
                viewModel.handleIncomingSharedMedia(imageUris = streamUris, videoUri = null)
            }
            return
        }

        if (Intent.ACTION_SEND == intent.action && intent.type?.startsWith("video/") == true) {
            val videoUri = readSharedUri(intent)
            intent.removeExtra(Intent.EXTRA_STREAM)
            intent.action = null
            if (videoUri != null) {
                viewModel.handleIncomingSharedMedia(imageUris = emptyList(), videoUri = videoUri)
            }
            return
        }

        if (Intent.ACTION_PROCESS_TEXT == intent.action) {
            val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            intent.removeExtra(Intent.EXTRA_PROCESS_TEXT)
            intent.action = null
            if (!selectedText.isNullOrBlank()) {
                viewModel.handleIncomingSharedText(selectedText)
            }
            return
        }

        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_QUICK_ADD, false)) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_QUICK_ADD)
            viewModel.openQuickAddFromWidget()
            return
        }

        val scannerListId = intent.getStringExtra(NotificationHelper.EXTRA_OPEN_SCANNER_LIST_ID)
        if (!scannerListId.isNullOrBlank()) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_SCANNER_LIST_ID)
            viewModel.openScannerFromWidget(scannerListId)
            return
        }

        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_DASHBOARD, false)) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_DASHBOARD)
            viewModel.openDashboardFromNotification()
            return
        }

        val notificationTaskId = intent.getStringExtra(NotificationHelper.EXTRA_TASK_ID)
        if (!notificationTaskId.isNullOrBlank()) {
            intent.removeExtra(NotificationHelper.EXTRA_TASK_ID)
            viewModel.openTaskFromNotification(notificationTaskId)
            return
        }

        val notificationEventId = intent.getStringExtra(NotificationHelper.EXTRA_EVENT_ID)
        if (!notificationEventId.isNullOrBlank()) {
            val eventDate = intent.getStringExtra(NotificationHelper.EXTRA_EVENT_DATE)
            intent.removeExtra(NotificationHelper.EXTRA_EVENT_ID)
            intent.removeExtra(NotificationHelper.EXTRA_EVENT_DATE)
            viewModel.openEventFromNotification(notificationEventId, eventDate)
            return
        }

        val notificationListId = intent.getStringExtra(NotificationHelper.EXTRA_LIST_ID)
        if (!notificationListId.isNullOrBlank()) {
            intent.removeExtra(NotificationHelper.EXTRA_LIST_ID)
            viewModel.openListFromNotification(notificationListId)
            return
        }

        val data: Uri = intent.data ?: return
        val code = data.getQueryParameter("code")
            ?: data.lastPathSegment?.takeIf {
                !it.equals("join", ignoreCase = true) && !it.equals("invite", ignoreCase = true)
            }
        if (code.isNullOrBlank()) return

        val isInvite = data.host.equals("invite", ignoreCase = true) ||
            (data.path?.contains("/invite", ignoreCase = true) == true)

        if (isInvite) {
            viewModel.handleIncomingFamilyInviteCode(code)
        } else {
            viewModel.handleIncomingShareCode(code)
        }
    }

    @Suppress("DEPRECATION")
    private fun readSharedUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    @Suppress("DEPRECATION")
    private fun readSharedUriList(intent: Intent): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }
}
