package com.cartvr.app.ui.kids

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CalendarEventEntity
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.HouseholdProfileEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.data.local.entity.ListMemberEntity
import com.cartvr.app.data.local.entity.RegularItemEntity
import com.cartvr.app.data.local.entity.ShoppingItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskSubtaskEntity
import com.cartvr.app.data.preferences.ThemeMode
import com.cartvr.app.data.sync.SyncState
import com.cartvr.app.ui.calendar.CalendarScreen
import com.cartvr.app.ui.components.CompletedSectionHeader
import com.cartvr.app.ui.components.ListVisuals
import com.cartvr.app.ui.components.SyncStatusPill
import com.cartvr.app.ui.list.ListDetailScreen
import com.cartvr.app.ui.tasks.TaskVisuals
import com.cartvr.app.ui.tasks.sortTasksSmartly
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class KidTab(val label: String, val icon: ImageVector) {
    CHORES("My Chores", Icons.Rounded.TaskAlt),
    CALENDAR("Calendar", Icons.Rounded.CalendarMonth),
    SHOPPING("Shopping", Icons.Rounded.ShoppingCart)
}

@Composable
fun KidsModeShell(
    displayName: String,
    currentUserId: String?,
    isAdminPreview: Boolean,
    syncState: SyncState,
    themeMode: ThemeMode,
    tasks: List<TaskEntity>,
    subtasks: List<TaskSubtaskEntity>,
    events: List<CalendarEventEntity>,
    profiles: List<HouseholdProfileEntity>,
    lists: List<ShoppingListEntity>,
    listMembers: List<ListMemberEntity>,
    allShoppingItems: List<ShoppingItemEntity>,
    categories: List<CategoryEntity>,
    regulars: List<RegularItemEntity>,
    history: List<ItemHistoryEntity>,
    onExitAdminPreview: () -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSyncClick: () -> Unit,
    onToggleTaskDone: (TaskEntity) -> Unit,
    onToggleSubtask: (TaskSubtaskEntity) -> Unit,
    onAddShoppingItem: (listId: String, categoryId: String?, name: String, quantity: String?, note: String?) -> Unit,
    onToggleShoppingItemChecked: (ShoppingItemEntity) -> Unit,
    onSignOut: () -> Unit
) {
    val isCurrentlyDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var activeTab by rememberSaveable { mutableStateOf(KidTab.CHORES) }
    var selectedListId by rememberSaveable { mutableStateOf<String?>(null) }
    var calendarDateIso by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val selectedDate = remember(calendarDateIso) {
        runCatching { LocalDate.parse(calendarDateIso) }.getOrDefault(LocalDate.now())
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Safeguard #2: Show ONLY chores explicitly assigned to this kid
    val myChores = remember(tasks, currentUserId) {
        val assigned = if (currentUserId.isNullOrBlank()) {
            emptyList()
        } else {
            tasks.filter { it.assignedTo == currentUserId }
        }
        sortTasksSmartly(assigned)
    }
    val openChores = remember(myChores) { myChores.filter { it.status != "done" } }
    val doneChores = remember(myChores) { myChores.filter { it.status == "done" } }
    val subtasksByTask = remember(subtasks) { subtasks.groupBy { it.taskId } }
    var completedChoresExpanded by remember { mutableStateOf(false) }

    val kidShoppingLists = remember(lists, listMembers, currentUserId, isAdminPreview) {
        if (isAdminPreview) {
            lists.filter { it.isShared || it.ownerId == currentUserId }
        } else {
            val memberIds = listMembers.filter { it.userId == currentUserId }.map { it.listId }.toSet()
            lists.filter { it.ownerId == currentUserId || (it.isShared && it.id in memberIds) }
        }.sortedBy { it.name.lowercase() }
    }

    val openList = selectedListId?.let { id -> kidShoppingLists.firstOrNull { it.id == id } }
    if (openList != null) {
        val listItems = remember(allShoppingItems, openList.id) {
            allShoppingItems.filter { it.listId == openList.id }
        }
        val memberCount = listMembers.count { it.listId == openList.id }.coerceAtLeast(1)
        ListDetailScreen(
            list = openList,
            isOwner = false,
            memberCount = memberCount,
            items = listItems,
            categories = categories,
            history = history,
            regulars = regulars,
            allLoyaltyCards = emptyList(),
            defaultKeepAwakeOnList = false,
            keepAwakeInLiveMode = false,
            liveModeEnabled = false,
            showItemPrices = false,
            onBack = { selectedListId = null },
            onQuickAddItem = { name, qty, note, catId, _ ->
                onAddShoppingItem(openList.id, catId, name, qty, note)
            },
            onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onToggleChecked = onToggleShoppingItemChecked,
            onUpdateItem = { _, _ -> },
            onDeleteItem = {},
            onClearCompleted = {},
            onSaveCategoryOrder = {},
            onShareList = {},
            onMakePrivate = {},
            onDeleteList = {},
            onLeaveList = {}
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                KidTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isAdminPreview) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Previewing Kids' View",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        TextButton(
                            onClick = onExitAdminPreview,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exit Preview")
                        }
                    }
                }
            }

            when (activeTab) {
                KidTab.CHORES -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hi, $displayName!",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Your chores & checklist",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SyncStatusPill(syncState = syncState, onClick = onSyncClick)
                                    IconButton(onClick = { onToggleTheme(isCurrentlyDark) }) {
                                        Icon(
                                            imageVector = if (isCurrentlyDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                            contentDescription = "Toggle theme"
                                        )
                                    }
                                    if (!isAdminPreview) {
                                        IconButton(onClick = onSignOut) {
                                            Icon(Icons.Rounded.Logout, contentDescription = "Sign out")
                                        }
                                    }
                                }
                            }
                        }

                        // Progress card
                        item {
                            val total = myChores.size
                            val done = doneChores.size
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when {
                                                total == 0 -> "No chores assigned right now"
                                                done == total -> "All chores done! Great job!"
                                                else -> "$done of $total chores done"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        if (total > 0 && done == total) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    if (total > 0) {
                                        LinearProgressIndicator(
                                            progress = { done.toFloat() / total.toFloat() },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        if (myChores.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Text(
                                        text = if (isAdminPreview) {
                                            "Only tasks specifically assigned to this user appear here. Assign a task to yourself or a child profile to preview it."
                                        } else {
                                            "You're all caught up! Ask Mom or Dad if anything else is needed."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            if (openChores.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "To Do (${openChores.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                items(openChores, key = { it.id }) { task ->
                                    KidChoreCard(
                                        task = task,
                                        subtasks = subtasksByTask[task.id].orEmpty(),
                                        onToggleTask = { onToggleTaskDone(task) },
                                        onToggleSubtask = onToggleSubtask
                                    )
                                }
                            }

                            if (doneChores.isNotEmpty()) {
                                item(key = "kids_completed_header") {
                                    CompletedSectionHeader(
                                        count = doneChores.size,
                                        expanded = completedChoresExpanded,
                                        onToggle = { completedChoresExpanded = !completedChoresExpanded }
                                    )
                                }
                                if (completedChoresExpanded) {
                                    items(doneChores, key = { "done_${it.id}" }) { task ->
                                        KidChoreCard(
                                            task = task,
                                            subtasks = subtasksByTask[task.id].orEmpty(),
                                            onToggleTask = { onToggleTaskDone(task) },
                                            onToggleSubtask = onToggleSubtask
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                KidTab.CALENDAR -> {
                    val sharedEvents = remember(events, currentUserId) {
                        events.filter { it.isShared || it.ownerId == currentUserId }
                    }
                    CalendarScreen(
                        syncState = syncState,
                        themeMode = themeMode,
                        selectedDate = selectedDate,
                        onSelectDate = { calendarDateIso = it.toString() },
                        events = sharedEvents,
                        tasks = emptyList(),
                        taskLists = emptyList(),
                        subtasks = emptyList(),
                        profiles = profiles,
                        onToggleTheme = onToggleTheme,
                        onSyncClick = onSyncClick,
                        onEventClick = { _, _ -> },
                        onTaskClick = {},
                        onToggleTaskDone = {},
                        isKidMode = true
                    )
                }

                KidTab.SHOPPING -> {
                    val remainingByList = remember(allShoppingItems) {
                        allShoppingItems.filter { !it.isChecked }.groupBy { it.listId }.mapValues { it.value.size }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "Shopping Lists",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "View shared lists or add something you need",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (kidShoppingLists.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Text(
                                        text = "No shared shopping lists have been shared with you yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(kidShoppingLists, key = { it.id }) { list ->
                                val accent = ListVisuals.parseColor(list.colorHex)
                                val icon = ListVisuals.iconFor(list.iconKey)
                                val leftCount = remainingByList[list.id] ?: 0
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { selectedListId = list.id },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = accent.copy(alpha = 0.14f),
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.padding(9.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = list.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = if (leftCount == 0) "All ticked off" else "$leftCount items left",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (leftCount > 0) {
                                            Badge(containerColor = accent, contentColor = Color.White) {
                                                Text(
                                                    text = leftCount.toString(),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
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

@Composable
private fun KidChoreCard(
    task: TaskEntity,
    subtasks: List<TaskSubtaskEntity>,
    onToggleTask: () -> Unit,
    onToggleSubtask: (TaskSubtaskEntity) -> Unit
) {
    val isDone = task.status == "done"
    val dueInfo = TaskVisuals.formatDueLabel(task.dueDate, task.dueTime, isDone = isDone)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleTask),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = isDone, onCheckedChange = { onToggleTask() })
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (isDone) TextDecoration.LineThrough else null,
                        color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    if (dueInfo != null) {
                        Text(
                            text = dueInfo.first,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dueInfo.second) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (subtasks.isNotEmpty()) {
                subtasks.sortedWith(
                    compareBy<TaskSubtaskEntity> { it.isCompleted }.thenBy { it.sortOrder }
                ).forEach { sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp)
                            .clickable { onToggleSubtask(sub) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = sub.isCompleted, onCheckedChange = { onToggleSubtask(sub) })
                        Text(
                            text = sub.title,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else null,
                            color = if (sub.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
