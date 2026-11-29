package com.cartvr.app.ui.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CalendarSyncConfigEntity
import com.cartvr.app.ui.components.ListVisuals
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSyncScreen(
    accountEmail: String?,
    lastSyncedAt: String?,
    lastError: String?,
    needsReauth: Boolean,
    isSyncing: Boolean,
    configs: List<CalendarSyncConfigEntity>,
    writableCalendarIds: Set<String>,
    googleConsentIntent: PendingIntent?,
    onBack: () -> Unit,
    onConsumeConsentIntent: () -> Unit,
    onConsentResult: (Intent?) -> Unit,
    onConnectOrRefreshList: () -> Unit,
    onSyncNow: () -> Unit,
    onUpdateConfig: (CalendarSyncConfigEntity) -> Unit,
    onDisconnect: (removeSyncedCopies: Boolean) -> Unit
) {
    var showDisconnectDialog by remember { mutableStateOf(false) }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onConsentResult(result.data)
    }

    LaunchedEffect(googleConsentIntent) {
        val intent = googleConsentIntent ?: return@LaunchedEffect
        onConsumeConsentIntent()
        consentLauncher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
    }

    val isConnected = !accountEmail.isNullOrBlank() || configs.isNotEmpty()
    val enabledCount = configs.count { it.isEnabled }

    val formattedLastSync = remember(lastSyncedAt) {
        if (lastSyncedAt.isNullOrBlank()) {
            "Never synced"
        } else {
            runCatching {
                val zoned = Instant.parse(lastSyncedAt).atZone(ZoneId.systemDefault())
                val today = LocalDate.now(ZoneId.systemDefault())
                val datePart = when (zoned.toLocalDate()) {
                    today -> "Today"
                    today.minusDays(1) -> "Yesterday"
                    else -> zoned.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
                }
                val timePart = zoned.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
                "$datePart at $timePart"
            }.getOrDefault("Recently")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Calendar Sync") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Re-auth / error alert card
            if (needsReauth || !lastError.isNullOrBlank()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = if (needsReauth) "Reconnect Google Calendar" else "Sync Issue",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = lastError ?: "Google asked you to re-confirm Calendar access.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = onConnectOrRefreshList,
                                enabled = !isSyncing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Reconnect Google")
                            }
                        }
                    }
                }
            }

            // Connection Status Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isConnected) (accountEmail ?: "Google Connected") else "Not connected",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isConnected) {
                                        "$enabledCount of ${configs.size} calendars syncing • $formattedLastSync"
                                    } else {
                                        "Optional personal sync on this phone"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!isConnected) {
                            Text(
                                text = "Connect your Google account to view your appointments alongside CartVR events. Everything you pull stays Private to you by default unless you choose to share a calendar with your household.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onConnectOrRefreshList,
                                enabled = !isSyncing,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text("  Connecting...")
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null)
                                    Text("  Connect Google Account")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !isSyncing,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text("  Syncing...")
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null)
                                        Text("  Sync Now")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onConnectOrRefreshList,
                                    enabled = !isSyncing,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh calendar list")
                                }
                            }

                            OutlinedButton(
                                onClick = { showDisconnectDialog = true },
                                enabled = !isSyncing,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null)
                                Text("  Disconnect Google Account")
                            }
                        }
                    }
                }
            }

            if (configs.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Your Google Calendars",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Synced calendars default to Private. Turn on Two-Way Push only if you want new or edited CartVR events linked to that calendar to update Google too.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(configs, key = { it.id }) { config ->
                    val isWritable = writableCalendarIds.isEmpty() || config.externalCalendarId in writableCalendarIds
                    val dotColor = ListVisuals.parseColor(config.colorHex)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = config.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (!isWritable) {
                                        Text(
                                            text = "Read-only in Google Calendar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = config.isEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateConfig(config.copy(isEnabled = enabled))
                                    }
                                )
                            }

                            if (config.isEnabled) {
                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (config.shareWithFamily) Icons.Rounded.Group else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (config.shareWithFamily) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Share with Family",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = if (config.shareWithFamily) {
                                                "Visible on the household Calendar"
                                            } else {
                                                "Private — only visible to you"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = config.shareWithFamily,
                                        onCheckedChange = { shared ->
                                            onUpdateConfig(config.copy(shareWithFamily = shared))
                                        }
                                    )
                                }

                                if (isWritable) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Two-Way Push",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "Push CartVR events you assign here back to Google",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = config.twoWayPush,
                                            onCheckedChange = { push ->
                                                onUpdateConfig(config.copy(twoWayPush = push))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            title = { Text("Disconnect Google Calendar?") },
            text = {
                Text(
                    "Your CartVR account will stop syncing with Google Calendar on this phone. Would you also like to remove the synced Google event copies from CartVR?"
                )
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showDisconnectDialog = false
                            onDisconnect(true)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Disconnect & Remove Synced Copies")
                    }
                    OutlinedButton(
                        onClick = {
                            showDisconnectDialog = false
                            onDisconnect(false)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Disconnect (Keep Copies)")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
