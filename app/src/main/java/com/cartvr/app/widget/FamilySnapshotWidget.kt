package com.cartvr.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.cartvr.app.CartVRApplication
import com.cartvr.app.MainActivity
import com.cartvr.app.R
import com.cartvr.app.data.diagnostics.CrashLogger
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.notifications.NotificationHelper
import com.cartvr.app.domain.CalendarRecurrence
import com.cartvr.app.ui.calendar.CalendarVisuals
import com.cartvr.app.ui.tasks.TaskVisuals
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class FamilySnapshotWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FamilySnapshotWidget()
}

private val KEY_TASK_ID = ActionParameters.Key<String>("task_id")

private sealed interface SnapshotWidgetRow {
    data class SectionHeader(val id: String, val title: String) : SnapshotWidgetRow
    data class TaskRow(
        val task: TaskEntity,
        val dueLabel: String?,
        val isOverdue: Boolean
    ) : SnapshotWidgetRow
    data class EventRow(
        val id: String,
        val eventId: String,
        val title: String,
        val timeLabel: String,
        val accentColor: Color,
        val dateIso: String
    ) : SnapshotWidgetRow
}

class FamilySnapshotWidget : GlanceAppWidget() {

    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val todayIso = today.toString()
        var cachedUserId: String? = null
        var isKidAccount = false
        var rows: List<SnapshotWidgetRow> = emptyList()

