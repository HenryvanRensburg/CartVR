package com.cartvr.app.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cartvr.app.CartVRApplication
import com.cartvr.app.data.calendar.GoogleAuthOutcome
import com.cartvr.app.data.calendar.GoogleCalendarAuthManager
import com.cartvr.app.data.recipe.RecipeAiOutcome
import com.cartvr.app.data.local.entity.CalendarEventEntity
import com.cartvr.app.data.local.entity.CalendarSyncConfigEntity
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.GroceryTripEntity
import com.cartvr.app.data.local.entity.HouseholdProfileEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.data.local.entity.ItemPriceMemoryEntity
import com.cartvr.app.data.local.entity.ListMemberEntity
import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.data.local.entity.LoyaltyCardEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.PinboardNoteEntity
import com.cartvr.app.data.local.entity.ProductBarcodeEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.data.local.entity.RegularItemEntity
import com.cartvr.app.data.local.entity.ReusableChecklistEntity
import com.cartvr.app.data.local.entity.ReusableChecklistItemEntity
import com.cartvr.app.data.local.entity.ShoppingItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskListEntity
import com.cartvr.app.data.local.entity.TaskSubtaskEntity
import com.cartvr.app.domain.LogbookServiceDetails
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.ParsedItemInput
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.RecipeIngredientDraft
import com.cartvr.app.domain.SmartItemParser
import com.cartvr.app.domain.VoiceParsedItem
import com.cartvr.app.data.notifications.ListSyncWorker
import com.cartvr.app.data.notifications.LiveSyncService
import com.cartvr.app.data.notifications.NotificationHelper
import com.cartvr.app.data.preferences.AppPreferences
import com.cartvr.app.data.preferences.ThemeMode
import com.cartvr.app.data.remote.dto.FamilyInviteDto
import com.cartvr.app.data.remote.dto.FamilyMemberDto
import com.cartvr.app.data.remote.dto.InvitePreviewResponse
import com.cartvr.app.domain.ZarMoney
import com.cartvr.app.data.sync.BarcodeLookupResult
import com.cartvr.app.data.sync.CartVrRepository
import com.cartvr.app.data.sync.ItemMutationResult
import com.cartvr.app.data.sync.PantryScanOutResult
import com.cartvr.app.data.sync.SyncState
import com.cartvr.app.data.updater.GitHubUpdater
import com.cartvr.app.data.updater.UpdateInfo
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: UpdateInfo? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val errorMessage: String? = null,
    val needsUnknownSourcesPermission: Boolean = false,
    val noUpdateMessage: String? = null
)

data class JoinListUiState(
    val showDialog: Boolean = false,
    val isJoining: Boolean = false,
    val errorMessage: String? = null
)

data class FamilyUiState(
    val isLoading: Boolean = false,
    val isActionInProgress: Boolean = false,
    val members: List<FamilyMemberDto> = emptyList(),
    val invites: List<FamilyInviteDto> = emptyList(),
    val errorMessage: String? = null
)

