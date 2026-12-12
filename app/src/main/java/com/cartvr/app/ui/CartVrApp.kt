package com.cartvr.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cartvr.app.data.local.entity.CalendarEventEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskListEntity
import com.cartvr.app.domain.MealSlot
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.ZarMoney
import com.cartvr.app.ui.auth.AcceptInviteScreen
import com.cartvr.app.ui.auth.LoginScreen
import com.cartvr.app.ui.budget.MonthlyBudgetScreen
import com.cartvr.app.ui.calendar.CalendarScreen
import com.cartvr.app.ui.calendar.EventEditorSheet
import com.cartvr.app.ui.capture.PasteImportFallbackDialog
import com.cartvr.app.ui.capture.ShareImportSheet
import com.cartvr.app.ui.capture.VoiceQuickAddSheet
import com.cartvr.app.ui.capture.readClipboardText
import com.cartvr.app.ui.components.CreateListSheet
import com.cartvr.app.ui.components.JoinListDialog
import com.cartvr.app.ui.components.ListVisuals
import com.cartvr.app.ui.components.UpdateDialog
import com.cartvr.app.ui.family.ManageFamilyScreen
import com.cartvr.app.ui.home.FamilyDashboardScreen
import com.cartvr.app.ui.home.QuickAddShoppingItemDialog
import com.cartvr.app.ui.household.ChecklistDetailScreen
import com.cartvr.app.ui.household.HouseholdHubScreen
import com.cartvr.app.ui.household.HouseholdTab
import com.cartvr.app.ui.kids.KidsModeShell
import com.cartvr.app.ui.list.ListDetailScreen
import com.cartvr.app.ui.loyalty.LoyaltyWalletScreen
import com.cartvr.app.ui.meals.MealPlanSlotSheet
import com.cartvr.app.ui.meals.RecipeBrowserScreen
import com.cartvr.app.ui.meals.RecipeDetailScreen
import com.cartvr.app.ui.meals.RecipeEditorSheet
import com.cartvr.app.ui.meals.RecipeImportSheet
import com.cartvr.app.ui.meals.SendIngredientsSheet
import com.cartvr.app.ui.pantry.AddEditPantryItemSheet
import com.cartvr.app.ui.pantry.isLowOrEmpty
import com.cartvr.app.ui.scanner.BarcodeScannerDialog
import com.cartvr.app.ui.scanner.ScannedItemSheet
import com.cartvr.app.ui.settings.CalendarSyncScreen
import com.cartvr.app.ui.settings.DiagnosticsScreen
import com.cartvr.app.ui.settings.SettingsScreen
import com.cartvr.app.ui.shopping.ShoppingHubScreen
import com.cartvr.app.ui.shopping.ShoppingSubTab
import com.cartvr.app.ui.tasks.TaskEditorSheet
import com.cartvr.app.ui.tasks.TaskFolderScreen
import com.cartvr.app.ui.tasks.TaskFolderSheet
import com.cartvr.app.ui.tasks.TasksHubScreen
import com.cartvr.app.ui.theme.CartVRTheme
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Home),
    SHOPPING("shopping", "Shopping", Icons.Rounded.ShoppingCart),
    TASKS("tasks", "Tasks", Icons.Rounded.TaskAlt),
    CALENDAR("calendar", "Calendar", Icons.Rounded.CalendarMonth),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

private enum class AppScannerMode {
    SHOPPING_LIST,
    PANTRY_SCAN_IN,
    PANTRY_SCAN_OUT
}

