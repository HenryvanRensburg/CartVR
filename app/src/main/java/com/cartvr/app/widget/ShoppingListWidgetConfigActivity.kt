package com.cartvr.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartvr.app.CartVRApplication
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.preferences.ThemeMode
import com.cartvr.app.ui.theme.CartVRTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Allows picking which shopping list a CartVR Shopping List home screen widget tracks.
 */
class ShoppingListWidgetConfigActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as CartVRApplication

        setContent {
            val themeMode by app.preferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val scope = rememberCoroutineScope()
            var lists by remember { mutableStateOf<List<ShoppingListEntity>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val uid = app.preferences.userId.first() ?: app.repository.currentUserId()
                lists = if (uid.isNullOrBlank()) {
                    emptyList()
                } else {
                    app.database.cartVrDao().getActiveListsSnapshot().filter { list ->
                        list.isShared || list.ownerId == uid
                    }
                }
                loaded = true
            }

            CartVRTheme(themeMode = themeMode) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Choose Shopping List") }
                        )
                    }
                ) { padding ->
                    if (loaded && lists.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sign in to CartVR and create a shopping list first, then add or reconfigure this widget.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(lists, key = { it.id }) { list ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            scope.launch {
                                                val glanceManager = GlanceAppWidgetManager(this@ShoppingListWidgetConfigActivity)
                                                val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                                                updateAppWidgetState(
                                                    context = this@ShoppingListWidgetConfigActivity,
                                                    definition = PreferencesGlanceStateDefinition,
                                                    glanceId = glanceId
                                                ) { prefs ->
                                                    prefs.toMutablePreferences().apply {
                                                        this[ShoppingListWidget.PREF_LIST_ID] = list.id
                                                    }
                                                }
                                                ShoppingListWidget().update(this@ShoppingListWidgetConfigActivity, glanceId)
                                                val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                                setResult(RESULT_OK, resultValue)
                                                finish()
                                            }
                                        },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = list.name,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = if (list.isShared) "Shared list" else "Private list",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = if (list.isShared) Icons.Rounded.People else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
}