        try {
            val app = context.applicationContext as? CartVRApplication
            if (app != null) {
                cachedUserId = app.preferences.userId.first() ?: app.repository.currentUserId()
                isKidAccount = app.preferences.isKid.first()

                if (!cachedUserId.isNullOrBlank()) {
                    val organizerDao = app.database.organizerDao()
                    val profiles = organizerDao.getHouseholdProfilesSnapshot()
                    val tasks = organizerDao.getActiveTasksSnapshot()
                        .filter { task ->
                            val canSee = if (isKidAccount) {
                                task.assignedTo == cachedUserId
                            } else {
                                task.isShared || task.ownerId == cachedUserId
                            }
                            canSee &&
                                task.status != "done" &&
                                !task.dueDate.isNullOrBlank() &&
                                task.dueDate <= todayIso
                        }
                        .sortedWith(compareBy<TaskEntity> { it.dueDate ?: "9999-12-31" }.thenBy { it.dueTime ?: "99:99" })
                        .take(6)

                    val visibleEvents = organizerDao.getActiveCalendarEventsSnapshot()
                        .filter { event -> event.isShared || event.ownerId == cachedUserId }
                    val todayOccurrences = CalendarRecurrence.expandEventsInRange(
                        events = visibleEvents,
                        rangeStart = today,
                        rangeEnd = today
                    ).take(4)

                    rows = buildList {
                        if (tasks.isNotEmpty()) {
                            add(
                                SnapshotWidgetRow.SectionHeader(
                                    "hdr_tasks",
                                    if (isKidAccount) "My Chores" else "Today & Overdue"
                                )
                            )
                            tasks.forEach { task ->
                                val duePair = TaskVisuals.formatDueLabel(task.dueDate, task.dueTime, isDone = false)
                                add(
                                    SnapshotWidgetRow.TaskRow(
                                        task = task,
                                        dueLabel = duePair?.first,
                                        isOverdue = duePair?.second == true
                                    )
                                )
                            }
                        }
                        if (todayOccurrences.isNotEmpty()) {
                            add(SnapshotWidgetRow.SectionHeader("hdr_events", "Today's Events"))
                            todayOccurrences.forEachIndexed { idx, occ ->
                                add(
                                    SnapshotWidgetRow.EventRow(
                                        id = "${occ.event.id}_$idx",
                                        eventId = occ.event.id,
                                        title = occ.event.title,
                                        timeLabel = CalendarVisuals.formatEventTimeRange(occ),
                                        accentColor = CalendarVisuals.resolveEventColor(occ.event, profiles),
                                        dateIso = occ.occurrenceDate.toString()
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(context, "FamilySnapshotWidget.provideGlance", t)
        }

        provideContent {
            CartVrGlanceTheme {
                SnapshotContent(
                    context = context,
                    signedIn = !cachedUserId.isNullOrBlank(),
                    isKidAccount = isKidAccount,
                    dateLabel = today.format(headerDateFormatter),
                    rows = rows
                )
            }
        }
    }

    @Composable
    private fun SnapshotContent(
        context: Context,
        signedIn: Boolean,
        isKidAccount: Boolean,
        dateLabel: String,
        rows: List<SnapshotWidgetRow>
    ) {
        val openDashboardIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.cartvr.app.WIDGET_SNAPSHOT_DASHBOARD"
            data = Uri.parse("cartvr://widget/dashboard")
            putExtra(NotificationHelper.EXTRA_OPEN_DASHBOARD, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openQuickAddIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.cartvr.app.WIDGET_SNAPSHOT_QUICK_ADD"
            data = Uri.parse("cartvr://widget/quick_add")
            putExtra(NotificationHelper.EXTRA_OPEN_QUICK_ADD, true)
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
                    .clickable(actionStartActivity(openDashboardIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (isKidAccount) "My Chores" else "Today's Snapshot",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = dateLabel,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }

                if (signedIn && !isKidAccount) {
                    Box(
                        modifier = GlanceModifier
                            .size(32.dp)
                            .background(GlanceTheme.colors.primaryContainer)
                            .cornerRadius(16.dp)
                            .clickable(actionStartActivity(openQuickAddIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_add),
                            contentDescription = "Quick add",
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                            modifier = GlanceModifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (!signedIn) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openDashboardIntent)),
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
            } else if (rows.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openDashboardIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All caught up for today",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(rows, itemId = { row ->
                        when (row) {
                            is SnapshotWidgetRow.SectionHeader -> row.id.hashCode().toLong()
                            is SnapshotWidgetRow.TaskRow -> ("t_${row.task.id}").hashCode().toLong()
                            is SnapshotWidgetRow.EventRow -> ("e_${row.id}").hashCode().toLong()
                        }
                    }) { row ->
                        when (row) {
                            is SnapshotWidgetRow.SectionHeader -> {
                                Text(
                                    text = row.title,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = GlanceModifier.padding(top = 4.dp, bottom = 3.dp)
                                )
                            }

                            is SnapshotWidgetRow.TaskRow -> {
                                val taskIntent = Intent(context, MainActivity::class.java).apply {
                                    action = "com.cartvr.app.WIDGET_TASK_${row.task.id}"
                                    data = Uri.parse("cartvr://widget/task/${row.task.id}")
                                    putExtra(NotificationHelper.EXTRA_TASK_ID, row.task.id)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                                Row(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_checkbox_off),
                                        contentDescription = "Complete task",
                                        colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                        modifier = GlanceModifier
                                            .size(22.dp)
                                            .clickable(
                                                actionRunCallback<ToggleTaskWidgetAction>(
                                                    actionParametersOf(KEY_TASK_ID to row.task.id)
                                                )
                                            )
                                    )
                                    Spacer(modifier = GlanceModifier.width(8.dp))
                                    Row(
                                        modifier = GlanceModifier
                                            .defaultWeight()
                                            .clickable(actionStartActivity(taskIntent)),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.task.title,
                                            style = TextStyle(
                                                color = GlanceTheme.colors.onSurface,
                                                fontSize = 13.sp
                                            ),
                                            maxLines = 1,
                                            modifier = GlanceModifier.defaultWeight()
                                        )
                                        if (!row.dueLabel.isNullOrBlank()) {
                                            Spacer(modifier = GlanceModifier.width(6.dp))
                                            Text(
                                                text = row.dueLabel,
                                                style = TextStyle(
                                                    color = if (row.isOverdue) {
                                                        ColorProvider(Color(0xFFEF4444))
                                                    } else {
                                                        GlanceTheme.colors.onSurfaceVariant
                                                    },
                                                    fontSize = 11.sp
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            is SnapshotWidgetRow.EventRow -> {
                                val eventIntent = Intent(context, MainActivity::class.java).apply {
                                    action = "com.cartvr.app.WIDGET_EVENT_${row.eventId}"
                                    data = Uri.parse("cartvr://widget/event/${row.eventId}")
                                    putExtra(NotificationHelper.EXTRA_EVENT_ID, row.eventId)
                                    putExtra(NotificationHelper.EXTRA_EVENT_DATE, row.dateIso)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                                Row(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clickable(actionStartActivity(eventIntent)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = GlanceModifier
                                            .width(4.dp)
                                            .height(18.dp)
                                            .background(ColorProvider(row.accentColor))
                                            .cornerRadius(2.dp)
                                    ) {}
                                    Spacer(modifier = GlanceModifier.width(8.dp))
                                    Text(
                                        text = row.title,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 13.sp
                                        ),
                                        maxLines = 1,
                                        modifier = GlanceModifier.defaultWeight()
                                    )
                                    Spacer(modifier = GlanceModifier.width(6.dp))
                                    Text(
                                        text = row.timeLabel,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurfaceVariant,
                                            fontSize = 11.sp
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
}

class ToggleTaskWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        try {
            val taskId = parameters[KEY_TASK_ID] ?: return
            val app = context.applicationContext as? CartVRApplication ?: return
            val cachedUid = app.preferences.userId.first() ?: app.repository.currentUserId()
            val task = app.database.organizerDao().getTaskById(taskId) ?: return
            if (!task.isShared && cachedUid != null && task.ownerId != cachedUid) return

            val nextStatus = if (task.status == "done") "todo" else "done"
            app.repository.setTaskStatus(task, nextStatus)
            WidgetUpdater.refreshAllNow(context)
            val synced = runCatching { app.repository.syncAll() }.isSuccess
            if (!synced) {
                WidgetSyncWorker.enqueue(context)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(context, "ToggleTaskWidgetAction", t)
        }
    }
}