@Composable
fun CartVrApp(viewModel: CartVrViewModel) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val sessionStatus by viewModel.sessionStatus.collectAsStateWithLifecycle()
    val authLoading by viewModel.authLoading.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val inviteFlowState by viewModel.inviteFlowState.collectAsStateWithLifecycle()

    CartVRTheme(themeMode = themeMode) {
        when (sessionStatus) {
            is SessionStatus.Initializing -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is SessionStatus.NotAuthenticated,
            is SessionStatus.RefreshFailure -> {
                if (inviteFlowState.showAcceptInvite) {
                    AcceptInviteScreen(
                        state = inviteFlowState,
                        onPreviewCode = { viewModel.previewFamilyInvite(it) },
                        onAcceptInvite = { code, email, password, name ->
                            viewModel.acceptFamilyInvite(code, email, password, name)
                        },
                        onBackToLogin = { viewModel.closeAcceptInviteScreen() }
                    )
                } else {
                    LoginScreen(
                        isLoading = authLoading,
                        errorMessage = authError,
                        onSignIn = { email, password -> viewModel.signIn(email, password) },
                        onOpenAcceptInvite = { viewModel.openAcceptInviteScreen() }
                    )
                }
            }

            is SessionStatus.Authenticated -> {
                AuthenticatedApp(viewModel = viewModel)
            }
        }

        if (updateState.availableUpdate != null) {
            UpdateDialog(
                state = updateState,
                onUpdateNow = { viewModel.startUpdateDownload() },
                onOpenSettings = { viewModel.openInstallUnknownAppsSettings() },
                onDismiss = { viewModel.dismissUpdateDialog() }
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(viewModel: CartVrViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val householdName by viewModel.householdName.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminPreviewKidMode by viewModel.adminPreviewKidMode.collectAsStateWithLifecycle()
    val effectiveKidMode by viewModel.effectiveKidMode.collectAsStateWithLifecycle()
    val cachedDisplayName by viewModel.displayName.collectAsStateWithLifecycle()
    val resolvedDisplayName = cachedDisplayName ?: viewModel.userDisplayName()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val lastSyncError by viewModel.lastSyncError.collectAsStateWithLifecycle()
    val familyState by viewModel.familyState.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val listMembers by viewModel.listMembers.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allItems by viewModel.allShoppingItems.collectAsStateWithLifecycle()
    val regulars by viewModel.regularItems.collectAsStateWithLifecycle()
    val history by viewModel.itemHistory.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val joinState by viewModel.joinState.collectAsStateWithLifecycle()
    val joinedListEvent by viewModel.joinedListEvent.collectAsStateWithLifecycle()
    val pendingNotificationListId by viewModel.pendingNotificationListId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val notifyOnChecked by viewModel.notifyOnChecked.collectAsStateWithLifecycle()
    val liveModeEnabled by viewModel.liveModeEnabled.collectAsStateWithLifecycle()
    val liveModeDurationHours by viewModel.liveModeDurationHours.collectAsStateWithLifecycle()
    val liveModeStopAtMs by viewModel.liveModeStopAtMs.collectAsStateWithLifecycle()
    val morningSummaryEnabled by viewModel.morningSummaryEnabled.collectAsStateWithLifecycle()
    val morningSummaryHour by viewModel.morningSummaryHour.collectAsStateWithLifecycle()
    val morningSummaryMinute by viewModel.morningSummaryMinute.collectAsStateWithLifecycle()
    val defaultEventReminderMinutes by viewModel.defaultEventReminderMinutes.collectAsStateWithLifecycle()
    val notifyTaskAssignments by viewModel.notifyTaskAssignments.collectAsStateWithLifecycle()
    val notifySharedCalendar by viewModel.notifySharedCalendar.collectAsStateWithLifecycle()
    val pendingDashboardEvent by viewModel.pendingDashboardEvent.collectAsStateWithLifecycle()
    val pendingNotificationTaskId by viewModel.pendingNotificationTaskId.collectAsStateWithLifecycle()
    val pendingNotificationEvent by viewModel.pendingNotificationEvent.collectAsStateWithLifecycle()
    val householdProfiles by viewModel.householdProfiles.collectAsStateWithLifecycle()
    val taskLists by viewModel.taskLists.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val taskSubtasks by viewModel.taskSubtasks.collectAsStateWithLifecycle()
    val calendarEvents by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val loyaltyCards by viewModel.loyaltyCards.collectAsStateWithLifecycle()
    val isLookingUpBarcode by viewModel.isLookingUpBarcode.collectAsStateWithLifecycle()
    val scannedBarcodeResult by viewModel.scannedBarcodeResult.collectAsStateWithLifecycle()
    val keepScreenAwakeOnList by viewModel.keepScreenAwakeOnList.collectAsStateWithLifecycle()
    val keepScreenAwakeInLiveMode by viewModel.keepScreenAwakeInLiveMode.collectAsStateWithLifecycle()
    val showItemPrices by viewModel.showItemPrices.collectAsStateWithLifecycle()
    val monthlyGroceryBudget by viewModel.monthlyGroceryBudget.collectAsStateWithLifecycle()
    val groceryTrips by viewModel.groceryTrips.collectAsStateWithLifecycle()
    val pantryItems by viewModel.pantryItems.collectAsStateWithLifecycle()
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val recipeIngredients by viewModel.recipeIngredients.collectAsStateWithLifecycle()
    val mealPlanEntries by viewModel.mealPlanEntries.collectAsStateWithLifecycle()
    val reusableChecklists by viewModel.reusableChecklists.collectAsStateWithLifecycle()
    val reusableChecklistItems by viewModel.reusableChecklistItems.collectAsStateWithLifecycle()
    val logbookEntries by viewModel.logbookEntries.collectAsStateWithLifecycle()
    val pinboardNotes by viewModel.pinboardNotes.collectAsStateWithLifecycle()
    val calendarSyncConfigs by viewModel.calendarSyncConfigs.collectAsStateWithLifecycle()
    val googleCalendarAccountEmail by viewModel.googleCalendarAccountEmail.collectAsStateWithLifecycle()
    val googleCalendarLastSyncedAt by viewModel.googleCalendarLastSyncedAt.collectAsStateWithLifecycle()
    val googleCalendarLastError by viewModel.googleCalendarLastError.collectAsStateWithLifecycle()
    val googleCalendarNeedsReauth by viewModel.googleCalendarNeedsReauth.collectAsStateWithLifecycle()
    val googleWritableCalendarIds by viewModel.googleWritableCalendarIds.collectAsStateWithLifecycle()
    val isSyncingGoogleCalendar by viewModel.isSyncingGoogleCalendar.collectAsStateWithLifecycle()
    val googleConsentIntent by viewModel.googleConsentIntent.collectAsStateWithLifecycle()
    val actionableBanner by viewModel.actionableBanner.collectAsStateWithLifecycle()
    val pendingSharedText by viewModel.pendingSharedText.collectAsStateWithLifecycle()
    val pendingSharedRecipe by viewModel.pendingSharedRecipe.collectAsStateWithLifecycle()
    val pendingQuickAddEvent by viewModel.pendingQuickAddEvent.collectAsStateWithLifecycle()
    val pendingScannerListId by viewModel.pendingScannerListId.collectAsStateWithLifecycle()

    val currentMonthPrefix = remember { YearMonth.now().toString() }
    val monthSpent = remember(groceryTrips, currentMonthPrefix) {
        ZarMoney.sumZar(groceryTrips.filter { it.tripDate.startsWith(currentMonthPrefix) }.map { it.totalAmount })
    }
    val lowPantryCount = remember(pantryItems) { pantryItems.count { it.isLowOrEmpty() } }
    val expiringPantryCount = remember(pantryItems) {
        val cutoff = LocalDate.now().plusDays(5).toString()
        pantryItems.count {
            it.deletedAt == null &&
                it.quantity > 0.0 &&
                !it.expiryDate.isNullOrBlank() &&
                it.expiryDate <= cutoff
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var selectedShoppingSubTab by rememberSaveable { mutableStateOf(ShoppingSubTab.LISTS) }
    var selectedCalendarDateIso by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val selectedCalendarDate = remember(selectedCalendarDateIso) {
        runCatching { LocalDate.parse(selectedCalendarDateIso) }.getOrDefault(LocalDate.now())
    }

    var dashboardQuickAddExpanded by remember { mutableStateOf(false) }
    var showQuickAddShoppingDialog by remember { mutableStateOf(false) }

    var showListSheet by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf<ShoppingListEntity?>(null) }

    var showTaskFolderSheet by remember { mutableStateOf(false) }
    var editingTaskFolder by remember { mutableStateOf<TaskListEntity?>(null) }
    var showTaskEditorSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskEditorFolderId by remember { mutableStateOf("") }
    var taskEditorInitialStatus by remember { mutableStateOf("todo") }

    var showEventSheet by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var editingEventOccurrenceDate by remember { mutableStateOf(LocalDate.now()) }

    var showBarcodeScanner by remember { mutableStateOf(false) }
    var scannerMode by remember { mutableStateOf(AppScannerMode.SHOPPING_LIST) }
    var scannerTargetListId by remember { mutableStateOf<String?>(null) }
    var showVoiceQuickAdd by remember { mutableStateOf(false) }
    var voiceTargetListId by remember { mutableStateOf<String?>(null) }
    var showPasteFallbackDialog by remember { mutableStateOf(false) }
    var shareImportInitialListId by remember { mutableStateOf<String?>(null) }

    var showPantrySheet by remember { mutableStateOf(false) }
    var editingPantryItem by remember { mutableStateOf<PantryItemEntity?>(null) }
    var pantryPrefilledName by remember { mutableStateOf("") }
    var pantryPrefilledBarcode by remember { mutableStateOf<String?>(null) }

    var showRecipeEditorSheet by remember { mutableStateOf(false) }
    var editingRecipe by remember { mutableStateOf<RecipeEntity?>(null) }
    var showRecipeImportSheet by remember { mutableStateOf(false) }
    var recipeBrowserUrl by remember { mutableStateOf<String?>(null) }
    var pendingRecipeDraft by remember { mutableStateOf<ParsedRecipeDraft?>(null) }

    var showMealPlanSlotSheet by remember { mutableStateOf(false) }
    var editingMealEntry by remember { mutableStateOf<MealPlanEntryEntity?>(null) }
    var mealPlanInitialDate by remember { mutableStateOf(LocalDate.now()) }
    var mealPlanInitialSlot by remember { mutableStateOf(MealSlot.DINNER) }
    var mealPlanPreselectedRecipeId by remember { mutableStateOf<String?>(null) }
    var mealPlanPreselectedServings by remember { mutableStateOf<Int?>(null) }

    var showSendIngredientsSheet by remember { mutableStateOf(false) }
    var sendIngredientsRecipe by remember { mutableStateOf<RecipeEntity?>(null) }
    var sendIngredientsServings by remember { mutableStateOf<Int?>(null) }
    var sendIngredientsWeekStart by remember { mutableStateOf<LocalDate?>(null) }

    fun triggerPasteImport(preferredListId: String? = null) {
        shareImportInitialListId = preferredListId
        val clip = readClipboardText(context)
        if (!clip.isNullOrBlank()) {
            viewModel.handleIncomingSharedText(clip)
        } else {
            showPasteFallbackDialog = true
        }
    }

    fun navigateToTopTab(tab: TopTab) {
        dashboardQuickAddExpanded = false
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showBottomBar = currentRoute in TopTab.entries.map { it.route }
    val isDashboard = currentRoute == TopTab.DASHBOARD.route
    val showShoppingFab = currentRoute == TopTab.SHOPPING.route && selectedShoppingSubTab == ShoppingSubTab.LISTS
    val showTasksFab = currentRoute == TopTab.TASKS.route && taskLists.isNotEmpty()
    val showCalendarFab = currentRoute == TopTab.CALENDAR.route
    val showFab = isDashboard || showShoppingFab || showTasksFab || showCalendarFab

    LaunchedEffect(currentRoute, backStackEntry) {
        if (currentRoute != TopTab.DASHBOARD.route) {
            dashboardQuickAddExpanded = false
        }
        val activeListId = if (currentRoute == "list/{listId}") {
            backStackEntry?.arguments?.getString("listId")
        } else {
            null
        }
        viewModel.setActiveOpenListId(activeListId)
    }

    LaunchedEffect(pendingNotificationListId) {
        val targetListId = pendingNotificationListId ?: return@LaunchedEffect
        viewModel.consumePendingNotificationListId()
        navController.navigate("list/$targetListId") {
            launchSingleTop = true
        }
    }

    LaunchedEffect(pendingDashboardEvent) {
        if (!pendingDashboardEvent) return@LaunchedEffect
        viewModel.consumePendingDashboardEvent()
        navigateToTopTab(TopTab.DASHBOARD)
    }

    LaunchedEffect(pendingQuickAddEvent) {
        if (!pendingQuickAddEvent) return@LaunchedEffect
        viewModel.consumePendingQuickAddEvent()
        navigateToTopTab(TopTab.DASHBOARD)
        dashboardQuickAddExpanded = true
    }

    LaunchedEffect(pendingScannerListId) {
        val targetListId = pendingScannerListId ?: return@LaunchedEffect
        viewModel.consumePendingScannerListId()
        scannerMode = AppScannerMode.SHOPPING_LIST
        scannerTargetListId = targetListId
        viewModel.clearScannedBarcode()
        showBarcodeScanner = true
    }

    LaunchedEffect(pendingNotificationTaskId, tasks) {
        val targetTaskId = pendingNotificationTaskId ?: return@LaunchedEffect
        val targetTask = tasks.firstOrNull { it.id == targetTaskId } ?: return@LaunchedEffect
        viewModel.consumePendingNotificationTaskId()
        editingTask = targetTask
        taskEditorFolderId = targetTask.taskListId
        taskEditorInitialStatus = targetTask.status
        showTaskEditorSheet = true
    }

    LaunchedEffect(pendingNotificationEvent, calendarEvents) {
        val pair = pendingNotificationEvent ?: return@LaunchedEffect
        val targetEvent = calendarEvents.firstOrNull { it.id == pair.first } ?: return@LaunchedEffect
        viewModel.consumePendingNotificationEvent()
        val occDate = pair.second?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        selectedCalendarDateIso = occDate.toString()
        navigateToTopTab(TopTab.CALENDAR)
        editingEvent = targetEvent
        editingEventOccurrenceDate = occDate
        showEventSheet = true
    }

    LaunchedEffect(joinedListEvent) {
        val joined = joinedListEvent ?: return@LaunchedEffect
        viewModel.consumeJoinedListEvent()
        navController.navigate("list/${joined.id}")
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        viewModel.consumeStatusBanner()
        snackbarHostState.showSnackbar(msg)
    }

    LaunchedEffect(actionableBanner) {
        val banner = actionableBanner ?: return@LaunchedEffect
        viewModel.consumeActionableBanner()
        val result = snackbarHostState.showSnackbar(
            message = banner.message,
            actionLabel = banner.actionLabel,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.addPantryItemToShoppingList(banner.pantryItem)
        }
    }

    if (effectiveKidMode) {
        KidsModeShell(
            displayName = resolvedDisplayName,
            currentUserId = viewModel.currentUserId(),
            isAdminPreview = isAdmin && adminPreviewKidMode,
            syncState = syncState,
            themeMode = themeMode,
            tasks = tasks,
            subtasks = taskSubtasks,
            events = calendarEvents,
            profiles = householdProfiles,
            lists = lists,
            listMembers = listMembers,
            allShoppingItems = allItems,
            categories = categories,
            regulars = regulars,
            history = history,
            onExitAdminPreview = { viewModel.setAdminPreviewKidMode(false) },
            onToggleTheme = { isDark -> viewModel.toggleQuickTheme(isDark) },
            onSyncClick = { viewModel.syncNow() },
            onToggleTaskDone = { task ->
                viewModel.setTaskStatus(task, if (task.status == "done") "todo" else "done")
            },
            onToggleSubtask = { sub -> viewModel.toggleSubtask(sub) },
            onAddShoppingItem = { listId, catId, name, qty, note ->
                viewModel.addShoppingItem(listId, catId, name, qty, note)
            },
            onToggleShoppingItemChecked = { item -> viewModel.toggleItemChecked(item) },
            onSignOut = { viewModel.signOut() }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.imePadding()) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateToTopTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                if (isDashboard) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(visible = dashboardQuickAddExpanded) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp
                                    ) {
                                        Text(
                                            text = "Shopping Item",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    SmallFloatingActionButton(
                                        onClick = {
                                            dashboardQuickAddExpanded = false
                                            if (lists.isNotEmpty()) {
                                                showQuickAddShoppingDialog = true
                                            } else {
                                                editingList = null
                                                showListSheet = true
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.ShoppingCart, contentDescription = "Add shopping item")
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp
                                    ) {
                                        Text(
                                            text = "Voice Add",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    SmallFloatingActionButton(
                                        onClick = {
                                            dashboardQuickAddExpanded = false
                                            if (lists.isNotEmpty()) {
                                                voiceTargetListId = lists.firstOrNull { it.isShared }?.id
                                                    ?: lists.firstOrNull()?.id
                                                showVoiceQuickAdd = true
                                            } else {
                                                editingList = null
                                                showListSheet = true
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Mic, contentDescription = "Voice quick-add")
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp
                                    ) {
                                        Text(
                                            text = "New Task",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    SmallFloatingActionButton(
                                        onClick = {
                                            dashboardQuickAddExpanded = false
                                            if (taskLists.isNotEmpty()) {
                                                editingTask = null
                                                taskEditorFolderId = taskLists.first().id
                                                taskEditorInitialStatus = "todo"
                                                showTaskEditorSheet = true
                                            } else {
                                                editingTaskFolder = null
                                                showTaskFolderSheet = true
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.TaskAlt, contentDescription = "Add task")
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp
                                    ) {
                                        Text(
                                            text = "Calendar Event",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    SmallFloatingActionButton(
                                        onClick = {
                                            dashboardQuickAddExpanded = false
                                            editingEvent = null
                                            editingEventOccurrenceDate = LocalDate.now()
                                            showEventSheet = true
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Event, contentDescription = "Add event")
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp
                                    ) {
                                        Text(
                                            text = "Paste / Import",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    SmallFloatingActionButton(
                                        onClick = {
                                            dashboardQuickAddExpanded = false
                                            triggerPasteImport(null)
                                        }
                                    ) {
                                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste or import list")
                                    }
                                }
                            }
                        }

                        FloatingActionButton(
                            onClick = { dashboardQuickAddExpanded = !dashboardQuickAddExpanded },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Icon(
                                imageVector = if (dashboardQuickAddExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = "Quick Add"
                            )
                        }
                    }
                } else {
                    ExtendedFloatingActionButton(
                        onClick = {
                            when {
                                showTasksFab -> {
                                    editingTask = null
                                    taskEditorFolderId = taskLists.firstOrNull()?.id ?: ""
                                    taskEditorInitialStatus = "todo"
                                    showTaskEditorSheet = true
                                }
                                showCalendarFab -> {
                                    editingEvent = null
                                    editingEventOccurrenceDate = selectedCalendarDate
                                    showEventSheet = true
                                }
                                else -> {
                                    editingList = null
                                    showListSheet = true
                                }
                            }
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = {
                            Text(
                                when {
                                    showTasksFab -> "New Task"
                                    showCalendarFab -> "New Event"
                                    else -> "New List"
                                }
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.DASHBOARD.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(TopTab.DASHBOARD.route) {
                FamilyDashboardScreen(
                    displayName = resolvedDisplayName,
                    syncState = syncState,
                    themeMode = themeMode,
                    lists = lists,
                    allShoppingItems = allItems,
                    taskLists = taskLists,
                    tasks = tasks,
                    calendarEvents = calendarEvents,
                    profiles = householdProfiles,
                    monthlySpendThisMonth = monthSpent,
                    monthlyBudget = monthlyGroceryBudget,
                    showItemPrices = showItemPrices,
                    lowPantryCount = lowPantryCount,
                    expiringPantryCount = expiringPantryCount,
                    loyaltyCards = loyaltyCards,
                    logbookEntries = logbookEntries,
                    onToggleTheme = { isDark -> viewModel.toggleQuickTheme(isDark) },
                    onSyncClick = { viewModel.syncNow() },
                    onOpenShoppingTab = { navigateToTopTab(TopTab.SHOPPING) },
                    onOpenShoppingList = { list -> navController.navigate("list/${list.id}") },
                    onOpenBudget = { navController.navigate("budget") },
                    onOpenPantryTab = {
                        selectedShoppingSubTab = ShoppingSubTab.PANTRY
                        navigateToTopTab(TopTab.SHOPPING)
                    },
                    onOpenLoyaltyWallet = { navController.navigate("loyalty_cards") },
                    onQuickAddShoppingItem = { showQuickAddShoppingDialog = true },
                    onOpenAiRecipeImport = { showRecipeImportSheet = true },
                    onQuickAddTask = {
                        editingTask = null
                        taskEditorFolderId = taskLists.firstOrNull()?.id.orEmpty()
                        taskEditorInitialStatus = "todo"
                        showTaskEditorSheet = true
                    },
                    onOpenTasksTab = { navigateToTopTab(TopTab.TASKS) },
                    onToggleTaskDone = { task ->
                        viewModel.setTaskStatus(task, if (task.status == "done") "todo" else "done")
                    },
                    onOpenTask = { task ->
                        editingTask = task
                        taskEditorFolderId = task.taskListId
                        taskEditorInitialStatus = task.status
                        showTaskEditorSheet = true
                    },
                    onOpenCalendarTab = { navigateToTopTab(TopTab.CALENDAR) },
                    onOpenEvent = { event, occDate ->
                        editingEvent = event
                        editingEventOccurrenceDate = occDate
                        showEventSheet = true
                    },
                    mealPlanEntries = mealPlanEntries,
                    recipes = recipes,
                    onOpenMealsTab = {
                        selectedShoppingSubTab = ShoppingSubTab.MEALS
                        navigateToTopTab(TopTab.SHOPPING)
                    },
                    onOpenRecipe = { recipeId ->
                        navController.navigate("recipe/$recipeId")
                    },
                    checklistCount = reusableChecklists.size,
                    logbookCount = logbookEntries.size,
                    pinboardCount = pinboardNotes.size,
                    onOpenHouseholdHub = { tabKey ->
                        navController.navigate("household/$tabKey")
                    }
                )
            }
            composable(TopTab.SHOPPING.route) {
                ShoppingHubScreen(
                    selectedSubTab = selectedShoppingSubTab,
                    onSubTabSelected = { selectedShoppingSubTab = it },
                    displayName = resolvedDisplayName,
                    currentUserId = viewModel.currentUserId(),
                    isAdmin = isAdmin,
                    syncState = syncState,
                    themeMode = themeMode,
                    lists = lists,
                    listMembers = listMembers,
                    allItems = allItems,
                    regulars = regulars,
                    categories = categories,
                    pantryItems = pantryItems,
                    groceryTrips = groceryTrips,
                    monthlyBudget = monthlyGroceryBudget,
                    showItemPrices = showItemPrices,
                    onToggleTheme = { isDark -> viewModel.toggleQuickTheme(isDark) },
                    onSyncClick = { viewModel.syncNow() },
                    onOpenJoinDialog = { viewModel.openJoinDialog() },
                    onOpenLoyaltyWallet = { navController.navigate("loyalty_cards") },
                    onOpenBarcodeScanner = {
                        scannerMode = AppScannerMode.SHOPPING_LIST
                        scannerTargetListId = lists.firstOrNull()?.id
                        viewModel.clearScannedBarcode()
                        showBarcodeScanner = true
                    },
                    onOpenPasteImport = { triggerPasteImport(null) },
                    onOpenBudget = { navController.navigate("budget") },
                    onListClick = { list -> navController.navigate("list/${list.id}") },
                    onEditList = { list ->
                        editingList = list
                        showListSheet = true
                    },
                    onShareList = { list ->
                        viewModel.prepareShare(list) { shared ->
                            val code = shared.shareCode ?: return@prepareShare
                            ListVisuals.launchShareSheet(context, shared.name, code)
                        }
                    },
                    onMakePrivate = { list -> viewModel.makeListPrivate(list) },
                    onDeleteList = { list -> viewModel.deleteList(list) },
                    onLeaveList = { list -> viewModel.leaveSharedList(list) },
                    onAddRegularToList = { regular ->
                        val fallbackList = lists.firstOrNull() ?: return@ShoppingHubScreen
                        viewModel.addRegularToList(regular, fallbackList.id)
                    },
                    onSaveRegular = { name, qty, listId, categoryId, existingId ->
                        viewModel.saveRegularItem(name, qty, listId, categoryId, existingId)
                    },
                    onDeleteRegular = { regular ->
                        viewModel.deleteRegularItem(regular)
                    },
                    onPantryScanIn = {
                        scannerMode = AppScannerMode.PANTRY_SCAN_IN
                        viewModel.clearScannedBarcode()
                        showBarcodeScanner = true
                    },
                    onPantryScanOut = {
                        scannerMode = AppScannerMode.PANTRY_SCAN_OUT
                        viewModel.clearScannedBarcode()
                        showBarcodeScanner = true
                    },
                    onPantryAddManual = {
                        editingPantryItem = null
                        pantryPrefilledName = ""
                        pantryPrefilledBarcode = null
                        showPantrySheet = true
                    },
                    onPantryEditItem = { item ->
                        editingPantryItem = item
                        pantryPrefilledName = ""
                        pantryPrefilledBarcode = null
                        showPantrySheet = true
                    },
                    onPantryAdjustQuantity = { item, delta ->
                        viewModel.adjustPantryQuantity(item, delta)
                    },
                    onPantryAddToShoppingList = { item ->
                        viewModel.addPantryItemToShoppingList(item)
                    },
                    recipes = recipes,
                    recipeIngredients = recipeIngredients,
                    mealPlanEntries = mealPlanEntries,
                    onOpenRecipe = { recipe ->
                        navController.navigate("recipe/${recipe.id}")
                    },
                    onCreateRecipe = {
                        editingRecipe = null
                        pendingRecipeDraft = null
                        showRecipeEditorSheet = true
                    },
                    onImportRecipe = {
                        showRecipeImportSheet = true
                    },
                    onPlanRecipe = { recipe ->
                        editingMealEntry = null
                        mealPlanInitialDate = LocalDate.now()
                        mealPlanInitialSlot = MealSlot.DINNER
                        mealPlanPreselectedRecipeId = recipe.id
                        mealPlanPreselectedServings = recipe.servings
                        showMealPlanSlotSheet = true
                    },
                    onAddMealSlot = { date, slot ->
                        editingMealEntry = null
                        mealPlanInitialDate = date
                        mealPlanInitialSlot = slot
                        mealPlanPreselectedRecipeId = null
                        mealPlanPreselectedServings = null
                        showMealPlanSlotSheet = true
                    },
                    onEditMealSlot = { entry ->
                        editingMealEntry = entry
                        mealPlanInitialDate = runCatching { LocalDate.parse(entry.planDate) }.getOrDefault(LocalDate.now())
                        mealPlanInitialSlot = MealSlot.fromKey(entry.mealSlot)
                        mealPlanPreselectedRecipeId = entry.recipeId
                        mealPlanPreselectedServings = entry.servingsOverride
                        showMealPlanSlotSheet = true
                    },
                    onShopWeek = { weekStart ->
                        sendIngredientsRecipe = null
                        sendIngredientsServings = null
                        sendIngredientsWeekStart = weekStart
                        showSendIngredientsSheet = true
                    }
                )
            }

            composable(TopTab.TASKS.route) {
                TasksHubScreen(
                    displayName = resolvedDisplayName,
                    currentUserId = viewModel.currentUserId(),
                    syncState = syncState,
                    themeMode = themeMode,
                    folders = taskLists,
                    tasks = tasks,
                    subtasks = taskSubtasks,
                    profiles = householdProfiles,
                    onToggleTheme = { isDark -> viewModel.toggleQuickTheme(isDark) },
                    onSyncClick = { viewModel.syncNow() },
                    onFolderClick = { folder -> navController.navigate("task_folder/${folder.id}") },
                    onCreateFolder = {
                        editingTaskFolder = null
                        showTaskFolderSheet = true
                    },
                    onEditFolder = { folder ->
                        editingTaskFolder = folder
                        showTaskFolderSheet = true
                    },
                    onToggleFolderPrivacy = { folder ->
                        viewModel.saveTaskList(
                            existing = folder,
                            name = folder.name,
                            iconKey = folder.iconKey,
                            colorHex = folder.colorHex,
                            isShared = !folder.isShared,
                            defaultView = folder.defaultView
                        )
                    },
                    onDeleteFolder = { folder -> viewModel.deleteTaskList(folder) },
                    onToggleTaskDone = { task ->
                        viewModel.setTaskStatus(task, if (task.status == "done") "todo" else "done")
                    },
                    onTaskClick = { task ->
                        editingTask = task
                        taskEditorFolderId = task.taskListId
                        taskEditorInitialStatus = task.status
                        showTaskEditorSheet = true
                    },
                    onOpenChecklists = {
                        navController.navigate("household/checklists")
                    }
                )
            }

            composable(
                route = "task_folder/{folderId}",
                arguments = listOf(navArgument("folderId") { type = NavType.StringType })
            ) { entry ->
                val folderId = entry.arguments?.getString("folderId") ?: return@composable
                val folder = taskLists.firstOrNull { it.id == folderId }
                if (folder != null) {
                    val folderTasks = tasks.filter { it.taskListId == folder.id }
                    TaskFolderScreen(
                        folder = folder,
                        tasks = folderTasks,
                        subtasks = taskSubtasks,
                        profiles = householdProfiles,
                        onBack = { navController.popBackStack() },
                        onToggleViewMode = { view -> viewModel.updateTaskListDefaultView(folder, view) },
                        onEditFolder = {
                            editingTaskFolder = folder
                            showTaskFolderSheet = true
                        },
                        onDeleteFolder = {
                            viewModel.deleteTaskList(folder)
                            navController.popBackStack()
                        },
                        onCreateTask = { initialStatus ->
                            editingTask = null
                            taskEditorFolderId = folder.id
                            taskEditorInitialStatus = initialStatus
                            showTaskEditorSheet = true
                        },
                        onEditTask = { task ->
                            editingTask = task
                            taskEditorFolderId = task.taskListId
                            taskEditorInitialStatus = task.status
                            showTaskEditorSheet = true
                        },
                        onSetTaskStatus = { task, status ->
                            viewModel.setTaskStatus(task, status)
                        }
                    )
                }
            }

            composable(TopTab.CALENDAR.route) {
                CalendarScreen(
                    syncState = syncState,
                    themeMode = themeMode,
                    selectedDate = selectedCalendarDate,
                    onSelectDate = { selectedCalendarDateIso = it.toString() },
                    events = calendarEvents,
                    tasks = tasks,
                    taskLists = taskLists,
                    subtasks = taskSubtasks,
                    profiles = householdProfiles,
                    onToggleTheme = { isDark -> viewModel.toggleQuickTheme(isDark) },
                    onSyncClick = { viewModel.syncNow() },
                    onEventClick = { event, occDate ->
                        editingEvent = event
                        editingEventOccurrenceDate = occDate
                        showEventSheet = true
                    },
                    onTaskClick = { task ->
                        editingTask = task
                        taskEditorFolderId = task.taskListId
                        taskEditorInitialStatus = task.status
                        showTaskEditorSheet = true
                    },
                    onToggleTaskDone = { task ->
                        viewModel.setTaskStatus(task, if (task.status == "done") "todo" else "done")
                    },
                    mealPlanEntries = mealPlanEntries,
                    recipes = recipes,
                    onMealClick = { entry ->
                        val linkedId = entry.recipeId?.takeIf { id -> recipes.any { it.id == id } }
                        if (linkedId != null) {
                            navController.navigate("recipe/$linkedId")
                        } else {
                            editingMealEntry = entry
                            mealPlanInitialDate = runCatching { LocalDate.parse(entry.planDate) }.getOrDefault(LocalDate.now())
                            mealPlanInitialSlot = MealSlot.fromKey(entry.mealSlot)
                            mealPlanPreselectedRecipeId = entry.recipeId
                            mealPlanPreselectedServings = entry.servingsOverride
                            showMealPlanSlotSheet = true
                        }
                    }
                )
            }

            composable(TopTab.SETTINGS.route) {
                val myAccentColor = householdProfiles
                    .firstOrNull { it.userId == viewModel.currentUserId() }
                    ?.accentColor
                    ?: "#0D9488"

                SettingsScreen(
                    displayName = resolvedDisplayName,
                    userEmail = viewModel.userEmail(),
                    householdName = householdName ?: "Janse van Rensburg",
                    isAdmin = isAdmin,
                    themeMode = themeMode,
                    myAccentColor = myAccentColor,
                    lastSyncError = lastSyncError,
                    updateState = updateState,
                    notificationsEnabled = notificationsEnabled,
                    notifyOnChecked = notifyOnChecked,
                    liveModeEnabled = liveModeEnabled,
                    liveModeDurationHours = liveModeDurationHours,
                    liveModeStopAtMs = liveModeStopAtMs,
                    morningSummaryEnabled = morningSummaryEnabled,
                    morningSummaryHour = morningSummaryHour,
                    morningSummaryMinute = morningSummaryMinute,
                    defaultEventReminderMinutes = defaultEventReminderMinutes,
                    notifyTaskAssignments = notifyTaskAssignments,
                    notifySharedCalendar = notifySharedCalendar,
                    keepScreenAwakeOnList = keepScreenAwakeOnList,
                    keepScreenAwakeInLiveMode = keepScreenAwakeInLiveMode,
                    showItemPrices = showItemPrices,
                    onThemeSelected = { viewModel.setThemeMode(it) },
                    onAccentColorSelected = { viewModel.updateMyAccentColor(it) },
                    onNotificationsEnabledChanged = { viewModel.setNotificationsEnabled(it) },
                    onNotifyOnCheckedChanged = { viewModel.setNotifyOnChecked(it) },
                    onLiveModeEnabledChanged = { viewModel.setLiveModeEnabled(it) },
                    onLiveModeDurationChanged = { viewModel.setLiveModeDurationHours(it) },
                    onPreviewChime = { viewModel.previewNotificationChime() },
                    onOpenSoundSettings = { viewModel.openNotificationChannelSettings() },
                    onMorningSummaryEnabledChanged = { viewModel.setMorningSummaryEnabled(it) },
                    onMorningSummaryTimeChanged = { h, m -> viewModel.setMorningSummaryTime(h, m) },
                    onDefaultEventReminderChanged = { viewModel.setDefaultEventReminderMinutes(it) },
                    onNotifyTaskAssignmentsChanged = { viewModel.setNotifyTaskAssignments(it) },
                    onNotifySharedCalendarChanged = { viewModel.setNotifySharedCalendar(it) },
                    onKeepScreenAwakeOnListChanged = { viewModel.setKeepScreenAwakeOnList(it) },
                    onKeepScreenAwakeInLiveModeChanged = { viewModel.setKeepScreenAwakeInLiveMode(it) },
                    onShowItemPricesChanged = { viewModel.setShowItemPrices(it) },
                    onOpenExactAlarmSettings = { viewModel.openExactAlarmSettings() },
                    onOpenBatteryOptimizationSettings = { viewModel.openBatteryOptimizationSettings() },
                    onManageFamily = { navController.navigate("manage_family") },
                    onSyncNow = {
                        viewModel.syncNow()
                        scope.launch { snackbarHostState.showSnackbar("Syncing lists...") }
                    },
                    onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                    onSignOut = { viewModel.signOut() },
                    adminPreviewKidMode = adminPreviewKidMode,
                    onAdminPreviewKidModeChanged = { viewModel.setAdminPreviewKidMode(it) },
                    googleCalendarAccountEmail = googleCalendarAccountEmail,
                    enabledGoogleCalendarCount = calendarSyncConfigs.count { it.isEnabled },
                    googleCalendarNeedsReauth = googleCalendarNeedsReauth,
                    onOpenCalendarSync = { navController.navigate("calendar_sync") },
                    onOpenDiagnostics = { navController.navigate("diagnostics") }
                )
            }

            composable("diagnostics") {
                DiagnosticsScreen(
                    onBack = { navController.popBackStack() },
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            }

            composable("calendar_sync") {
                CalendarSyncScreen(
                    accountEmail = googleCalendarAccountEmail,
                    lastSyncedAt = googleCalendarLastSyncedAt,
                    lastError = googleCalendarLastError,
                    needsReauth = googleCalendarNeedsReauth,
                    isSyncing = isSyncingGoogleCalendar,
                    configs = calendarSyncConfigs,
                    writableCalendarIds = googleWritableCalendarIds,
                    googleConsentIntent = googleConsentIntent,
                    onBack = { navController.popBackStack() },
                    onConsumeConsentIntent = { viewModel.consumeGoogleConsentIntent() },
                    onConsentResult = { data -> viewModel.onGoogleConsentResult(data) },
                    onConnectOrRefreshList = { viewModel.connectOrRefreshGoogleCalendar() },
                    onSyncNow = { viewModel.syncGoogleCalendarsNow() },
                    onUpdateConfig = { config -> viewModel.updateCalendarSyncConfig(config) },
                    onDisconnect = { removeCopies -> viewModel.disconnectGoogleCalendar(removeCopies) }
                )
            }

            composable("budget") {
                MonthlyBudgetScreen(
                    trips = groceryTrips,
                    lists = lists,
                    monthlyBudget = monthlyGroceryBudget,
                    onBack = { navController.popBackStack() },
                    onSetMonthlyBudget = { amount -> viewModel.updateMonthlyGroceryBudget(amount) },
                    onSaveTrip = { existingId, listId, storeName, total, count, date, notes, isShared ->
                        viewModel.saveGroceryTrip(
                            existingId = existingId,
                            listId = listId,
                            storeName = storeName,
                            totalAmount = total,
                            itemCount = count,
                            tripDate = date,
                            notes = notes,
                            isShared = isShared
                        )
                    },
                    onDeleteTrip = { trip -> viewModel.deleteGroceryTrip(trip) }
                )
            }

            composable(
                route = "recipe/{recipeId}",
                arguments = listOf(navArgument("recipeId") { type = NavType.StringType })
            ) { entry ->
                val recipeId = entry.arguments?.getString("recipeId") ?: return@composable
                val recipe = recipes.firstOrNull { it.id == recipeId }
                if (recipe != null) {
                    val ingList = recipeIngredients.filter { it.recipeId == recipe.id }
                    RecipeDetailScreen(
                        recipe = recipe,
                        ingredients = ingList,
                        pantryItems = pantryItems,
                        onBack = { navController.popBackStack() },
                        onEdit = {
                            editingRecipe = recipe
                            showRecipeEditorSheet = true
                        },
                        onDelete = {
                            viewModel.deleteRecipe(recipe)
                            navController.popBackStack()
                        },
                        onPlanMeal = { rec, chosenServings ->
                            editingMealEntry = null
                            mealPlanInitialDate = LocalDate.now()
                            mealPlanInitialSlot = MealSlot.DINNER
                            mealPlanPreselectedRecipeId = rec.id
                            mealPlanPreselectedServings = chosenServings
                            showMealPlanSlotSheet = true
                        },
                        onSendMissingToList = { rec, chosenServings ->
                            sendIngredientsRecipe = rec
                            sendIngredientsServings = chosenServings
                            sendIngredientsWeekStart = null
                            showSendIngredientsSheet = true
                        },
                        onOpenInBrowser = { url ->
                            recipeBrowserUrl = url
                        }
                    )
                }
            }

            composable(
                route = "household/{tab}",
                arguments = listOf(navArgument("tab") { type = NavType.StringType })
            ) { entry ->
                val tabKey = entry.arguments?.getString("tab")
                HouseholdHubScreen(
                    initialTab = HouseholdTab.fromRouteKey(tabKey),
                    checklists = reusableChecklists,
                    checklistItems = reusableChecklistItems,
                    logbookEntries = logbookEntries,
                    pinboardNotes = pinboardNotes,
                    onBack = { navController.popBackStack() },
                    onOpenChecklist = { checklist ->
                        navController.navigate("checklist/${checklist.id}")
                    },
                    onSaveChecklist = { existingId, title, category, notes, isShared ->
                        viewModel.saveChecklist(existingId, title, category, "luggage", notes, isShared) { saved ->
                            if (existingId == null) {
                                navController.navigate("checklist/${saved.id}")
                            }
                        }
                    },
                    onDeleteChecklist = { viewModel.deleteChecklist(it) },
                    onSaveLogbookEntry = { existingId, category, title, subtitle, refCode, phone, lastDate, dueDate, notes, isShared, newPhotoUri, removePhoto, service, scheduleReminder ->
                        viewModel.saveLogbookEntry(
                            existingId = existingId,
                            category = category,
                            title = title,
                            subtitle = subtitle,
                            referenceCode = refCode,
                            contactPhone = phone,
                            lastDate = lastDate,
                            nextDueDate = dueDate,
                            notes = notes,
                            isShared = isShared,
                            newLocalPhotoUri = newPhotoUri,
                            removePhoto = removePhoto,
                            service = service,
                            scheduleCalendarReminder = scheduleReminder
                        )
                    },
                    onDeleteLogbookEntry = { viewModel.deleteLogbookEntry(it) },
                    onLoadLogbookPhoto = { viewModel.loadLogbookPhoto(it) },
                    onCreateCameraCaptureUri = { viewModel.createCameraCaptureUri() },
                    onAddLogbookDueToCalendar = { viewModel.createCalendarEventFromLogbookDueDate(it) },
                    onSavePinboardNote = { existingId, category, title, body, copyValue, isPinned, colorHex, isShared ->
                        viewModel.savePinboardNote(
                            existingId = existingId,
                            category = category,
                            title = title,
                            body = body,
                            copyValue = copyValue,
                            isPinned = isPinned,
                            colorHex = colorHex,
                            isShared = isShared
                        )
                    },
                    onTogglePinboardPinned = { viewModel.togglePinboardPinned(it) },
                    onDeletePinboardNote = { viewModel.deletePinboardNote(it) },
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            }

            composable(
                route = "checklist/{checklistId}",
                arguments = listOf(navArgument("checklistId") { type = NavType.StringType })
            ) { entry ->
                val checklistId = entry.arguments?.getString("checklistId") ?: return@composable
                val checklist = reusableChecklists.firstOrNull { it.id == checklistId }
                if (checklist != null) {
                    val itemsForChecklist = reusableChecklistItems.filter { it.checklistId == checklist.id }
                    ChecklistDetailScreen(
                        checklist = checklist,
                        items = itemsForChecklist,
                        lists = lists,
                        onBack = { navController.popBackStack() },
                        onEditChecklist = { title, category, notes, isShared ->
                            viewModel.saveChecklist(checklist.id, title, category, checklist.iconKey, notes, isShared)
                        },
                        onDeleteChecklist = {
                            viewModel.deleteChecklist(checklist)
                            navController.popBackStack()
                        },
                        onAddItem = { sectionName, title, qty ->
                            viewModel.saveChecklistItem(checklist, null, sectionName, title, qty)
                        },
                        onToggleItem = { viewModel.toggleChecklistItem(it) },
                        onDeleteItem = { viewModel.deleteChecklistItem(it) },
                        onResetChecklist = { viewModel.resetChecklist(checklist) },
                        onPushToShoppingList = { listId, selected ->
                            viewModel.sendChecklistItemsToShoppingList(listId, selected)
                        }
                    )
                }
            }

            composable("loyalty_cards") {
                LoyaltyWalletScreen(
                    cards = loyaltyCards,
                    lists = lists,
                    onBack = { navController.popBackStack() },
                    onSaveCard = { existingId, storeName, cardName, cardNumber, format, color, notes, linkedListId, isShared ->
                        viewModel.saveLoyaltyCard(
                            existingId = existingId,
                            storeName = storeName,
                            cardName = cardName,
                            cardNumber = cardNumber,
                            barcodeFormat = format,
                            accentColor = color,
                            notes = notes,
                            linkedListId = linkedListId,
                            isShared = isShared
                        )
                    },
                    onDeleteCard = { card -> viewModel.deleteLoyaltyCard(card) }
                )
            }

            composable("manage_family") {
                ManageFamilyScreen(
                    currentUserId = viewModel.currentUserId(),
                    familyState = familyState,
                    sharedLists = lists.filter { it.isShared },
                    onBack = { navController.popBackStack() },
                    onRefresh = { viewModel.loadFamilyOverview() },
                    onCreateInvite = { name, role, autoListIds ->
                        viewModel.createFamilyInvite(name, role, autoListIds) { invite ->
                            ListVisuals.launchFamilyInviteShareSheet(
                                context,
                                invite.invitedName,
                                invite.code
                            )
                        }
                    },
                    onCreateMemberDirectly = { name, email, password, role, autoListIds ->
                        viewModel.createMemberDirectly(name, email, password, role, autoListIds)
                    },
                    onShareInvite = { invite ->
                        ListVisuals.launchFamilyInviteShareSheet(
                            context,
                            invite.invitedName,
                            invite.code
                        )
                    },
                    onRevokeInvite = { invite -> viewModel.revokeFamilyInvite(invite) },
                    onUpdateRole = { member, newRole ->
                        viewModel.updateFamilyMemberRole(member, newRole)
                    },
                    onRemoveMember = { member -> viewModel.removeFamilyMember(member) },
                    adminPreviewKidMode = adminPreviewKidMode,
                    onToggleAdminPreviewKidMode = { viewModel.setAdminPreviewKidMode(it) }
                )
            }

            composable(
                route = "list/{listId}",
                arguments = listOf(navArgument("listId") { type = NavType.StringType })
            ) { entry ->
                val listId = entry.arguments?.getString("listId") ?: return@composable
                val list = lists.firstOrNull { it.id == listId }
                val listItems by viewModel.observeListItems(listId)
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                if (list != null) {
                    val isOwner = list.ownerId == viewModel.currentUserId()
                    val memberCount = listMembers.count { it.listId == list.id }.coerceAtLeast(1)

                    ListDetailScreen(
                        list = list,
                        isOwner = isOwner,
                        memberCount = memberCount,
                        items = listItems,
                        categories = categories,
                        history = history,
                        regulars = regulars,
                        allLoyaltyCards = loyaltyCards,
                        defaultKeepAwakeOnList = keepScreenAwakeOnList,
                        keepAwakeInLiveMode = keepScreenAwakeInLiveMode,
                        liveModeEnabled = liveModeEnabled,
                        showItemPrices = showItemPrices,
                        onBack = { navController.popBackStack() },
                        onQuickAddItem = { name, qty, note, catId, price ->
                            viewModel.addShoppingItem(list.id, catId, name, qty, note, estimatedPrice = price)
                        },
                        onOpenScanBarcode = {
                            scannerMode = AppScannerMode.SHOPPING_LIST
                            scannerTargetListId = list.id
                            viewModel.clearScannedBarcode()
                            showBarcodeScanner = true
                        },
                        onOpenVoiceAdd = {
                            voiceTargetListId = list.id
                            showVoiceQuickAdd = true
                        },
                        onOpenPasteImport = { triggerPasteImport(list.id) },
                        onOpenLoyaltyWallet = { navController.navigate("loyalty_cards") },
                        onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onToggleChecked = { viewModel.toggleItemChecked(it) },
                        onUpdateItem = { updated, categoryChanged ->
                            viewModel.updateShoppingItem(updated, learnCategory = categoryChanged)
                        },
                        onDeleteItem = { viewModel.deleteShoppingItem(it) },
                        onClearCompleted = { viewModel.clearCompletedInList(list.id) },
                        onClearCompletedWithTrip = { saveTrip, storeName, finalAmount, notes ->
                            viewModel.clearCompletedAndLogTrip(list.id, saveTrip, storeName, finalAmount, notes)
                        },
                        onSaveCategoryOrder = { viewModel.updateCategoryOrder(it) },
                        onShareList = {
                            viewModel.prepareShare(list) { shared ->
                                val code = shared.shareCode ?: return@prepareShare
                                ListVisuals.launchShareSheet(context, shared.name, code)
                            }
                        },
                        onMakePrivate = { viewModel.makeListPrivate(list) },
                        onDeleteList = {
                            viewModel.deleteList(list)
                            navController.popBackStack()
                        },
                        onLeaveList = {
                            viewModel.leaveSharedList(list) {
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }
        }
    }

    if (showListSheet) {
        CreateListSheet(
            editingList = editingList,
            onDismiss = {
                showListSheet = false
                editingList = null
            },
            onSave = { name, iconKey, colorHex, isShared ->
                val existing = editingList
                if (existing == null) {
                    viewModel.createList(name, iconKey, colorHex, isShared) { created ->
                        if (created.isShared && !created.shareCode.isNullOrBlank()) {
                            ListVisuals.launchShareSheet(context, created.name, created.shareCode)
                        }
                        navController.navigate("list/${created.id}")
                    }
                } else {
                    viewModel.updateList(existing, name, iconKey, colorHex)
                }
                showListSheet = false
                editingList = null
            }
        )
    }

    if (joinState.showDialog) {
        JoinListDialog(
            isJoining = joinState.isJoining,
            errorMessage = joinState.errorMessage,
            onDismiss = { viewModel.dismissJoinDialog() },
            onJoin = { code -> viewModel.joinListByCode(code) }
        )
    }

    if (showTaskFolderSheet) {
        val currentFolder = editingTaskFolder
        TaskFolderSheet(
            editingFolder = currentFolder,
            canEditPrivacy = currentFolder == null || currentFolder.ownerId == viewModel.currentUserId(),
            onDismiss = {
                showTaskFolderSheet = false
                editingTaskFolder = null
            },
            onSave = { name, iconKey, colorHex, isShared, defaultView ->
                viewModel.saveTaskList(
                    existing = currentFolder,
                    name = name,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    isShared = isShared,
                    defaultView = defaultView
                ) { saved ->
                    if (currentFolder == null) {
                        navController.navigate("task_folder/${saved.id}")
                    }
                }
                showTaskFolderSheet = false
                editingTaskFolder = null
            }
        )
    }

    if (showTaskEditorSheet) {
        val liveEditingTask = editingTask?.let { target ->
            tasks.firstOrNull { it.id == target.id } ?: target
        }
        val activeSubtasks = liveEditingTask?.let { t ->
            taskSubtasks.filter { it.taskId == t.id }
        }.orEmpty()

        TaskEditorSheet(
            editingTask = liveEditingTask,
            initialFolderId = taskEditorFolderId,
            initialStatus = taskEditorInitialStatus,
            folders = taskLists,
            profiles = householdProfiles,
            existingSubtasks = activeSubtasks,
            shoppingLists = lists,
            onDismiss = {
                showTaskEditorSheet = false
                editingTask = null
            },
            onSave = { listId, title, notes, assignedTo, status, priority, dueDate, dueTime, recurrenceRule, initialSubs ->
                viewModel.saveTask(
                    existing = liveEditingTask,
                    taskListId = listId,
                    title = title,
                    notes = notes,
                    assignedTo = assignedTo,
                    status = status,
                    priority = priority,
                    dueDate = dueDate,
                    dueTime = dueTime,
                    reminderMinutesBefore = liveEditingTask?.reminderMinutesBefore,
                    recurrenceRule = recurrenceRule,
                    initialSubtasks = initialSubs
                )
                showTaskEditorSheet = false
                editingTask = null
            },
            onDeleteTask = { target ->
                viewModel.deleteTask(target)
                showTaskEditorSheet = false
                editingTask = null
            },
            onAddSubtask = { target, subTitle -> viewModel.addSubtask(target, subTitle) },
            onToggleSubtask = { sub -> viewModel.toggleSubtask(sub) },
            onDeleteSubtask = { sub -> viewModel.deleteSubtask(sub) },
            onSendToShoppingList = { listId, itemName, qty ->
                viewModel.sendTaskItemToShoppingList(listId, itemName, qty)
            }
        )
    }

    if (showEventSheet) {
        val liveEditingEvent = editingEvent?.let { target ->
            calendarEvents.firstOrNull { it.id == target.id } ?: target
        }
        EventEditorSheet(
            editingEvent = liveEditingEvent,
            initialDate = selectedCalendarDate,
            occurrenceDate = editingEventOccurrenceDate,
            profiles = householdProfiles,
            twoWayGoogleCalendars = calendarSyncConfigs.filter { it.isEnabled && it.twoWayPush },
            allGoogleCalendars = calendarSyncConfigs,
            onDismiss = {
                showEventSheet = false
                editingEvent = null
            },
            onSave = { title, location, notes, date, isAllDay, startTime, endTime, isShared, assignedIds, colorHex, rrule, reminderMin, externalCalId ->
                viewModel.saveCalendarEvent(
                    existing = liveEditingEvent,
                    title = title,
                    location = location,
                    notes = notes,
                    date = date,
                    isAllDay = isAllDay,
                    startTime = startTime,
                    endTime = endTime,
                    isShared = isShared,
                    assignedMemberIds = assignedIds,
                    colorHex = colorHex,
                    recurrenceRule = rrule,
                    reminderMinutesBefore = reminderMin,
                    externalCalendarId = externalCalId
                )
                selectedCalendarDateIso = date.toString()
                showEventSheet = false
                editingEvent = null
            },
            onDeleteSeries = { target ->
                viewModel.deleteCalendarEvent(target)
                showEventSheet = false
                editingEvent = null
            },
            onStopRepeatingFromDate = { target, fromDate ->
                viewModel.stopRepeatingEventFromDate(target, fromDate)
                showEventSheet = false
                editingEvent = null
            }
        )
    }

    if (showQuickAddShoppingDialog && lists.isNotEmpty()) {
        QuickAddShoppingItemDialog(
            shoppingLists = lists,
            onDismiss = { showQuickAddShoppingDialog = false },
            onAdd = { listId, rawText ->
                viewModel.quickAddShoppingItemFromDashboard(listId, rawText)
                showQuickAddShoppingDialog = false
            },
            onOpenVoiceAdd = { selectedListId ->
                voiceTargetListId = selectedListId
                showVoiceQuickAdd = true
            }
        )
    }

    if (showVoiceQuickAdd && lists.isNotEmpty()) {
        VoiceQuickAddSheet(
            lists = lists,
            initialListId = voiceTargetListId,
            categories = categories,
            history = history,
            onDismiss = { showVoiceQuickAdd = false },
            onConfirmItems = { listId, items ->
                viewModel.addVoiceShoppingItems(listId, items)
            }
        )
    }

    if (showPasteFallbackDialog) {
        PasteImportFallbackDialog(
            onDismiss = {
                showPasteFallbackDialog = false
                shareImportInitialListId = null
            },
            onContinue = { text ->
                showPasteFallbackDialog = false
                viewModel.handleIncomingSharedText(text)
            }
        )
    }

    pendingSharedText?.let { sharedText ->
        ShareImportSheet(
            sharedText = sharedText,
            shoppingLists = lists,
            initialShoppingListId = shareImportInitialListId,
            pantryItems = pantryItems,
            categories = categories,
            history = history,
            taskLists = taskLists,
            tasks = tasks,
            onDismiss = {
                shareImportInitialListId = null
                viewModel.consumePendingSharedText()
            },
            onImportToShoppingList = { listId, items ->
                viewModel.importSharedShoppingItems(listId, items)
            },
            onImportToTasks = { taskListId, parentTaskId, titles ->
                viewModel.importSharedTasks(taskListId, parentTaskId, titles)
            },
            onEnhanceRecipeWithAi = { raw ->
                shareImportInitialListId = null
                viewModel.consumePendingSharedText()
                viewModel.openRecipeImportWithText(raw)
            },
            onSaveImportedRecipeAndList = { draft, addToList, createNew, listId, chosenIngredients ->
                viewModel.saveRecipeAndShoppingList(
                    draft = draft,
                    addToShoppingList = addToList,
                    createNewList = createNew,
                    targetListId = listId,
                    selectedIngredients = chosenIngredients
                ) { saved, targetId ->
                    if (!targetId.isNullOrBlank()) {
                        navController.navigate("list/$targetId")
                    } else {
                        navController.navigate("recipe/${saved.id}")
                    }
                }
            },
            onReviewRecipeInEditor = { draft ->
                editingRecipe = null
                pendingRecipeDraft = draft
                showRecipeEditorSheet = true
            }
        )
    }

    if (showBarcodeScanner) {
        var pantryScanPaused by remember { mutableStateOf(false) }
        val scannerTitle = when (scannerMode) {
            AppScannerMode.SHOPPING_LIST -> "Scan Product Barcode"
            AppScannerMode.PANTRY_SCAN_IN -> "Scan Into Pantry (+)"
            AppScannerMode.PANTRY_SCAN_OUT -> "Scan Out of Pantry (-)"
        }
        val scannerSubtitle = when (scannerMode) {
            AppScannerMode.SHOPPING_LIST -> "Point your camera at an item barcode to add it"
            AppScannerMode.PANTRY_SCAN_IN -> "Scan a product to add or restock in your Pantry"
            AppScannerMode.PANTRY_SCAN_OUT -> "Scan an item to subtract 1 from your Pantry"
        }
        BarcodeScannerDialog(
            title = scannerTitle,
            subtitle = scannerSubtitle,
            isPaused = pantryScanPaused || isLookingUpBarcode || scannedBarcodeResult != null || showPantrySheet,
            isLookingUp = isLookingUpBarcode,
            onDismiss = {
                showBarcodeScanner = false
                viewModel.clearScannedBarcode()
            },
            onBarcodeDetected = { rawValue, _ ->
                when (scannerMode) {
                    AppScannerMode.SHOPPING_LIST -> viewModel.lookupBarcode(rawValue)
                    AppScannerMode.PANTRY_SCAN_IN -> {
                        pantryScanPaused = true
                        scope.launch {
                            val existingPantry = viewModel.findPantryItemByBarcode(rawValue)
                            if (existingPantry != null) {
                                viewModel.adjustPantryQuantity(existingPantry, 1.0)
                                showBarcodeScanner = false
                                snackbarHostState.showSnackbar(
                                    "+1 ${existingPantry.name} (${ZarMoney.formatQty(existingPantry.quantity + 1.0, existingPantry.unit)})"
                                )
                            } else {
                                val lookup = viewModel.lookupBarcodeDirect(rawValue)
                                editingPantryItem = null
                                pantryPrefilledName = lookup.suggestedName
                                pantryPrefilledBarcode = lookup.barcode
                                showBarcodeScanner = false
                                showPantrySheet = true
                            }
                            pantryScanPaused = false
                        }
                    }
                    AppScannerMode.PANTRY_SCAN_OUT -> {
                        showBarcodeScanner = false
                        viewModel.scanOutPantryBarcode(rawValue)
                    }
                }
            }
        )
    }

    scannedBarcodeResult?.let { lookup ->
        ScannedItemSheet(
            lookupResult = lookup,
            lists = lists,
            initialListId = scannerTargetListId,
            categories = categories,
            history = history,
            isAdmin = isAdmin,
            showListSelector = scannerTargetListId == null || currentRoute != "list/{listId}",
            showPriceField = showItemPrices,
            onDismiss = {
                viewModel.clearScannedBarcode()
            },
            onConfirm = { barcode, name, qty, catId, brand, source, targetListId, saveAsRegular, estimatedPrice, scanNext ->
                viewModel.confirmScannedItem(
                    barcode = barcode,
                    name = name,
                    quantity = qty,
                    categoryId = catId,
                    brand = brand,
                    source = source,
                    listId = targetListId,
                    saveAsRegular = saveAsRegular,
                    estimatedPrice = estimatedPrice
                )
                viewModel.clearScannedBarcode()
                if (!scanNext) {
                    showBarcodeScanner = false
                }
            }
        )
    }

    if (showPantrySheet) {
        AddEditPantryItemSheet(
            initialItem = editingPantryItem,
            prefilledName = pantryPrefilledName,
            prefilledBarcode = pantryPrefilledBarcode,
            lists = lists,
            onDismiss = {
                showPantrySheet = false
                editingPantryItem = null
                pantryPrefilledName = ""
                pantryPrefilledBarcode = null
            },
            onSave = { name, area, qty, unit, threshold, expiry, barcode, defaultListId, notes, isShared ->
                viewModel.savePantryItem(
                    existingId = editingPantryItem?.id,
                    name = name,
                    storageArea = area,
                    quantity = qty,
                    unit = unit,
                    lowStockThreshold = threshold,
                    expiryDate = expiry,
                    barcode = barcode,
                    defaultListId = defaultListId,
                    notes = notes,
                    isShared = isShared
                )
                showPantrySheet = false
                editingPantryItem = null
                pantryPrefilledName = ""
                pantryPrefilledBarcode = null
            },
            onDelete = { toDelete ->
                viewModel.deletePantryItem(toDelete)
                showPantrySheet = false
                editingPantryItem = null
            }
        )
    }

    if (showRecipeImportSheet || pendingSharedRecipe != null) {
        RecipeImportSheet(
            initialPayload = pendingSharedRecipe,
            shoppingLists = lists,
            pantryItems = pantryItems,
            categories = categories,
            history = history,
            onExtractWithAi = { url, text, imageUris, videoUri, onProgress ->
                viewModel.extractRecipeWithAi(url, text, imageUris, videoUri, onProgress)
            },
            onDismiss = {
                showRecipeImportSheet = false
                viewModel.consumePendingSharedRecipe()
            },
            onOpenInBrowser = { url ->
                showRecipeImportSheet = false
                viewModel.consumePendingSharedRecipe()
                recipeBrowserUrl = url
            },
            onReviewInEditor = { draft ->
                editingRecipe = null
                pendingRecipeDraft = draft
                showRecipeImportSheet = false
                viewModel.consumePendingSharedRecipe()
                showRecipeEditorSheet = true
            },
            onSaveRecipeAndList = { draft, addToList, createNew, listId, chosenIngredients ->
                showRecipeImportSheet = false
                viewModel.consumePendingSharedRecipe()
                viewModel.saveRecipeAndShoppingList(
                    draft = draft,
                    addToShoppingList = addToList,
                    createNewList = createNew,
                    targetListId = listId,
                    selectedIngredients = chosenIngredients
                ) { saved, targetId ->
                    if (!targetId.isNullOrBlank()) {
                        navController.navigate("list/$targetId")
                    } else {
                        navController.navigate("recipe/${saved.id}")
                    }
                }
            }
        )
    }

    if (showRecipeEditorSheet) {
        val editIngs = editingRecipe?.let { rec ->
            recipeIngredients.filter { it.recipeId == rec.id }
        }.orEmpty()
        RecipeEditorSheet(
            initialRecipe = editingRecipe,
            initialIngredients = editIngs,
            categories = categories,
            prefilledDraft = if (editingRecipe == null) pendingRecipeDraft else null,
            onDismiss = {
                showRecipeEditorSheet = false
                editingRecipe = null
                pendingRecipeDraft = null
            },
            onSave = { title, cat, tagsCsv, servings, prepMin, cookMin, steps, notes, isShared, ings ->
                val wasCreating = editingRecipe == null
                viewModel.saveRecipe(
                    existingId = editingRecipe?.id,
                    title = title,
                    category = cat,
                    tagsCsv = tagsCsv,
                    servings = servings,
                    prepMinutes = prepMin,
                    cookMinutes = cookMin,
                    steps = steps,
                    notes = notes,
                    isShared = isShared,
                    ingredients = ings
                ) { saved ->
                    if (wasCreating) {
                        navController.navigate("recipe/${saved.id}")
                    }
                }
                showRecipeEditorSheet = false
                editingRecipe = null
                pendingRecipeDraft = null
            }
        )
    }

    if (showMealPlanSlotSheet) {
        MealPlanSlotSheet(
            initialEntry = editingMealEntry,
            initialDate = mealPlanInitialDate,
            initialSlot = mealPlanInitialSlot,
            preselectedRecipeId = mealPlanPreselectedRecipeId,
            preselectedServings = mealPlanPreselectedServings,
            recipes = recipes,
            onDismiss = {
                showMealPlanSlotSheet = false
                editingMealEntry = null
                mealPlanPreselectedRecipeId = null
                mealPlanPreselectedServings = null
            },
            onSave = { planDate, slotKey, recId, customTitle, servingsOv, notes, isShared ->
                viewModel.saveMealPlanEntry(
                    existingId = editingMealEntry?.id,
                    planDate = planDate,
                    mealSlot = slotKey,
                    recipeId = recId,
                    customTitle = customTitle,
                    servingsOverride = servingsOv,
                    notes = notes,
                    isShared = isShared
                )
                showMealPlanSlotSheet = false
                editingMealEntry = null
                mealPlanPreselectedRecipeId = null
                mealPlanPreselectedServings = null
            },
            onDelete = { toDelete ->
                viewModel.deleteMealPlanEntry(toDelete)
                showMealPlanSlotSheet = false
                editingMealEntry = null
                mealPlanPreselectedRecipeId = null
                mealPlanPreselectedServings = null
            }
        )
    }

    if (showSendIngredientsSheet) {
        SendIngredientsSheet(
            singleRecipe = sendIngredientsRecipe,
            singleRecipeServings = sendIngredientsServings,
            weekStart = sendIngredientsWeekStart,
            recipes = recipes,
            recipeIngredients = recipeIngredients,
            mealPlanEntries = mealPlanEntries,
            pantryItems = pantryItems,
            lists = lists,
            categories = categories,
            itemHistory = history,
            onDismiss = {
                showSendIngredientsSheet = false
                sendIngredientsRecipe = null
                sendIngredientsServings = null
                sendIngredientsWeekStart = null
            },
            onConfirmSend = { listId, items ->
                viewModel.sendMealIngredientsToShoppingList(listId, items)
                showSendIngredientsSheet = false
                sendIngredientsRecipe = null
                sendIngredientsServings = null
                sendIngredientsWeekStart = null
            }
        )
    }

    recipeBrowserUrl?.let { browserUrl ->
        RecipeBrowserScreen(
            initialUrl = browserUrl,
            categories = categories,
            history = history,
            onClose = { recipeBrowserUrl = null },
            onExtractedDraft = { draft ->
                recipeBrowserUrl = null
                editingRecipe = null
                pendingRecipeDraft = draft
                showRecipeEditorSheet = true
            }
        )
    }
    }
}