data class InviteFlowState(
    val showAcceptInvite: Boolean = false,
    val initialCode: String = "",
    val preview: InvitePreviewResponse? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class CartVrViewModel(
    private val appContext: Context,
    private val repository: CartVrRepository,
    private val prefs: AppPreferences,
    private val updater: GitHubUpdater
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ThemeMode.SYSTEM
    )

    val householdName: StateFlow<String?> = prefs.householdName.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        "Janse van Rensburg"
    )

    val userRole: StateFlow<String> = repository.userRole.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        "member"
    )

    val isAdmin: StateFlow<Boolean> = repository.isAdmin.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val isKid: StateFlow<Boolean> = repository.isKid.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val adminPreviewKidMode: StateFlow<Boolean> = prefs.adminPreviewKidMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val effectiveKidMode: StateFlow<Boolean> = combine(
        isKid,
        isAdmin,
        adminPreviewKidMode
    ) { kid, admin, preview ->
        kid || (admin && preview)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val displayName: StateFlow<String?> = repository.displayName.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val sessionStatus: StateFlow<SessionStatus> = repository.sessionStatus.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SessionStatus.Initializing
    )

    val syncState: StateFlow<SyncState> = repository.syncState
    val lastSyncError: StateFlow<String?> = repository.lastSyncError

    val lists: StateFlow<List<ShoppingListEntity>> = repository.lists.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val listMembers: StateFlow<List<ListMemberEntity>> = repository.listMembers.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val categories: StateFlow<List<CategoryEntity>> = repository.categories.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allShoppingItems: StateFlow<List<ShoppingItemEntity>> = repository.allShoppingItems.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val regularItems: StateFlow<List<RegularItemEntity>> = repository.regularItems.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val itemHistory: StateFlow<List<ItemHistoryEntity>> = repository.itemHistory.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val householdProfiles: StateFlow<List<HouseholdProfileEntity>> = repository.householdProfiles.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val taskLists: StateFlow<List<TaskListEntity>> = repository.taskLists.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val tasks: StateFlow<List<TaskEntity>> = repository.tasks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val taskSubtasks: StateFlow<List<TaskSubtaskEntity>> = repository.taskSubtasks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val calendarEvents: StateFlow<List<CalendarEventEntity>> = repository.calendarEvents.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val productBarcodes: StateFlow<List<ProductBarcodeEntity>> = repository.productBarcodes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val loyaltyCards: StateFlow<List<LoyaltyCardEntity>> = combine(
        repository.loyaltyCards,
        repository.sessionStatus
    ) { cards, _ ->
        val uid = repository.currentUserId()
        cards.filter { card -> card.isShared || uid == null || card.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val keepScreenAwakeOnList: StateFlow<Boolean> = prefs.keepScreenAwakeOnList.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val keepScreenAwakeInLiveMode: StateFlow<Boolean> = prefs.keepScreenAwakeInLiveMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        true
    )

    val showItemPrices: StateFlow<Boolean> = prefs.showItemPrices.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        true
    )

    val monthlyGroceryBudget: StateFlow<Double?> = repository.monthlyGroceryBudget.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val itemPriceMemory: StateFlow<List<ItemPriceMemoryEntity>> = repository.itemPriceMemory.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val groceryTrips: StateFlow<List<GroceryTripEntity>> = combine(
        repository.groceryTrips,
        repository.sessionStatus
    ) { trips, _ ->
        val uid = repository.currentUserId()
        trips.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val pantryItems: StateFlow<List<PantryItemEntity>> = combine(
        repository.pantryItems,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val recipes: StateFlow<List<RecipeEntity>> = combine(
        repository.recipes,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val recipeIngredients: StateFlow<List<RecipeIngredientEntity>> = combine(
        repository.recipeIngredients,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val mealPlanEntries: StateFlow<List<MealPlanEntryEntity>> = combine(
        repository.mealPlanEntries,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val reusableChecklists: StateFlow<List<ReusableChecklistEntity>> = combine(
        repository.reusableChecklists,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val reusableChecklistItems: StateFlow<List<ReusableChecklistItemEntity>> = combine(
        repository.reusableChecklistItems,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val logbookEntries: StateFlow<List<LogbookEntryEntity>> = combine(
        repository.logbookEntries,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val pinboardNotes: StateFlow<List<PinboardNoteEntity>> = combine(
        repository.pinboardNotes,
        repository.sessionStatus
    ) { items, _ ->
        val uid = repository.currentUserId()
        items.filter { it.isShared || uid == null || it.ownerId == uid }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val calendarSyncConfigs: StateFlow<List<CalendarSyncConfigEntity>> = repository.calendarSyncConfigs.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val googleCalendarAccountEmail: StateFlow<String?> = repository.googleCalendarAccountEmail.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val googleCalendarLastSyncedAt: StateFlow<String?> = repository.googleCalendarLastSyncedAt.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val googleCalendarLastError: StateFlow<String?> = repository.googleCalendarLastError.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val googleCalendarNeedsReauth: StateFlow<Boolean> = repository.googleCalendarNeedsReauth.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val googleWritableCalendarIds: StateFlow<Set<String>> = repository.googleWritableCalendarIds

    private val _isSyncingGoogleCalendar = MutableStateFlow(false)
    val isSyncingGoogleCalendar: StateFlow<Boolean> = _isSyncingGoogleCalendar.asStateFlow()

    private val _googleConsentIntent = MutableStateFlow<PendingIntent?>(null)
    val googleConsentIntent: StateFlow<PendingIntent?> = _googleConsentIntent.asStateFlow()

    val notificationsEnabled: StateFlow<Boolean> = prefs.notificationsEnabled.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val notifyOnChecked: StateFlow<Boolean> = prefs.notifyOnChecked.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val liveModeDurationHours: StateFlow<Int> = prefs.liveModeDurationHours.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        LiveSyncService.DEFAULT_DURATION_HOURS
    )

    val liveModeStopAtMs: StateFlow<Long> = prefs.liveModeStopAtMs.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0L
    )

    val liveModeEnabled: StateFlow<Boolean> = combine(
        LiveSyncService.isRunning,
        prefs.liveModeEnabled,
        prefs.liveModeStopAtMs
    ) { running, saved, stopAt ->
        running || (saved && stopAt > System.currentTimeMillis())
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        LiveSyncService.isRunning.value
    )

    private val _pendingNotificationListId = MutableStateFlow<String?>(null)
    val pendingNotificationListId: StateFlow<String?> = _pendingNotificationListId.asStateFlow()

    val morningSummaryEnabled: StateFlow<Boolean> = prefs.morningSummaryEnabled.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        false
    )

    val morningSummaryHour: StateFlow<Int> = prefs.morningSummaryHour.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        7
    )

    val morningSummaryMinute: StateFlow<Int> = prefs.morningSummaryMinute.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val defaultEventReminderMinutes: StateFlow<Int> = prefs.defaultEventReminderMinutes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        30
    )

    val notifyTaskAssignments: StateFlow<Boolean> = prefs.notifyTaskAssignments.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        true
    )

    val notifySharedCalendar: StateFlow<Boolean> = prefs.notifySharedCalendar.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        true
    )

    private val _pendingDashboardEvent = MutableStateFlow(false)
    val pendingDashboardEvent: StateFlow<Boolean> = _pendingDashboardEvent.asStateFlow()

    private val _pendingNotificationTaskId = MutableStateFlow<String?>(null)
    val pendingNotificationTaskId: StateFlow<String?> = _pendingNotificationTaskId.asStateFlow()

    private val _pendingNotificationEvent = MutableStateFlow<Pair<String, String?>?>(null)
    val pendingNotificationEvent: StateFlow<Pair<String, String?>?> = _pendingNotificationEvent.asStateFlow()

    private val _isLookingUpBarcode = MutableStateFlow(false)
    val isLookingUpBarcode: StateFlow<Boolean> = _isLookingUpBarcode.asStateFlow()

    private val _scannedBarcodeResult = MutableStateFlow<BarcodeLookupResult?>(null)
    val scannedBarcodeResult: StateFlow<BarcodeLookupResult?> = _scannedBarcodeResult.asStateFlow()

    data class IncomingSharedRecipePayload(
        val url: String? = null,
        val text: String? = null,
        val imageUris: List<Uri> = emptyList(),
        val videoUri: Uri? = null
    )

    private val _pendingSharedText = MutableStateFlow<String?>(null)
    val pendingSharedText: StateFlow<String?> = _pendingSharedText.asStateFlow()

    private val _pendingSharedRecipe = MutableStateFlow<IncomingSharedRecipePayload?>(null)
    val pendingSharedRecipe: StateFlow<IncomingSharedRecipePayload?> = _pendingSharedRecipe.asStateFlow()

    private val _pendingQuickAddEvent = MutableStateFlow(false)
    val pendingQuickAddEvent: StateFlow<Boolean> = _pendingQuickAddEvent.asStateFlow()

    private val _pendingScannerListId = MutableStateFlow<String?>(null)
    val pendingScannerListId: StateFlow<String?> = _pendingScannerListId.asStateFlow()

    data class ActionableBanner(
        val message: String,
        val actionLabel: String,
        val pantryItem: PantryItemEntity
    )

    private val _actionableBanner = MutableStateFlow<ActionableBanner?>(null)
    val actionableBanner: StateFlow<ActionableBanner?> = _actionableBanner.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _joinState = MutableStateFlow(JoinListUiState())
    val joinState: StateFlow<JoinListUiState> = _joinState.asStateFlow()

    private val _pendingDeepLinkCode = MutableStateFlow<String?>(null)
    private val _joinedListEvent = MutableStateFlow<ShoppingListEntity?>(null)
    val joinedListEvent: StateFlow<ShoppingListEntity?> = _joinedListEvent.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _familyState = MutableStateFlow(FamilyUiState())
    val familyState: StateFlow<FamilyUiState> = _familyState.asStateFlow()

    private val _inviteFlowState = MutableStateFlow(InviteFlowState())
    val inviteFlowState: StateFlow<InviteFlowState> = _inviteFlowState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionStatus.collect { status ->
                if (status is SessionStatus.Authenticated) {
                    repository.syncAll()
                    repository.ensureRealtimeSubscribed()
                    val code = _pendingDeepLinkCode.value
                    if (!code.isNullOrBlank()) {
                        _pendingDeepLinkCode.value = null
                        joinListByCode(code)
                    }
                }
            }
        }
        checkForUpdates(silent = true)
    }

    fun observeListItems(listId: String): Flow<List<ShoppingItemEntity>> =
        repository.observeListItems(listId)

    fun currentUserId(): String? = repository.currentUserId()
    fun userDisplayName(): String = repository.currentUserDisplayName()
    fun userEmail(): String? = repository.currentUserEmail()

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val res = repository.signIn(email, password)
            _authLoading.value = false
            res.onFailure {
                _authError.value = it.localizedMessage ?: "Sign in failed. Please check your email and password."
            }
        }
    }

    fun signOut() {
        LiveSyncService.stop(appContext)
        ListSyncWorker.WorkScheduler.cancel(appContext)
        viewModelScope.launch {
            repository.cancelAllReminders()
            repository.signOut()
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotificationsEnabled(enabled)
            if (enabled) {
                if (prefs.lastNotifiedAt.first().isNullOrBlank()) {
                    prefs.setLastNotifiedAt(Instant.now().toString())
                }
                ListSyncWorker.WorkScheduler.schedule(appContext)
            } else {
                if (!repository.hasEnabledGoogleCalendars()) {
                    ListSyncWorker.WorkScheduler.cancel(appContext)
                }
                LiveSyncService.stop(appContext)
                prefs.setLiveMode(enabled = false, stopAtMs = 0L)
            }
        }
    }

    fun setNotifyOnChecked(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotifyOnChecked(enabled)
        }
    }

    fun setLiveModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                prefs.setNotificationsEnabled(true)
                if (prefs.lastNotifiedAt.first().isNullOrBlank()) {
                    prefs.setLastNotifiedAt(Instant.now().toString())
                }
                ListSyncWorker.WorkScheduler.schedule(appContext)
                val hours = prefs.liveModeDurationHours.first()
                LiveSyncService.start(appContext, hours)
            } else {
                LiveSyncService.stop(appContext)
                prefs.setLiveMode(enabled = false, stopAtMs = 0L)
            }
        }
    }

    fun setLiveModeDurationHours(hours: Int) {
        viewModelScope.launch {
            val clamped = hours.coerceIn(1, 4)
            prefs.setLiveModeDurationHours(clamped)
            if (LiveSyncService.isRunning.value) {
                LiveSyncService.start(appContext, clamped)
            }
        }
    }

    fun previewNotificationChime() {
        NotificationHelper.previewChime(appContext)
    }

    fun openNotificationChannelSettings() {
        NotificationHelper.openChannelSoundSettings(appContext)
    }

    fun setMorningSummaryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setMorningSummaryEnabled(enabled)
            repository.rescheduleReminders()
        }
    }

    fun setMorningSummaryTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            prefs.setMorningSummaryTime(hour, minute)
            prefs.setMorningSummaryEnabled(true)
            repository.rescheduleReminders()
        }
    }

    fun setDefaultEventReminderMinutes(minutes: Int) {
        viewModelScope.launch {
            prefs.setDefaultEventReminderMinutes(minutes)
            repository.rescheduleReminders()
        }
    }

    fun setNotifyTaskAssignments(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotifyTaskAssignments(enabled)
        }
    }

    fun setNotifySharedCalendar(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotifySharedCalendar(enabled)
        }
    }

    fun openExactAlarmSettings() {
        NotificationHelper.openExactAlarmSettings(appContext)
    }

    fun openBatteryOptimizationSettings() {
        NotificationHelper.openBatteryOptimizationSettings(appContext)
    }

    fun setKeepScreenAwakeOnList(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setKeepScreenAwakeOnList(enabled)
        }
    }

    fun setKeepScreenAwakeInLiveMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setKeepScreenAwakeInLiveMode(enabled)
        }
    }

    fun setShowItemPrices(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setShowItemPrices(enabled)
        }
    }

    fun lookupBarcode(rawBarcode: String) {
        viewModelScope.launch {
            _isLookingUpBarcode.value = true
            _scannedBarcodeResult.value = repository.lookupBarcode(rawBarcode)
            _isLookingUpBarcode.value = false
        }
    }

    fun clearScannedBarcode() {
        _isLookingUpBarcode.value = false
        _scannedBarcodeResult.value = null
    }

    fun confirmScannedItem(
        barcode: String,
        name: String,
        quantity: String?,
        categoryId: String?,
        brand: String?,
        source: String,
        listId: String,
        saveAsRegular: Boolean,
        estimatedPrice: Double? = null
    ) {
        viewModelScope.launch {
            when (
                val res = repository.saveBarcodeAndAddToList(
                    barcode = barcode,
                    name = name,
                    quantity = quantity,
                    categoryId = categoryId,
                    brand = brand,
                    source = source,
                    listId = listId,
                    saveAsRegular = saveAsRegular,
                    estimatedPrice = estimatedPrice
                )
            ) {
                is ItemMutationResult.Added ->
                    _statusBanner.value = "Added ${res.itemName} to ${res.listName ?: "list"}"
                is ItemMutationResult.UpdatedExisting ->
                    _statusBanner.value = "Updated ${res.itemName} on ${res.listName} (already on list)"
                is ItemMutationResult.AlreadyExists ->
                    _statusBanner.value = "${res.itemName} is already on ${res.listName}"
                is ItemMutationResult.RestoredFromCompleted ->
                    _statusBanner.value = "Moved ${res.itemName} back to ${res.listName}"
                is ItemMutationResult.DuplicateBlocked ->
                    _statusBanner.value = res.message
            }
        }
    }

    fun saveLoyaltyCard(
        existingId: String? = null,
        storeName: String,
        cardName: String,
        cardNumber: String,
        barcodeFormat: String,
        accentColor: String,
        notes: String?,
        linkedListId: String?,
        isShared: Boolean
    ) {
        viewModelScope.launch {
            repository.saveLoyaltyCard(
                existingId = existingId,
                storeName = storeName,
                cardName = cardName,
                cardNumber = cardNumber,
                barcodeFormat = barcodeFormat,
                accentColor = accentColor,
                notes = notes,
                linkedListId = linkedListId,
                isShared = isShared
            )
            _statusBanner.value = "Saved ${storeName.trim()} loyalty card"
        }
    }

    fun deleteLoyaltyCard(card: LoyaltyCardEntity) {
        viewModelScope.launch {
            repository.softDeleteLoyaltyCard(card)
            _statusBanner.value = "Removed ${card.storeName} card"
        }
    }

    fun openDashboardFromNotification() {
        _pendingDashboardEvent.value = true
    }

    fun consumePendingDashboardEvent() {
        _pendingDashboardEvent.value = false
    }

    fun handleIncomingSharedText(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return
        val singleUrlRegex = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)
        if (singleUrlRegex.matches(cleaned)) {
            _pendingSharedRecipe.value = IncomingSharedRecipePayload(url = cleaned)
            return
        }
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val extractedUrl = lines.firstOrNull { singleUrlRegex.matches(it) }
        val nonUrlLines = lines.filterNot { singleUrlRegex.matches(it) }
        if (extractedUrl != null && nonUrlLines.size <= 1 &&
            (extractedUrl.contains("facebook.com", ignoreCase = true) ||
                extractedUrl.contains("fb.watch", ignoreCase = true) ||
                extractedUrl.contains("fb.com", ignoreCase = true) ||
                extractedUrl.contains("instagram.com", ignoreCase = true) ||
                extractedUrl.contains("recipe", ignoreCase = true))
        ) {
            _pendingSharedRecipe.value = IncomingSharedRecipePayload(
                url = extractedUrl,
                text = nonUrlLines.joinToString("\n").ifBlank { null }
            )
            return
        }
        _pendingSharedText.value = cleaned
    }

    fun consumePendingSharedText() {
        _pendingSharedText.value = null
    }

    fun handleIncomingSharedMedia(imageUris: List<Uri>, videoUri: Uri?) {
        if (imageUris.isEmpty() && videoUri == null) return
        _pendingSharedRecipe.value = IncomingSharedRecipePayload(
            imageUris = imageUris,
            videoUri = videoUri
        )
    }

    fun consumePendingSharedRecipe() {
        _pendingSharedRecipe.value = null
    }

    fun openRecipeImportWithText(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isNotEmpty()) {
            _pendingSharedRecipe.value = IncomingSharedRecipePayload(text = cleaned)
        }
    }

    suspend fun extractRecipeWithAi(
        url: String?,
        text: String?,
        imageUris: List<Uri>,
        videoUri: Uri?,
        onProgress: (String) -> Unit = {}
    ): RecipeAiOutcome {
        val currentCategories = categories.first()
        val currentHistory = itemHistory.first()
        return repository.extractRecipeWithAi(
            url = url,
            text = text,
            imageUris = imageUris,
            videoUri = videoUri,
            categories = currentCategories,
            history = currentHistory,
            onProgress = onProgress
        )
    }

    fun saveRecipeAndShoppingList(
        draft: ParsedRecipeDraft,
        addToShoppingList: Boolean,
        createNewList: Boolean,
        targetListId: String?,
        selectedIngredients: List<RecipeIngredientDraft>,
        onCompleted: (RecipeEntity, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val saved = repository.saveRecipe(
                existingId = null,
                title = draft.title,
                category = draft.category,
                tagsCsv = "",
                servings = draft.servings,
                prepMinutes = draft.prepMinutes,
                cookMinutes = draft.cookMinutes,
                steps = draft.steps,
                notes = com.cartvr.app.domain.RecipeSourceLink.mergeNotes(draft.notes, draft.sourceUrl),
                isShared = true,
                ingredients = draft.ingredients
            ) ?: return@launch

            var resolvedListId: String? = null
            if (addToShoppingList && selectedIngredients.isNotEmpty()) {
                resolvedListId = if (createNewList) {
                    repository.createList(
                        name = saved.title.take(40),
                        iconKey = "cart",
                        colorHex = "#0D9488",
                        isShared = true
                    )?.id
                } else {
                    targetListId
                }

                if (!resolvedListId.isNullOrBlank()) {
                    val cats = categories.first()
                    val hist = itemHistory.first()
                    val mappedItems = selectedIngredients.mapNotNull { ing ->
                        val cleanName = ing.name.trim()
                        if (cleanName.isEmpty()) return@mapNotNull null
                        val qtyNote = MealPlannerEngine.formatQuantity(
                            quantity = ing.quantity,
                            unit = ing.unit,
                            quantityText = ing.quantityText
                        )?.trim()?.ifBlank { null }
                        val catId = ing.categoryName?.let { hintName ->
                            cats.firstOrNull { it.name.equals(hintName, ignoreCase = true) }?.id
                        } ?: SmartItemParser.parse(cleanName, cats, hist).suggestedCategoryId

                        ParsedItemInput(
                            name = cleanName,
                            quantity = qtyNote,
                            note = null,
                            suggestedCategoryId = catId
                        )
                    }
                    if (mappedItems.isNotEmpty()) {
                        val summary = repository.addImportedShoppingItems(resolvedListId, mappedItems)
                        _statusBanner.value = "Saved \"${saved.title}\" • ${summary.formatMessage()}"
                    } else {
                        _statusBanner.value = "Saved recipe \"${saved.title}\""
                    }
                } else {
                    _statusBanner.value = "Saved recipe \"${saved.title}\""
                }
            } else {
                _statusBanner.value = "Saved recipe \"${saved.title}\""
            }

            onCompleted(saved, resolvedListId)
        }
    }

    fun openQuickAddFromWidget() {
        _pendingQuickAddEvent.value = true
    }

    fun consumePendingQuickAddEvent() {
        _pendingQuickAddEvent.value = false
    }

    fun openScannerFromWidget(listId: String) {
        _pendingScannerListId.value = listId
    }

    fun consumePendingScannerListId() {
        _pendingScannerListId.value = null
    }

    fun importSharedShoppingItems(listId: String, items: List<ParsedItemInput>) {
        viewModelScope.launch {
            val summary = repository.addImportedShoppingItems(listId, items)
            _statusBanner.value = summary.formatMessage()
        }
    }

    fun importSharedTasks(taskListId: String, parentTaskId: String?, titles: List<String>) {
        viewModelScope.launch {
            val count = repository.addImportedTasks(taskListId, parentTaskId, titles)
            if (count > 0) {
                val noun = if (parentTaskId != null) "subtask" else "task"
                _statusBanner.value = "Added $count $noun${if (count == 1) "" else "s"}"
            }
        }
    }

    fun addVoiceShoppingItems(listId: String, items: List<VoiceParsedItem>) {
        viewModelScope.launch {
            val mapped = items.map {
                ParsedItemInput(
                    name = it.name,
                    quantity = it.quantity,
                    note = it.note,
                    suggestedCategoryId = it.categoryId
                )
            }
            val summary = repository.addImportedShoppingItems(listId, mapped)
            _statusBanner.value = summary.formatMessage()
        }
    }

    fun openTaskFromNotification(taskId: String) {
        _pendingNotificationTaskId.value = taskId
    }

    fun consumePendingNotificationTaskId() {
        _pendingNotificationTaskId.value = null
    }

    fun openEventFromNotification(eventId: String, dateIso: String?) {
        _pendingNotificationEvent.value = eventId to dateIso
    }

    fun consumePendingNotificationEvent() {
        _pendingNotificationEvent.value = null
    }

    fun quickAddShoppingItemFromDashboard(listId: String, rawInput: String) {
        viewModelScope.launch {
            val parsed = SmartItemParser.parse(rawInput, categories.value, itemHistory.value)
            if (parsed.name.isBlank()) return@launch
            when (val res = repository.addShoppingItem(
                listId = listId,
                categoryId = parsed.suggestedCategoryId,
                name = parsed.name,
                quantity = parsed.quantity,
                note = parsed.note,
                saveAsRegular = false
            )) {
                is ItemMutationResult.Added ->
                    _statusBanner.value = "Added ${res.itemName} to ${res.listName ?: "list"}"
                is ItemMutationResult.UpdatedExisting ->
                    _statusBanner.value = "Updated ${res.itemName} on ${res.listName}"
                is ItemMutationResult.AlreadyExists ->
                    _statusBanner.value = "${res.itemName} is already on ${res.listName}"
                is ItemMutationResult.RestoredFromCompleted ->
                    _statusBanner.value = "Moved ${res.itemName} back to ${res.listName}"
                is ItemMutationResult.DuplicateBlocked ->
                    _statusBanner.value = res.message
            }
        }
    }

    fun openListFromNotification(listId: String) {
        _pendingNotificationListId.value = listId
    }

    fun consumePendingNotificationListId() {
        _pendingNotificationListId.value = null
    }

    fun setActiveOpenListId(listId: String?) {
        repository.setActiveOpenListId(listId)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
        }
    }

    fun toggleQuickTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            prefs.setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.syncAll(force = true)
            repository.ensureRealtimeSubscribed()
            launch { repository.syncGoogleCalendarsSilent() }
        }
    }

    // --- Lists ---

    fun createList(
        name: String,
        iconKey: String,
        colorHex: String,
        isShared: Boolean,
        onCreated: (ShoppingListEntity) -> Unit
    ) {
        viewModelScope.launch {
            val created = repository.createList(name, iconKey, colorHex, isShared) ?: return@launch
            onCreated(created)
        }
    }

    fun updateList(list: ShoppingListEntity, name: String, iconKey: String, colorHex: String) {
        viewModelScope.launch {
            repository.updateList(list, name, iconKey, colorHex)
        }
    }

    fun prepareShare(list: ShoppingListEntity, onReady: (ShoppingListEntity) -> Unit) {
        viewModelScope.launch {
            val shared = if (list.isShared && !list.shareCode.isNullOrBlank()) {
                list
            } else {
                repository.enableSharing(list)
            }
            onReady(shared)
        }
    }

    fun makeListPrivate(list: ShoppingListEntity) {
        viewModelScope.launch {
            repository.makeListPrivate(list)
            _statusBanner.value = "\"${list.name}\" is now private"
        }
    }

    fun deleteList(list: ShoppingListEntity) {
        viewModelScope.launch {
            repository.deleteList(list)
            _statusBanner.value = "Deleted \"${list.name}\""
        }
    }

    fun leaveSharedList(list: ShoppingListEntity, onLeft: () -> Unit = {}) {
        viewModelScope.launch {
            repository.leaveSharedList(list)
                .onSuccess {
                    _statusBanner.value = "Left \"${list.name}\""
                    onLeft()
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not leave list"
                }
        }
    }

    fun openJoinDialog() {
        _joinState.value = JoinListUiState(showDialog = true)
    }

    fun dismissJoinDialog() {
        _joinState.value = JoinListUiState(showDialog = false)
    }

    fun handleIncomingShareCode(code: String) {
        val clean = code.trim().uppercase()
        if (clean.isEmpty()) return
        if (sessionStatus.value is SessionStatus.Authenticated) {
            joinListByCode(clean)
        } else {
            _pendingDeepLinkCode.value = clean
        }
    }

    fun joinListByCode(code: String) {
        viewModelScope.launch {
            _joinState.value = _joinState.value.copy(isJoining = true, errorMessage = null)
            repository.joinListByCode(code)
                .onSuccess { joined ->
                    _joinState.value = JoinListUiState(showDialog = false)
                    if (joined != null) {
                        _joinedListEvent.value = joined
                        _statusBanner.value = "Joined \"${joined.name}\""
                    } else {
                        _statusBanner.value = "Joined shared list"
                    }
                }
                .onFailure { err ->
                    _joinState.value = _joinState.value.copy(
                        isJoining = false,
                        errorMessage = err.localizedMessage ?: "Invalid invite code or offline."
                    )
                    _statusBanner.value = "Could not join list: ${err.localizedMessage ?: "check code or connection"}"
                }
        }
    }

    fun consumeJoinedListEvent() {
        _joinedListEvent.value = null
    }

    fun consumeStatusBanner() {
        _statusBanner.value = null
    }

    fun consumeActionableBanner() {
        _actionableBanner.value = null
    }

    // --- Items & Budget / Pantry ---

    fun suggestedPriceFor(name: String, listId: String?): Double? {
        val cleanKey = name.trim().replace(Regex("\\s+"), " ").lowercase()
        if (cleanKey.isEmpty()) return null
        val mem = itemPriceMemory.value
        if (!listId.isNullOrBlank()) {
            mem.firstOrNull { it.normalizedName == cleanKey && it.listKey == listId }
                ?.let { return ZarMoney.roundZar(it.lastPrice) }
        }
        return mem.firstOrNull { it.normalizedName == cleanKey && it.listKey == "*" }
            ?.let { ZarMoney.roundZar(it.lastPrice) }
    }

    fun addShoppingItem(
        listId: String,
        categoryId: String?,
        name: String,
        quantity: String?,
        note: String?,
        saveAsRegular: Boolean = false,
        estimatedPrice: Double? = null
    ) {
        viewModelScope.launch {
            when (
                val res = repository.addShoppingItem(
                    listId = listId,
                    categoryId = categoryId,
                    name = name,
                    quantity = quantity,
                    note = note,
                    saveAsRegular = saveAsRegular,
                    estimatedPrice = estimatedPrice
                )
            ) {
                is ItemMutationResult.UpdatedExisting ->
                    _statusBanner.value = "Updated ${res.itemName} on ${res.listName} (already on list)"
                is ItemMutationResult.AlreadyExists ->
                    _statusBanner.value = "${res.itemName} is already on ${res.listName}"
                is ItemMutationResult.RestoredFromCompleted ->
                    _statusBanner.value = "Moved ${res.itemName} back to ${res.listName}"
                is ItemMutationResult.DuplicateBlocked ->
                    _statusBanner.value = res.message
                is ItemMutationResult.Added -> Unit
            }
        }
    }

    fun updateShoppingItem(item: ShoppingItemEntity, learnCategory: Boolean) {
        viewModelScope.launch {
            val res = repository.updateShoppingItem(item, learnCategory)
            if (res is ItemMutationResult.DuplicateBlocked) {
                _statusBanner.value = res.message
            }
        }
    }

    fun toggleItemChecked(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.toggleItemChecked(item)
        }
    }

    fun deleteShoppingItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.softDeleteItem(item)
        }
    }

    fun clearCompletedInList(listId: String) {
        viewModelScope.launch {
            repository.clearCompletedInList(listId)
        }
    }

    fun clearCompletedAndLogTrip(
        listId: String,
        saveTrip: Boolean,
        storeName: String,
        finalAmount: Double?,
        notes: String?
    ) {
        viewModelScope.launch {
            val saved = repository.clearCompletedAndOptionallyLogTrip(
                listId = listId,
                saveTrip = saveTrip,
                storeName = storeName,
                finalAmount = finalAmount,
                notes = notes
            )
            _statusBanner.value = if (saved != null) {
                "Cleared completed & saved ${ZarMoney.formatZar(saved.totalAmount, alwaysShowCents = true)} for ${saved.storeName}"
            } else {
                "Cleared completed items"
            }
        }
    }

    fun updateMonthlyGroceryBudget(amount: Double?) {
        viewModelScope.launch {
            repository.updateMonthlyGroceryBudget(amount)
                .onSuccess {
                    _statusBanner.value = if (amount != null && amount > 0.0) {
                        "Monthly grocery budget set to ${ZarMoney.formatZar(amount)}"
                    } else {
                        "Monthly grocery budget target cleared"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Could not update monthly budget"
                }
        }
    }

    fun saveGroceryTrip(
        existingId: String? = null,
        listId: String?,
        storeName: String,
        totalAmount: Double,
        itemCount: Int,
        tripDate: String,
        notes: String?,
        isShared: Boolean
    ) {
        viewModelScope.launch {
            val saved = repository.saveGroceryTrip(
                existingId = existingId,
                listId = listId,
                storeName = storeName,
                totalAmount = totalAmount,
                itemCount = itemCount,
                tripDate = tripDate,
                notes = notes,
                isShared = isShared
            )
            if (saved != null) {
                _statusBanner.value = "Saved ${saved.storeName} (${ZarMoney.formatZar(saved.totalAmount, alwaysShowCents = true)})"
            }
        }
    }

    fun deleteGroceryTrip(trip: GroceryTripEntity) {
        viewModelScope.launch {
            repository.softDeleteGroceryTrip(trip)
            _statusBanner.value = "Removed ${trip.storeName} trip"
        }
    }

    fun savePantryItem(
        existingId: String? = null,
        name: String,
        storageArea: String,
        quantity: Double,
        unit: String?,
        lowStockThreshold: Double?,
        expiryDate: String?,
        barcode: String?,
        defaultListId: String?,
        notes: String?,
        isShared: Boolean
    ) {
        viewModelScope.launch {
            val saved = repository.savePantryItem(
                existingId = existingId,
                name = name,
                storageArea = storageArea,
                quantity = quantity,
                unit = unit,
                lowStockThreshold = lowStockThreshold,
                expiryDate = expiryDate,
                barcode = barcode,
                defaultListId = defaultListId,
                notes = notes,
                isShared = isShared
            )
            if (saved != null) {
                _statusBanner.value = "Saved ${saved.name} in ${saved.storageArea}"
            }
        }
    }

    fun deletePantryItem(item: PantryItemEntity) {
        viewModelScope.launch {
            repository.softDeletePantryItem(item)
            _statusBanner.value = "Removed ${item.name} from Pantry"
        }
    }

    fun adjustPantryQuantity(item: PantryItemEntity, delta: Double) {
        viewModelScope.launch {
            val res = repository.adjustPantryQuantity(item, delta)
            if (res.lowStockTriggered) {
                val qtyLabel = if (res.item.quantity <= 0.0) {
                    "${res.item.name} is now out of stock"
                } else {
                    "${res.item.name} is running low (${ZarMoney.formatQty(res.item.quantity, res.item.unit)})"
                }
                _actionableBanner.value = ActionableBanner(
                    message = qtyLabel,
                    actionLabel = "Add to List",
                    pantryItem = res.item
                )
            }
        }
    }

    fun scanOutPantryBarcode(rawBarcode: String) {
        viewModelScope.launch {
            when (val res = repository.scanOutPantryByBarcode(rawBarcode)) {
                is PantryScanOutResult.Decremented -> {
                    if (res.lowStockTriggered) {
                        val qtyLabel = if (res.item.quantity <= 0.0) {
                            "${res.item.name} is now out of stock"
                        } else {
                            "${res.item.name} is running low (${ZarMoney.formatQty(res.item.quantity, res.item.unit)})"
                        }
                        _actionableBanner.value = ActionableBanner(
                            message = qtyLabel,
                            actionLabel = "Add to List",
                            pantryItem = res.item
                        )
                    } else {
                        _statusBanner.value = "${res.item.name}: ${ZarMoney.formatQty(res.item.quantity, res.item.unit)} left"
                    }
                }
                is PantryScanOutResult.NotInPantry -> {
                    val label = res.suggestedName ?: "Barcode ${res.barcode}"
                    _statusBanner.value = "$label isn't in your Pantry yet — use Scan In (+) to add it"
                }
            }
        }
    }

    suspend fun findPantryItemByBarcode(barcode: String): PantryItemEntity? =
        repository.findPantryItemByBarcode(barcode)

    suspend fun lookupBarcodeDirect(barcode: String): BarcodeLookupResult =
        repository.lookupBarcode(barcode)

    fun addPantryItemToShoppingList(item: PantryItemEntity) {
        viewModelScope.launch {
            val fallbackId = item.defaultListId
                ?: lists.value.firstOrNull { it.isShared }?.id
                ?: lists.value.firstOrNull()?.id
            if (fallbackId.isNullOrBlank()) {
                _statusBanner.value = "Create a shopping list first"
                return@launch
            }
            when (val res = repository.addPantryItemToShoppingList(item, fallbackId)) {
                is ItemMutationResult.Added ->
                    _statusBanner.value = "Added ${res.itemName} to ${res.listName ?: "list"}"
                is ItemMutationResult.UpdatedExisting ->
                    _statusBanner.value = "Updated ${res.itemName} on ${res.listName}"
                is ItemMutationResult.AlreadyExists ->
                    _statusBanner.value = "${res.itemName} is already on ${res.listName}"
                is ItemMutationResult.RestoredFromCompleted ->
                    _statusBanner.value = "Moved ${res.itemName} back to ${res.listName}"
                is ItemMutationResult.DuplicateBlocked ->
                    _statusBanner.value = res.message
            }
        }
    }

    // --- Family Recipe Vault & Weekly Meal Planner ---

    fun saveRecipe(
        existingId: String? = null,
        title: String,
        category: String,
        tagsCsv: String,
        servings: Int,
        prepMinutes: Int,
        cookMinutes: Int,
        steps: List<String>,
        notes: String?,
        isShared: Boolean,
        ingredients: List<RecipeIngredientDraft>,
        onSaved: (RecipeEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveRecipe(
                existingId = existingId,
                title = title,
                category = category,
                tagsCsv = tagsCsv,
                servings = servings,
                prepMinutes = prepMinutes,
                cookMinutes = cookMinutes,
                steps = steps,
                notes = notes,
                isShared = isShared,
                ingredients = ingredients
            )
            if (saved != null) {
                _statusBanner.value = "Saved recipe \"${saved.title}\""
                onSaved(saved)
            }
        }
    }

    fun deleteRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            repository.softDeleteRecipe(recipe)
            _statusBanner.value = "Deleted \"${recipe.title}\""
        }
    }

    fun saveMealPlanEntry(
        existingId: String? = null,
        planDate: String,
        mealSlot: String,
        recipeId: String?,
        customTitle: String?,
        servingsOverride: Int?,
        notes: String?,
        isShared: Boolean
    ) {
        viewModelScope.launch {
            val saved = repository.saveMealPlanEntry(
                existingId = existingId,
                planDate = planDate,
                mealSlot = mealSlot,
                recipeId = recipeId,
                customTitle = customTitle,
                servingsOverride = servingsOverride,
                notes = notes,
                isShared = isShared
            )
            if (saved != null) {
                _statusBanner.value = "Meal plan updated"
            }
        }
    }

    fun deleteMealPlanEntry(entry: MealPlanEntryEntity) {
        viewModelScope.launch {
            repository.softDeleteMealPlanEntry(entry)
            _statusBanner.value = "Removed meal from plan"
        }
    }

    fun sendMealIngredientsToShoppingList(listId: String, items: List<ParsedItemInput>) {
        viewModelScope.launch {
            val summary = repository.addImportedShoppingItems(listId, items)
            _statusBanner.value = summary.formatMessage()
        }
    }

    // --- Household Hub (Checklists, Logbook, Pinboard) & Kids Mode Preview ---

    fun setAdminPreviewKidMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAdminPreviewKidMode(enabled)
        }
    }

    fun saveChecklist(
        existingId: String? = null,
        title: String,
        category: String,
        iconKey: String = "luggage",
        notes: String?,
        isShared: Boolean,
        onSaved: (ReusableChecklistEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveChecklist(
                existingId = existingId,
                title = title,
                category = category,
                iconKey = iconKey,
                notes = notes,
                isShared = isShared
            )
            if (saved != null) {
                _statusBanner.value = "Saved checklist \"${saved.title}\""
                onSaved(saved)
            }
        }
    }

    fun deleteChecklist(checklist: ReusableChecklistEntity) {
        viewModelScope.launch {
            repository.softDeleteChecklist(checklist)
            _statusBanner.value = "Deleted \"${checklist.title}\""
        }
    }

    fun saveChecklistItem(
        checklist: ReusableChecklistEntity,
        existingId: String? = null,
        sectionName: String?,
        title: String,
        quantity: String?
    ) {
        viewModelScope.launch {
            repository.saveChecklistItem(
                checklist = checklist,
                existingId = existingId,
                sectionName = sectionName,
                title = title,
                quantity = quantity
            )
        }
    }

    fun toggleChecklistItem(item: ReusableChecklistItemEntity) {
        viewModelScope.launch {
            repository.toggleChecklistItem(item)
        }
    }

    fun deleteChecklistItem(item: ReusableChecklistItemEntity) {
        viewModelScope.launch {
            repository.softDeleteChecklistItem(item)
        }
    }

    fun resetChecklist(checklist: ReusableChecklistEntity) {
        viewModelScope.launch {
            repository.resetChecklist(checklist)
            _statusBanner.value = "Reset all items on \"${checklist.title}\""
        }
    }

    fun sendChecklistItemsToShoppingList(listId: String, items: List<ReusableChecklistItemEntity>) {
        viewModelScope.launch {
            val cats = categories.value
            val hist = itemHistory.value
            val mapped = items.map { item ->
                val parsed = SmartItemParser.parse(item.title, cats, hist)
                ParsedItemInput(
                    name = parsed.name.ifBlank { item.title },
                    quantity = item.quantity?.trim()?.ifBlank { null } ?: parsed.quantity,
                    note = item.sectionName?.takeIf { it.isNotBlank() && it != "General" },
                    suggestedCategoryId = parsed.suggestedCategoryId
                )
            }
            val summary = repository.addImportedShoppingItems(listId, mapped)
            _statusBanner.value = summary.formatMessage()
        }
    }

    fun saveLogbookEntry(
        existingId: String? = null,
        category: String,
        title: String,
        subtitle: String?,
        referenceCode: String?,
        contactPhone: String?,
        lastDate: String?,
        nextDueDate: String?,
        notes: String?,
        isShared: Boolean,
        newLocalPhotoUri: Uri? = null,
        removePhoto: Boolean = false,
        service: LogbookServiceDetails = LogbookServiceDetails(),
        scheduleCalendarReminder: Boolean = false
    ) {
        viewModelScope.launch {
            val saved = repository.saveLogbookEntry(
                existingId = existingId,
                category = category,
                title = title,
                subtitle = subtitle,
                referenceCode = referenceCode,
                contactPhone = contactPhone,
                lastDate = lastDate,
                nextDueDate = nextDueDate,
                notes = notes,
                isShared = isShared,
                newLocalPhotoUri = newLocalPhotoUri,
                removePhoto = removePhoto,
                service = service
            )
            if (saved != null) {
                if (scheduleCalendarReminder && !saved.nextDueDate.isNullOrBlank()) {
                    val event = repository.upsertServiceDueCalendarReminder(saved)
                    _statusBanner.value = if (event != null) {
                        "Saved \"${saved.title}\" & scheduled reminder for ${saved.nextDueDate}"
                    } else {
                        "Saved \"${saved.title}\" to Logbook"
                    }
                } else {
                    _statusBanner.value = "Saved \"${saved.title}\" to Logbook"
                }
            }
        }
    }

    fun deleteLogbookEntry(entry: LogbookEntryEntity) {
        viewModelScope.launch {
            repository.softDeleteLogbookEntry(entry)
            _statusBanner.value = "Removed \"${entry.title}\" from Logbook"
        }
    }

    suspend fun loadLogbookPhoto(entry: LogbookEntryEntity): File? =
        repository.ensureLogbookPhotoFile(entry)

    fun createCameraCaptureUri(): Pair<Uri, File>? =
        repository.photoManager?.createCameraCaptureUri()

    fun createCalendarEventFromLogbookDueDate(entry: LogbookEntryEntity) {
        val dueIso = entry.nextDueDate?.trim()?.takeIf { it.isNotEmpty() } ?: return
        viewModelScope.launch {
            val event = repository.upsertServiceDueCalendarReminder(entry)
            if (event != null) {
                _statusBanner.value = "Reminder set: \"${event.title}\" on $dueIso"
            }
        }
    }

    fun savePinboardNote(
        existingId: String? = null,
        category: String,
        title: String,
        body: String,
        copyValue: String?,
        isPinned: Boolean,
        colorHex: String,
        isShared: Boolean
    ) {
        viewModelScope.launch {
            val saved = repository.savePinboardNote(
                existingId = existingId,
                category = category,
                title = title,
                body = body,
                copyValue = copyValue,
                isPinned = isPinned,
                colorHex = colorHex,
                isShared = isShared
            )
            if (saved != null) {
                _statusBanner.value = "Pinned \"${saved.title}\""
            }
        }
    }

    fun togglePinboardPinned(note: PinboardNoteEntity) {
        viewModelScope.launch {
            repository.togglePinboardPinned(note)
        }
    }

    fun deletePinboardNote(note: PinboardNoteEntity) {
        viewModelScope.launch {
            repository.softDeletePinboardNote(note)
            _statusBanner.value = "Removed \"${note.title}\""
        }
    }

    fun addRegularToList(regular: RegularItemEntity, fallbackListId: String) {
        viewModelScope.launch {
            when (val res = repository.addRegularToShoppingList(regular, fallbackListId)) {
                is ItemMutationResult.Added ->
                    _statusBanner.value = "Added ${res.itemName} to ${res.listName ?: "list"}"
                is ItemMutationResult.UpdatedExisting ->
                    _statusBanner.value = "Updated ${res.itemName} on ${res.listName} (already on list)"
                is ItemMutationResult.AlreadyExists ->
                    _statusBanner.value = "${res.itemName} is already on ${res.listName}"
                is ItemMutationResult.RestoredFromCompleted ->
                    _statusBanner.value = "Moved ${res.itemName} back to ${res.listName}"
                is ItemMutationResult.DuplicateBlocked ->
                    _statusBanner.value = res.message
            }
        }
    }

    fun saveRegularItem(
        name: String,
        defaultQuantity: String?,
        defaultListId: String?,
        defaultCategoryId: String?,
        existingId: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.saveRegularItem(name, defaultQuantity, defaultListId, defaultCategoryId, existingId)
            if (res is ItemMutationResult.DuplicateBlocked) {
                _statusBanner.value = res.message
            }
        }
    }

    fun deleteRegularItem(regular: RegularItemEntity) {
        viewModelScope.launch {
            repository.softDeleteRegularItem(regular)
        }
    }

    fun updateCategoryOrder(reordered: List<CategoryEntity>) {
        viewModelScope.launch {
            repository.updateCategoryOrder(reordered)
        }
    }

    // --- Task Manager ---

    fun saveTaskList(
        existing: TaskListEntity?,
        name: String,
        iconKey: String,
        colorHex: String,
        isShared: Boolean,
        defaultView: String,
        onSaved: (TaskListEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveTaskList(existing, name, iconKey, colorHex, isShared, defaultView)
            if (saved != null) onSaved(saved)
        }
    }

    fun updateTaskListDefaultView(list: TaskListEntity, defaultView: String) {
        viewModelScope.launch {
            repository.updateTaskListDefaultView(list, defaultView)
        }
    }

    fun deleteTaskList(list: TaskListEntity) {
        viewModelScope.launch {
            repository.softDeleteTaskList(list)
            _statusBanner.value = "Deleted \"${list.name}\""
        }
    }

    fun saveTask(
        existing: TaskEntity?,
        taskListId: String,
        title: String,
        notes: String?,
        assignedTo: String?,
        status: String,
        priority: String,
        dueDate: String?,
        dueTime: String?,
        reminderMinutesBefore: Int?,
        recurrenceRule: String?,
        initialSubtasks: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val (_, nextDue) = repository.saveTask(
                existing = existing,
                taskListId = taskListId,
                title = title,
                notes = notes,
                assignedTo = assignedTo,
                status = status,
                priority = priority,
                dueDate = dueDate,
                dueTime = dueTime,
                reminderMinutesBefore = reminderMinutesBefore,
                recurrenceRule = recurrenceRule,
                initialSubtasks = initialSubtasks
            )
            if (!nextDue.isNullOrBlank()) {
                _statusBanner.value = "Next occurrence scheduled for $nextDue"
            }
        }
    }

    fun setTaskStatus(task: TaskEntity, newStatus: String) {
        viewModelScope.launch {
            val nextDue = repository.setTaskStatus(task, newStatus)
            if (!nextDue.isNullOrBlank()) {
                _statusBanner.value = "Completed! Next occurrence scheduled for $nextDue"
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.softDeleteTask(task)
            _statusBanner.value = "Deleted \"${task.title}\""
        }
    }

    fun addSubtask(task: TaskEntity, title: String) {
        viewModelScope.launch {
            repository.addSubtask(task, title)
        }
    }

    fun toggleSubtask(subtask: TaskSubtaskEntity) {
        viewModelScope.launch {
            repository.toggleSubtask(subtask)
        }
    }

    fun deleteSubtask(subtask: TaskSubtaskEntity) {
        viewModelScope.launch {
            repository.softDeleteSubtask(subtask)
        }
    }

    fun sendTaskItemToShoppingList(
        listId: String,
        rawItemText: String,
        explicitQty: String?
    ) {
        viewModelScope.launch {
            val parsed = SmartItemParser.parse(rawItemText, categories.value, itemHistory.value)
            if (parsed.name.isBlank()) return@launch
            val qty = explicitQty?.trim()?.ifBlank { null } ?: parsed.quantity
            when (val res = repository.addShoppingItem(
                listId = listId,
                categoryId = parsed.suggestedCategoryId,
                name = parsed.name,
                quantity = qty,
                note = parsed.note,
                saveAsRegular = false
            )) {
                is ItemMutationResult.Added ->
                    _statusBanner.value = "Added ${res.itemName} to ${res.listName ?: "shopping list"}"
                is ItemMutationResult.UpdatedExisting ->
                    _statusBanner.value = "Updated ${res.itemName} on ${res.listName}"
                is ItemMutationResult.AlreadyExists ->
                    _statusBanner.value = "${res.itemName} is already on ${res.listName}"
                is ItemMutationResult.RestoredFromCompleted ->
                    _statusBanner.value = "Moved ${res.itemName} back to ${res.listName}"
                is ItemMutationResult.DuplicateBlocked ->
                    _statusBanner.value = res.message
            }
        }
    }

    // --- Family Calendar & Accent Color ---

    fun saveCalendarEvent(
        existing: CalendarEventEntity?,
        title: String,
        location: String?,
        notes: String?,
        date: LocalDate,
        isAllDay: Boolean,
        startTime: LocalTime,
        endTime: LocalTime,
        isShared: Boolean,
        assignedMemberIds: List<String>,
        colorHex: String?,
        recurrenceRule: String?,
        reminderMinutesBefore: Int?,
        externalCalendarId: String? = null
    ) {
        viewModelScope.launch {
            repository.saveCalendarEvent(
                existing = existing,
                title = title,
                location = location,
                notes = notes,
                date = date,
                isAllDay = isAllDay,
                startTime = startTime,
                endTime = endTime,
                isShared = isShared,
                assignedMemberIds = assignedMemberIds,
                colorHex = colorHex,
                recurrenceRule = recurrenceRule,
                reminderMinutesBefore = reminderMinutesBefore,
                externalCalendarId = externalCalendarId
            )
        }
    }

    // --- Google Calendar Sync (Phase 4B) ---

    fun consumeGoogleConsentIntent() {
        _googleConsentIntent.value = null
    }

    fun connectOrRefreshGoogleCalendar() {
        viewModelScope.launch {
            _isSyncingGoogleCalendar.value = true
            when (val auth = repository.authorizeGoogleCalendar()) {
                is GoogleAuthOutcome.Authorized -> {
                    val result = repository.onGoogleTokenObtained(auth.accessToken, alsoSync = true)
                    result.onSuccess { summary ->
                        if (repository.hasEnabledGoogleCalendars()) {
                            ListSyncWorker.WorkScheduler.schedule(appContext)
                        }
                        _statusBanner.value = if (summary.calendarsSynced > 0) {
                            "Google Calendar synced"
                        } else {
                            "Google account connected — choose calendars to sync"
                        }
                    }.onFailure { err ->
                        _statusBanner.value = err.localizedMessage ?: "Failed to load Google Calendars"
                    }
                }
                is GoogleAuthOutcome.NeedsConsent -> {
                    _googleConsentIntent.value = auth.pendingIntent
                }
                is GoogleAuthOutcome.Failed -> {
                    prefs.setGoogleCalendarLastError(auth.message)
                    _statusBanner.value = auth.message
                }
            }
            _isSyncingGoogleCalendar.value = false
        }
    }

    fun onGoogleConsentResult(data: Intent?) {
        viewModelScope.launch {
            _isSyncingGoogleCalendar.value = true
            val tokenResult = GoogleCalendarAuthManager().extractTokenFromActivityResult(appContext, data)
            tokenResult.fold(
                onSuccess = { token ->
                    val syncRes = repository.onGoogleTokenObtained(token, alsoSync = true)
                    syncRes.onSuccess { summary ->
                        if (repository.hasEnabledGoogleCalendars()) {
                            ListSyncWorker.WorkScheduler.schedule(appContext)
                        }
                        _statusBanner.value = if (summary.calendarsSynced > 0) {
                            "Google Calendar connected & synced"
                        } else {
                            "Google account connected — pick calendars to sync"
                        }
                    }.onFailure { err ->
                        _statusBanner.value = err.localizedMessage ?: "Failed to fetch calendars"
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Google Calendar authorization cancelled"
                    prefs.setGoogleCalendarLastError(msg)
                    _statusBanner.value = msg
                }
            )
            _isSyncingGoogleCalendar.value = false
        }
    }

    fun syncGoogleCalendarsNow() {
        viewModelScope.launch {
            _isSyncingGoogleCalendar.value = true
            when (val auth = repository.authorizeGoogleCalendar()) {
                is GoogleAuthOutcome.Authorized -> {
                    repository.syncGoogleCalendarsWithToken(auth.accessToken)
                        .onSuccess { summary ->
                            val totalChanges = summary.pulledCount + summary.pushedCount + summary.deletedCount
                            _statusBanner.value = when {
                                summary.calendarsSynced == 0 -> "Turn on at least one calendar to sync"
                                totalChanges == 0 -> "Google Calendar is up to date"
                                else -> "Google Calendar synced ($totalChanges updated)"
                            }
                        }
                        .onFailure { err ->
                            _statusBanner.value = err.localizedMessage ?: "Google Calendar sync failed"
                        }
                }
                is GoogleAuthOutcome.NeedsConsent -> {
                    _googleConsentIntent.value = auth.pendingIntent
                }
                is GoogleAuthOutcome.Failed -> {
                    prefs.setGoogleCalendarLastError(auth.message)
                    _statusBanner.value = auth.message
                }
            }
            _isSyncingGoogleCalendar.value = false
        }
    }

    fun updateCalendarSyncConfig(config: CalendarSyncConfigEntity) {
        viewModelScope.launch {
            repository.updateCalendarSyncConfig(config)
            if (config.isEnabled || prefs.notificationsEnabled.first() || repository.hasEnabledGoogleCalendars()) {
                ListSyncWorker.WorkScheduler.schedule(appContext)
            } else {
                ListSyncWorker.WorkScheduler.cancel(appContext)
            }
        }
    }

    fun disconnectGoogleCalendar(removeSyncedCopies: Boolean) {
        viewModelScope.launch {
            _isSyncingGoogleCalendar.value = true
            repository.disconnectGoogleCalendar(removeSyncedCopies)
            if (!prefs.notificationsEnabled.first()) {
                ListSyncWorker.WorkScheduler.cancel(appContext)
            }
            _isSyncingGoogleCalendar.value = false
            _statusBanner.value = if (removeSyncedCopies) {
                "Disconnected Google Calendar & removed synced events"
            } else {
                "Disconnected Google Calendar"
            }
        }
    }

    fun deleteCalendarEvent(event: CalendarEventEntity) {
        viewModelScope.launch {
            repository.softDeleteCalendarEvent(event)
            _statusBanner.value = "Deleted \"${event.title}\""
        }
    }

    fun stopRepeatingEventFromDate(event: CalendarEventEntity, fromDate: LocalDate) {
        viewModelScope.launch {
            repository.stopRepeatingEventFromDate(event, fromDate)
            _statusBanner.value = "Updated repeating series"
        }
    }

    fun updateMyAccentColor(colorHex: String) {
        viewModelScope.launch {
            repository.updateMyAccentColor(colorHex)
            _statusBanner.value = "Calendar color updated"
        }
    }

    // --- App Updates ---

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                isChecking = !silent,
                errorMessage = null,
                noUpdateMessage = null
            )
            val result = updater.checkForUpdate()
            result.onSuccess { info ->
                _updateState.value = _updateState.value.copy(
                    isChecking = false,
                    availableUpdate = info,
                    noUpdateMessage = if (info == null && !silent) "You're on the latest version!" else null
                )
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    isChecking = false,
                    errorMessage = if (!silent) (err.localizedMessage ?: "Could not check for updates.") else null
                )
            }
        }
    }

    fun startUpdateDownload() {
        val info = _updateState.value.availableUpdate ?: return
        if (!updater.canInstallUnknownApps()) {
            _updateState.value = _updateState.value.copy(needsUnknownSourcesPermission = true)
            return
        }
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                isDownloading = true,
                downloadProgress = 0f,
                errorMessage = null,
                needsUnknownSourcesPermission = false
            )
            val result = updater.downloadAndInstall(info) { progress ->
                _updateState.value = _updateState.value.copy(downloadProgress = progress)
            }
            result.onSuccess {
                _updateState.value = _updateState.value.copy(
                    isDownloading = false,
                    availableUpdate = null
                )
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    isDownloading = false,
                    errorMessage = err.localizedMessage ?: "Failed to download or install update."
                )
            }
        }
    }

    fun openInstallUnknownAppsSettings() {
        updater.openUnknownAppSourcesSettings()
        _updateState.value = _updateState.value.copy(needsUnknownSourcesPermission = false)
    }

    fun dismissUpdateDialog() {
        _updateState.value = _updateState.value.copy(
            availableUpdate = null,
            errorMessage = null,
            needsUnknownSourcesPermission = false
        )
    }

    // --- Family Admin & Invites ---

    fun loadFamilyOverview() {
        viewModelScope.launch {
            _familyState.value = _familyState.value.copy(isLoading = true, errorMessage = null)
            repository.fetchFamilyOverview()
                .onSuccess { res ->
                    _familyState.value = _familyState.value.copy(
                        isLoading = false,
                        members = res.members,
                        invites = res.invites,
                        errorMessage = res.error
                    )
                }
                .onFailure { err ->
                    _familyState.value = _familyState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Could not load family members."
                    )
                }
        }
    }

    fun createFamilyInvite(
        invitedName: String,
        role: String,
        autoListIds: List<String>,
        onCreated: (FamilyInviteDto) -> Unit
    ) {
        viewModelScope.launch {
            _familyState.value = _familyState.value.copy(isActionInProgress = true, errorMessage = null)
            repository.createFamilyInvite(invitedName, role, autoListIds)
                .onSuccess { invite ->
                    _familyState.value = _familyState.value.copy(isActionInProgress = false)
                    loadFamilyOverview()
                    onCreated(invite)
                }
                .onFailure { err ->
                    _familyState.value = _familyState.value.copy(
                        isActionInProgress = false,
                        errorMessage = err.localizedMessage ?: "Failed to create invite."
                    )
                }
        }
    }

    fun createMemberDirectly(
        displayName: String,
        email: String,
        password: String,
        role: String,
        autoListIds: List<String>
    ) {
        viewModelScope.launch {
            _familyState.value = _familyState.value.copy(isActionInProgress = true, errorMessage = null)
            repository.createMemberDirectly(displayName, email, password, role, autoListIds)
                .onSuccess {
                    _familyState.value = _familyState.value.copy(isActionInProgress = false)
                    _statusBanner.value = "Added $displayName to family"
                    loadFamilyOverview()
                }
                .onFailure { err ->
                    _familyState.value = _familyState.value.copy(
                        isActionInProgress = false,
                        errorMessage = err.localizedMessage ?: "Failed to create member."
                    )
                }
        }
    }

    fun revokeFamilyInvite(invite: FamilyInviteDto) {
        viewModelScope.launch {
            _familyState.value = _familyState.value.copy(isActionInProgress = true, errorMessage = null)
            repository.revokeFamilyInvite(invite.id)
                .onSuccess {
                    _familyState.value = _familyState.value.copy(isActionInProgress = false)
                    _statusBanner.value = "Revoked invite for ${invite.invitedName}"
                    loadFamilyOverview()
                }
                .onFailure { err ->
                    _familyState.value = _familyState.value.copy(
                        isActionInProgress = false,
                        errorMessage = err.localizedMessage ?: "Failed to revoke invite."
                    )
                }
        }
    }

    fun updateFamilyMemberRole(member: FamilyMemberDto, newRole: String) {
        viewModelScope.launch {
            _familyState.value = _familyState.value.copy(isActionInProgress = true, errorMessage = null)
            repository.updateFamilyMemberRole(member.userId, newRole)
                .onSuccess {
                    _familyState.value = _familyState.value.copy(isActionInProgress = false)
                    _statusBanner.value = "${member.displayName} is now ${newRole.replaceFirstChar { it.uppercase() }}"
                    loadFamilyOverview()
                }
                .onFailure { err ->
                    _familyState.value = _familyState.value.copy(
                        isActionInProgress = false,
                        errorMessage = err.localizedMessage ?: "Failed to update role."
                    )
                }
        }
    }

    fun removeFamilyMember(member: FamilyMemberDto) {
        viewModelScope.launch {
            _familyState.value = _familyState.value.copy(isActionInProgress = true, errorMessage = null)
            repository.removeFamilyMember(member.userId)
                .onSuccess {
                    _familyState.value = _familyState.value.copy(isActionInProgress = false)
                    _statusBanner.value = "Removed ${member.displayName}"
                    loadFamilyOverview()
                }
                .onFailure { err ->
                    _familyState.value = _familyState.value.copy(
                        isActionInProgress = false,
                        errorMessage = err.localizedMessage ?: "Failed to remove member."
                    )
                }
        }
    }

    fun openAcceptInviteScreen(initialCode: String = "") {
        _inviteFlowState.value = InviteFlowState(
            showAcceptInvite = true,
            initialCode = initialCode.trim().uppercase()
        )
    }

    fun closeAcceptInviteScreen() {
        _inviteFlowState.value = InviteFlowState(showAcceptInvite = false)
    }

    fun handleIncomingFamilyInviteCode(code: String) {
        val clean = code.trim().uppercase()
        if (clean.isEmpty()) return
        if (sessionStatus.value is SessionStatus.Authenticated) {
            _statusBanner.value = "You're already signed in. Sign out first to accept a family invite."
        } else {
            openAcceptInviteScreen(clean)
        }
    }

    fun previewFamilyInvite(code: String) {
        viewModelScope.launch {
            _inviteFlowState.value = _inviteFlowState.value.copy(isLoading = true, errorMessage = null)
            repository.previewFamilyInvite(code)
                .onSuccess { preview ->
                    _inviteFlowState.value = _inviteFlowState.value.copy(
                        isLoading = false,
                        preview = preview,
                        errorMessage = if (!preview.valid) (preview.error ?: "Invalid invite code") else null
                    )
                }
                .onFailure { err ->
                    _inviteFlowState.value = _inviteFlowState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Could not verify invite code."
                    )
                }
        }
    }

    fun acceptFamilyInvite(code: String, email: String, password: String, displayName: String) {
        viewModelScope.launch {
            _inviteFlowState.value = _inviteFlowState.value.copy(isLoading = true, errorMessage = null)
            repository.acceptFamilyInvite(code, email, password, displayName)
                .onSuccess {
                    _inviteFlowState.value = InviteFlowState(showAcceptInvite = false)
                }
                .onFailure { err ->
                    _inviteFlowState.value = _inviteFlowState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to create account."
                    )
                }
        }
    }

    companion object {
        fun factory(app: CartVRApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CartVrViewModel(
                        app.applicationContext,
                        app.repository,
                        app.preferences,
                        app.updater
                    ) as T
                }
            }
    }
}
