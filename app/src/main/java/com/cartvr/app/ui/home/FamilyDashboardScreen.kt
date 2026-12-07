package com.cartvr.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CalendarEventEntity
import com.cartvr.app.data.local.entity.HouseholdProfileEntity
import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.data.local.entity.LoyaltyCardEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.ShoppingItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskListEntity
import com.cartvr.app.data.preferences.ThemeMode
import com.cartvr.app.data.sync.SyncState
import com.cartvr.app.domain.CalendarRecurrence
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.ZarMoney
import com.cartvr.app.ui.calendar.CalendarVisuals
import com.cartvr.app.ui.components.ListVisuals
import com.cartvr.app.ui.components.SyncStatusPill
import com.cartvr.app.ui.loyalty.LoyaltyCardDisplayDialog
import com.cartvr.app.ui.tasks.TaskVisuals
import com.cartvr.app.ui.tasks.sortTasksSmartly
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun FamilyDashboardScreen(
    displayName: String,
    syncState: SyncState,
    themeMode: ThemeMode,
    lists: List<ShoppingListEntity>,
    allShoppingItems: List<ShoppingItemEntity>,
    taskLists: List<TaskListEntity>,
    tasks: List<TaskEntity>,
    calendarEvents: List<CalendarEventEntity>,
    profiles: List<HouseholdProfileEntity>,
    monthlySpendThisMonth: Double = 0.0,
    monthlyBudget: Double? = null,
    showItemPrices: Boolean = true,
    lowPantryCount: Int = 0,
    expiringPantryCount: Int = 0,
    loyaltyCards: List<LoyaltyCardEntity> = emptyList(),
    logbookEntries: List<LogbookEntryEntity> = emptyList(),
    onToggleTheme: (Boolean) -> Unit,
    onSyncClick: () -> Unit,
    onOpenShoppingTab: () -> Unit,
    onOpenShoppingList: (ShoppingListEntity) -> Unit,
    onOpenBudget: () -> Unit = {},
    onOpenPantryTab: () -> Unit = {},
    onOpenLoyaltyWallet: () -> Unit = {},
    onQuickAddShoppingItem: () -> Unit = {},
    onOpenAiRecipeImport: () -> Unit = {},
    onQuickAddTask: () -> Unit = {},
    onOpenTasksTab: () -> Unit,
    onToggleTaskDone: (TaskEntity) -> Unit,
    onOpenTask: (TaskEntity) -> Unit,
    onOpenCalendarTab: () -> Unit,
    onOpenEvent: (CalendarEventEntity, LocalDate) -> Unit,
    mealPlanEntries: List<MealPlanEntryEntity> = emptyList(),
    recipes: List<RecipeEntity> = emptyList(),
    onOpenMealsTab: () -> Unit = {},
    onOpenRecipe: (String) -> Unit = {},
    checklistCount: Int = 0,
    logbookCount: Int = 0,
    pinboardCount: Int = 0,
    onOpenHouseholdHub: (String) -> Unit = {}
) {
    val isCurrentlyDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var viewingLoyaltyCard by remember { mutableStateOf<LoyaltyCardEntity?>(null) }

    val today = remember { LocalDate.now() }
    val todayStr = remember(today) { today.toString() }
    val soonStr = remember(today) { today.plusDays(30).toString() }
    val headerDate = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
    }
    val greeting = remember {
        val hr = LocalTime.now().hour
        when {
            hr < 12 -> "Good morning"
            hr < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val dueTodayOrOverdue = remember(tasks, todayStr) {
        sortTasksSmartly(
            tasks.filter {
                it.status != "done" && !it.dueDate.isNullOrBlank() && it.dueDate <= todayStr
            }
        )
    }
    val overdueCount = remember(dueTodayOrOverdue, todayStr) {
        dueTodayOrOverdue.count { (it.dueDate ?: "") < todayStr }
    }
    val taskFolderMap = remember(taskLists) { taskLists.associateBy { it.id } }

    val upcomingEvents = remember(calendarEvents, today) {
        CalendarRecurrence.expandEventsInRange(calendarEvents, today, today.plusDays(7))
    }
    val todayEventsCount = remember(upcomingEvents, today) {
        upcomingEvents.count { it.occurrenceDate == today }
    }

    val activeListsSorted = remember(lists) { lists.sortedBy { it.name.lowercase() } }
    val remainingByList = remember(allShoppingItems) {
        allShoppingItems.filter { !it.isChecked }.groupBy { it.listId }.mapValues { it.value.size }
    }
    val totalToBuy = remember(remainingByList) { remainingByList.values.sum() }
    val recipeMap = remember(recipes) { recipes.associateBy { it.id } }
    val tonightDinner = remember(mealPlanEntries, todayStr) {
        mealPlanEntries.firstOrNull { it.planDate == todayStr && it.mealSlot.equals("dinner", ignoreCase = true) }
    }

    val dueSoonLogbook = remember(logbookEntries, soonStr) {
        logbookEntries
            .filter { !it.nextDueDate.isNullOrBlank() && it.nextDueDate <= soonStr }
            .sortedBy { it.nextDueDate }
    }

    val cardsSorted = remember(loyaltyCards) {
        loyaltyCards.sortedWith(compareBy<LoyaltyCardEntity> { it.storeName.lowercase() }.thenBy { it.cardName.lowercase() })
    }

    val budgetRatio: Float? = remember(showItemPrices, monthlySpendThisMonth, monthlyBudget) {
        if (showItemPrices && monthlyBudget != null && monthlyBudget > 0.0) {
            (monthlySpendThisMonth / monthlyBudget).toFloat().coerceAtLeast(0f)
        } else {
            null
        }
    }

    val hasAttentionItems = overdueCount > 0 ||
        dueSoonLogbook.isNotEmpty() ||
        lowPantryCount > 0 ||
        expiringPantryCount > 0 ||
        (budgetRatio != null && budgetRatio >= 0.80f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Time-Aware Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting, $displayName",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SyncStatusPill(syncState = syncState, onClick = onSyncClick)
                    IconButton(onClick = { onToggleTheme(isCurrentlyDark) }) {
                        Icon(
                            imageVector = if (isCurrentlyDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // 2. Hero "Today at a Glance" Card + Tonight's Dinner
        item {
            val heroGradient = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                )
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroStatTile(
                                value = dueTodayOrOverdue.size.toString(),
                                label = if (overdueCount > 0) "$overdueCount overdue" else "Tasks due",
                                isAlert = overdueCount > 0,
                                onClick = onOpenTasksTab,
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatTile(
                                value = todayEventsCount.toString(),
                                label = if (todayEventsCount == 1) "Event today" else "Events today",
                                isAlert = false,
                                onClick = onOpenCalendarTab,
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatTile(
                                value = totalToBuy.toString(),
                                label = if (totalToBuy == 1) "Item to buy" else "Items to buy",
                                isAlert = false,
                                onClick = onOpenShoppingTab,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val dinnerTitle = tonightDinner?.let { MealPlannerEngine.resolveMealTitle(it, recipeMap) }
                        val linkedRecipeId = tonightDinner?.recipeId?.takeIf { recipeMap.containsKey(it) }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (linkedRecipeId != null) onOpenRecipe(linkedRecipeId)
                                    else onOpenMealsTab()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restaurant,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Tonight's Dinner",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = dinnerTitle ?: "Tap to plan tonight's meal",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (dinnerTitle != null) FontWeight.SemiBold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Proactive "Needs Attention" Action Strip (auto-hidden when everything is clear)
        if (hasAttentionItems) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Needs attention",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (overdueCount > 0) {
                            AttentionPill(
                                icon = Icons.Rounded.WarningAmber,
                                label = "$overdueCount overdue task${if (overdueCount == 1) "" else "s"}",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = onOpenTasksTab
                            )
                        }
                        dueSoonLogbook.firstOrNull()?.let { logEntry ->
                            val dueIso = logEntry.nextDueDate.orEmpty()
                            val daysLeft = runCatching {
                                ChronoUnit.DAYS.between(today, LocalDate.parse(dueIso))
                            }.getOrNull()
                            val whenText = when {
                                daysLeft == null -> "due"
                                daysLeft < 0 -> "overdue"
                                daysLeft == 0L -> "due today"
                                else -> "in ${daysLeft}d"
                            }
                            val extra = if (dueSoonLogbook.size > 1) " (+${dueSoonLogbook.size - 1})" else ""
                            val isOver = (daysLeft ?: 0L) <= 0L
                            AttentionPill(
                                icon = Icons.Rounded.DirectionsCar,
                                label = "${logEntry.title} $whenText$extra",
                                containerColor = if (isOver) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                contentColor = if (isOver) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                onClick = { onOpenHouseholdHub("logbook") }
                            )
                        }
                        if (expiringPantryCount > 0) {
                            AttentionPill(
                                icon = Icons.Rounded.Inventory2,
                                label = "$expiringPantryCount expiring soon",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                onClick = onOpenPantryTab
                            )
                        }
                        if (lowPantryCount > 0) {
                            AttentionPill(
                                icon = Icons.Rounded.Inventory2,
                                label = "$lowPantryCount pantry low",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = onOpenPantryTab
                            )
                        }
                        if (budgetRatio != null && budgetRatio >= 0.80f) {
                            val pct = (budgetRatio * 100f).toInt()
                            val overBudget = budgetRatio >= 1.0f
                            AttentionPill(
                                icon = Icons.Rounded.ShoppingCart,
                                label = if (overBudget) "Budget $pct% (over)" else "Budget $pct% used",
                                containerColor = if (overBudget) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                contentColor = if (overBudget) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                onClick = onOpenBudget
                            )
                        }
                    }
                }
            }
        }

        // 4. 1-Tap Loyalty Cards Carousel (Instant till-ready barcode access)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreditCard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Loyalty Cards",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (cardsSorted.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = cardsSorted.size.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        TextButton(onClick = onOpenLoyaltyWallet) {
                            Text(if (cardsSorted.isEmpty()) "Add card" else "See all")
                        }
                    }

                    if (cardsSorted.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenLoyaltyWallet)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Keep all store cards 1 tap away",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Add Checkers, Woolworths, Dis-Chem, Clicks & more for quick till scanning.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            cardsSorted.forEach { card ->
                                val accent = ListVisuals.parseColor(card.accentColor)
                                val cardBrush = Brush.linearGradient(
                                    colors = listOf(accent, accent.copy(alpha = 0.78f))
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .width(152.dp)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { viewingLoyaltyCard = card }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(cardBrush)
                                            .padding(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = card.storeName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.QrCode2,
                                                    contentDescription = "Scan barcode",
                                                    tint = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = card.cardName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Tap to scan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.72f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .width(78.dp)
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onOpenLoyaltyWallet)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Manage cards",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. 4-Button Quick Actions Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.AddShoppingCart,
                    label = "Add Item",
                    onClick = onQuickAddShoppingItem,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "AI Recipe",
                    onClick = onOpenAiRecipeImport,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.CreditCard,
                    label = "All Cards",
                    onClick = onOpenLoyaltyWallet,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.DirectionsCar,
                    label = "Logbook",
                    onClick = { onOpenHouseholdHub("logbook") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 6. Today's & Overdue Tasks
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TaskAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Today's Tasks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (overdueCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = "$overdueCount overdue",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        TextButton(onClick = onOpenTasksTab) {
                            Text("See all")
                        }
                    }

                    if (dueTodayOrOverdue.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "All caught up for today!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onQuickAddTask) {
                                Text("+ Add task")
                            }
                        }
                    } else {
                        dueTodayOrOverdue.take(5).forEachIndexed { idx, task ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            val dueInfo = TaskVisuals.formatDueLabel(task.dueDate, task.dueTime, isDone = false)
                            val folderName = taskFolderMap[task.taskListId]?.name
                            val assigneeColor = TaskVisuals.memberColor(task.assignedTo, profiles)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTask(task) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = false,
                                    onCheckedChange = { onToggleTaskDone(task) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (task.priority == "urgent") {
                                            Icon(
                                                Icons.Rounded.Flag,
                                                contentDescription = "Urgent",
                                                tint = TaskVisuals.priorityColor("urgent"),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (dueInfo != null) {
                                            Text(
                                                text = dueInfo.first,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (dueInfo.second) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        if (!folderName.isNullOrBlank()) {
                                            Text(
                                                text = "• $folderName",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (task.assignedTo != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(assigneeColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (dueTodayOrOverdue.size > 5) {
                            Text(
                                text = "+ ${dueTodayOrOverdue.size - 5} more due tasks",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable(onClick = onOpenTasksTab)
                            )
                        }
                    }
                }
            }
        }

        // 7. Upcoming Calendar (Next 7 Days)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Upcoming Calendar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(onClick = onOpenCalendarTab) {
                            Text("See all")
                        }
                    }

                    if (upcomingEvents.isEmpty()) {
                        Text(
                            text = "No events in the next 7 days.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val dayFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()) }
                        upcomingEvents.take(4).forEach { occ ->
                            val accent = CalendarVisuals.resolveEventColor(occ.event, profiles)
                            val assignee = CalendarVisuals.resolveAssigneeLabel(occ.event, profiles)
                            val dayText = when (occ.occurrenceDate) {
                                today -> "Today"
                                today.plusDays(1) -> "Tomorrow"
                                else -> occ.occurrenceDate.format(dayFmt)
                            }
                            val timeText = CalendarVisuals.formatEventTimeRange(occ)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenEvent(occ.event, occ.occurrenceDate) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accent)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = occ.event.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$dayText • $timeText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = assignee,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Shopping Overview & Visual Monthly Budget Progress
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Shopping & Budget",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (totalToBuy == 0) {
                                        "Nothing left to buy"
                                    } else {
                                        "$totalToBuy item${if (totalToBuy == 1) "" else "s"} across ${activeListsSorted.size} list${if (activeListsSorted.size == 1) "" else "s"}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onOpenShoppingTab) {
                            Text("See all")
                        }
                    }

                    if (activeListsSorted.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeListsSorted.forEach { list ->
                                val remaining = remainingByList[list.id] ?: 0
                                val accent = ListVisuals.parseColor(list.colorHex)
                                val icon = ListVisuals.iconFor(list.iconKey)

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = accent.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenShoppingList(list) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = list.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (remaining > 0) {
                                            Badge(containerColor = accent, contentColor = Color.White) {
                                                Text(
                                                    text = remaining.toString(),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val showSpendSection = showItemPrices && (monthlySpendThisMonth > 0.0 || monthlyBudget != null)
                    if (showSpendSection) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenBudget)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Monthly Grocery Spend",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val budgetText = monthlyBudget?.let { " / ${ZarMoney.formatZar(it)}" }.orEmpty()
                                    Text(
                                        text = "${ZarMoney.formatZar(monthlySpendThisMonth)}$budgetText",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (budgetRatio != null && budgetRatio >= 1.0f) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                if (budgetRatio != null) {
                                    val barColor = when {
                                        budgetRatio >= 1.0f -> MaterialTheme.colorScheme.error
                                        budgetRatio >= 0.80f -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    LinearProgressIndicator(
                                        progress = { budgetRatio.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = barColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9. Household Hub (3-Column Shortcut Grid)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Household Hub",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(onClick = { onOpenHouseholdHub("checklists") }) {
                            Text("Open")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HouseholdGridTile(
                            icon = Icons.Rounded.Checklist,
                            title = "Checklists",
                            subtitle = if (checklistCount == 1) "1 list" else "$checklistCount lists",
                            badgeAlert = false,
                            onClick = { onOpenHouseholdHub("checklists") },
                            modifier = Modifier.weight(1f)
                        )
                        HouseholdGridTile(
                            icon = Icons.Rounded.MenuBook,
                            title = "Logbook",
                            subtitle = if (dueSoonLogbook.isNotEmpty()) {
                                "${dueSoonLogbook.size} due soon"
                            } else if (logbookCount == 1) {
                                "1 record"
                            } else {
                                "$logbookCount records"
                            },
                            badgeAlert = dueSoonLogbook.isNotEmpty(),
                            onClick = { onOpenHouseholdHub("logbook") },
                            modifier = Modifier.weight(1f)
                        )
                        HouseholdGridTile(
                            icon = Icons.Rounded.PushPin,
                            title = "Pinboard",
                            subtitle = if (pinboardCount == 1) "1 note" else "$pinboardCount notes",
                            badgeAlert = false,
                            onClick = { onOpenHouseholdHub("pinboard") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    viewingLoyaltyCard?.let { card ->
        LoyaltyCardDisplayDialog(
            card = card,
            onDismiss = { viewingLoyaltyCard = null },
            onSwitchCard = {
                viewingLoyaltyCard = null
                onOpenLoyaltyWallet()
            }
        )
    }
}

@Composable
private fun HeroStatTile(
    value: String,
    label: String,
    isAlert: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AttentionPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HouseholdGridTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeAlert: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (badgeAlert) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (badgeAlert) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                },
                fontWeight = if (badgeAlert) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuickAddShoppingItemDialog(
    shoppingLists: List<ShoppingListEntity>,
    onDismiss: () -> Unit,
    onAdd: (listId: String, rawInput: String) -> Unit,
    onOpenVoiceAdd: (listId: String) -> Unit = {}
) {
    var rawText by remember { mutableStateOf("") }
    var selectedListId by remember {
        mutableStateOf(
            shoppingLists.firstOrNull { it.isShared }?.id
                ?: shoppingLists.firstOrNull()?.id
                ?: ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Shopping Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Item (e.g. 2L Milk, Woolies coffee)") },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenVoiceAdd(selectedListId)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice quick-add",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (rawText.isNotBlank() && selectedListId.isNotBlank()) {
                                onAdd(selectedListId, rawText.trim())
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Text(
                    text = "Shopping list",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    shoppingLists.sortedBy { it.name.lowercase() }.forEach { list ->
                        FilterChip(
                            selected = list.id == selectedListId,
                            onClick = { selectedListId = list.id },
                            label = { Text(list.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(selectedListId, rawText.trim()) },
                enabled = rawText.isNotBlank() && selectedListId.isNotBlank()
            ) {
                Text("Add Item")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
