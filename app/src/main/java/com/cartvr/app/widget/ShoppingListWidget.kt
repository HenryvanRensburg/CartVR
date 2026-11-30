package com.cartvr.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.cartvr.app.CartVRApplication
import com.cartvr.app.MainActivity
import com.cartvr.app.R
import com.cartvr.app.data.diagnostics.CrashLogger
import com.cartvr.app.data.local.entity.ShoppingItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.notifications.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class ShoppingListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShoppingListWidget()
}

private val KEY_SHOPPING_ITEM_ID = ActionParameters.Key<String>("shopping_item_id")

class ShoppingListWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    companion object {
        val PREF_LIST_ID = stringPreferencesKey("widget_list_id")
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        var cachedUserId: String? = null
        var isKidAccount = false
        var selectedList: ShoppingListEntity? = null
        var uncheckedItems: List<ShoppingItemEntity> = emptyList()

        try {
            val app = context.applicationContext as? CartVRApplication
            if (app != null) {
                cachedUserId = app.preferences.userId.first() ?: app.repository.currentUserId()
                isKidAccount = app.preferences.isKid.first()
                val dao = app.database.cartVrDao()
                val prefs = runCatching {
                    getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, id)
                }.getOrNull()
                val configuredListId = prefs?.get(PREF_LIST_ID)

                val visibleLists = if (cachedUserId.isNullOrBlank()) {
                    emptyList()
                } else {
                    val allLists = dao.getActiveListsSnapshot()
                    if (isKidAccount) {
                        val memberListIds = dao.observeAllListMembers().first()
                            .filter { it.userId == cachedUserId }
                            .map { it.listId }
                            .toSet()
                        allLists.filter { list ->
                            list.ownerId == cachedUserId || (list.isShared && list.id in memberListIds)
                        }
                    } else {
                        allLists.filter { list ->
                            list.isShared || list.ownerId == cachedUserId
                        }
                    }
                }

                selectedList = if (visibleLists.isEmpty()) {
                    null
                } else {
                    visibleLists.firstOrNull { it.id == configuredListId }
                        ?: visibleLists.firstOrNull { it.isShared }
                        ?: visibleLists.firstOrNull()
                }

                uncheckedItems = if (selectedList != null) {
                    dao.getActiveShoppingItemsForList(selectedList.id)
                        .filter { !it.isChecked }
                        .sortedBy { it.name.lowercase() }
                } else {
                    emptyList()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(context, "ShoppingListWidget.provideGlance", t)
        }

        provideContent {
            CartVrGlanceTheme {
                ShoppingWidgetContent(
                    context = context,
                    signedIn = !cachedUserId.isNullOrBlank(),
                    isKidAccount = isKidAccount,
                    selectedList = selectedList,
                    items = uncheckedItems
                )
            }
        }
    }

    @Composable
    private fun ShoppingWidgetContent(
        context: Context,
        signedIn: Boolean,
        isKidAccount: Boolean,
        selectedList: ShoppingListEntity?,
        items: List<ShoppingItemEntity>
    ) {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.cartvr.app.WIDGET_OPEN_SHOPPING_${selectedList?.id ?: "home"}"
            data = Uri.parse("cartvr://widget/list/${selectedList?.id ?: "home"}")
            selectedList?.let { putExtra(NotificationHelper.EXTRA_LIST_ID, it.id) }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(20.dp)
                .padding(14.dp)
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity(openAppIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = selectedList?.name ?: "Shopping List",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            !signedIn -> "Sign in required"
                            selectedList == null -> "No shopping lists yet"
                            items.isEmpty() -> "All items ticked off"
                            items.size == 1 -> "1 item left"
                            else -> "${items.size} items left"
                        },
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }

                if (signedIn && selectedList != null) {
                    if (!isKidAccount) {
                        val scanIntent = Intent(context, MainActivity::class.java).apply {
                            action = "com.cartvr.app.WIDGET_SCAN_${selectedList.id}"
                            data = Uri.parse("cartvr://widget/scan/${selectedList.id}")
                            putExtra(NotificationHelper.EXTRA_OPEN_SCANNER_LIST_ID, selectedList.id)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        Box(
                            modifier = GlanceModifier
                                .size(30.dp)
                                .background(GlanceTheme.colors.primaryContainer)
                                .cornerRadius(15.dp)
                                .clickable(actionStartActivity(scanIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_scan),
                                contentDescription = "Scan barcode",
                                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                                modifier = GlanceModifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                    }
                    Box(
                        modifier = GlanceModifier
                            .size(30.dp)
                            .background(GlanceTheme.colors.secondaryContainer)
                            .cornerRadius(15.dp)
                            .clickable(actionStartActivity(openAppIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_open),
                            contentDescription = "Open list",
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
                            modifier = GlanceModifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (!signedIn) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openAppIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap to sign in to CartVR",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    )
                }
            } else if (selectedList == null) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openAppIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Create a shopping list in CartVR",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    )
                }
            } else if (items.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openAppIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nothing left to buy on ${selectedList.name}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(items, itemId = { it.id.hashCode().toLong() }) { item ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable(
                                    actionRunCallback<ToggleShoppingItemWidgetAction>(
                                        actionParametersOf(KEY_SHOPPING_ITEM_ID to item.id)
                                    )
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_checkbox_off),
                                contentDescription = "Tick ${item.name}",
                                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                modifier = GlanceModifier.size(22.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = item.name,
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurface,
                                    fontSize = 13.sp
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            item.quantity?.takeIf { it.isNotBlank() }?.let { qty ->
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                Text(
                                    text = qty,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class ToggleShoppingItemWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        try {
            val itemId = parameters[KEY_SHOPPING_ITEM_ID] ?: return
            val app = context.applicationContext as? CartVRApplication ?: return
            val item = app.database.cartVrDao().getShoppingItemById(itemId) ?: return
            app.repository.toggleItemChecked(item)
            WidgetUpdater.refreshAllNow(context)
            val synced = runCatching { app.repository.syncAll() }.isSuccess
            if (!synced) {
                WidgetSyncWorker.enqueue(context)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(context, "ToggleShoppingItemWidgetAction", t)
        }
    }
}
