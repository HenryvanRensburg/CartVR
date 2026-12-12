package com.cartvr.app.data.sync

import android.content.Context
import android.net.Uri
import com.cartvr.app.data.calendar.GoogleAuthExpiredException
import com.cartvr.app.data.calendar.GoogleAuthOutcome
import com.cartvr.app.data.calendar.GoogleCalendarApiClient
import com.cartvr.app.data.calendar.GoogleCalendarApiException
import com.cartvr.app.data.calendar.GoogleCalendarAuthManager
import com.cartvr.app.data.calendar.GoogleCalendarSyncEngine
import com.cartvr.app.data.calendar.GoogleSyncSummary
import com.cartvr.app.data.diagnostics.CrashLogger
import com.cartvr.app.data.ocr.InvoiceTextRecognizer
import com.cartvr.app.data.recipe.AiMediaPartDto
import com.cartvr.app.data.recipe.RecipeAiClient
import com.cartvr.app.data.recipe.RecipeAiOutcome
import com.cartvr.app.data.recipe.RecipeAiRequestDto
import com.cartvr.app.data.recipe.RecipeMediaExtractor
import com.cartvr.app.domain.HouseholdHelpers
import com.cartvr.app.domain.LogbookCategory
import com.cartvr.app.domain.LogbookServiceDetails
import com.cartvr.app.domain.RecipeTextParser
import com.cartvr.app.data.local.dao.CartVrDao
import com.cartvr.app.data.local.dao.HouseholdDao
import com.cartvr.app.data.local.dao.KitchenDao
import com.cartvr.app.data.local.dao.OrganizerDao
import com.cartvr.app.data.local.dao.StoreDao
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
import com.cartvr.app.data.local.entity.SyncStatus
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskListEntity
import com.cartvr.app.data.local.entity.TaskSubtaskEntity
import com.cartvr.app.data.notifications.ItemChangeKind
import com.cartvr.app.data.notifications.LiveSyncService
import com.cartvr.app.data.notifications.NotificationBundler
import com.cartvr.app.data.notifications.NotificationHelper
import com.cartvr.app.data.notifications.PendingListChange
import com.cartvr.app.data.notifications.ReminderScheduler
import com.cartvr.app.data.preferences.AppPreferences
import com.cartvr.app.data.remote.FamilyApiClient
import com.cartvr.app.data.remote.OpenFoodFactsClient
import com.cartvr.app.data.remote.SupabaseProvider
import com.cartvr.app.data.remote.dto.CalendarEventDto
import com.cartvr.app.data.remote.dto.CategoryDto
import com.cartvr.app.data.remote.dto.EdgeActionResponse
import com.cartvr.app.data.remote.dto.FamilyInviteDto
import com.cartvr.app.data.remote.dto.FamilyInviteInsertDto
import com.cartvr.app.data.remote.dto.FamilyOverviewResponse
import com.cartvr.app.data.remote.dto.GroceryTripDto
import com.cartvr.app.data.remote.dto.HouseholdBudgetDto
import com.cartvr.app.data.remote.dto.HouseholdMemberDto
import com.cartvr.app.data.remote.dto.InvitePreviewResponse
import com.cartvr.app.data.remote.dto.ItemHistoryDto
import com.cartvr.app.data.remote.dto.ItemPriceMemoryDto
import com.cartvr.app.data.remote.dto.ListMemberDto
import com.cartvr.app.data.remote.dto.LogbookEntryDto
import com.cartvr.app.data.remote.dto.LoyaltyCardDto
import com.cartvr.app.data.remote.dto.MealPlanEntryDto
import com.cartvr.app.data.remote.dto.PantryItemDto
import com.cartvr.app.data.remote.dto.PinboardNoteDto
import com.cartvr.app.data.remote.dto.ProductBarcodeDto
import com.cartvr.app.data.remote.dto.ProfileDto
import com.cartvr.app.data.remote.dto.RecipeDto
import com.cartvr.app.data.remote.dto.RecipeIngredientDto
import com.cartvr.app.data.remote.dto.RegularItemDto
import com.cartvr.app.data.remote.dto.ReusableChecklistDto
import com.cartvr.app.data.remote.dto.ReusableChecklistItemDto
import com.cartvr.app.data.remote.dto.ShoppingItemDto
import com.cartvr.app.data.remote.dto.ShoppingListDto
import com.cartvr.app.data.remote.dto.TaskDto
import com.cartvr.app.data.remote.dto.TaskListDto
import com.cartvr.app.data.remote.dto.TaskSubtaskDto
import com.cartvr.app.data.remote.dto.toDto
import com.cartvr.app.data.remote.dto.toEntity
import com.cartvr.app.data.storage.LogbookPhotoManager
import com.cartvr.app.domain.CalendarRecurrence
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.ParsedItemInput
import com.cartvr.app.domain.RecipeIngredientDraft
import com.cartvr.app.domain.SmartItemParser
import com.cartvr.app.domain.TaskRecurrence
import com.cartvr.app.domain.ZarMoney
import com.cartvr.app.widget.WidgetUpdater
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class SyncState {
    SYNCED,
    SYNCING,
    OFFLINE,
    ERROR
}

sealed class ItemMutationResult {
    data class Added(val itemName: String, val listName: String? = null) : ItemMutationResult()
    data class UpdatedExisting(val itemName: String, val listName: String) : ItemMutationResult()
    data class AlreadyExists(val itemName: String, val listName: String) : ItemMutationResult()
    data class RestoredFromCompleted(val itemName: String, val listName: String) : ItemMutationResult()
    data class DuplicateBlocked(val message: String) : ItemMutationResult()
}

enum class BarcodeLookupSource {
    HOUSEHOLD_LIBRARY,
    OPEN_FOOD_FACTS,
    UNKNOWN
}

data class BarcodeLookupResult(
    val barcode: String,
    val source: BarcodeLookupSource,
    val suggestedName: String = "",
    val suggestedQuantity: String? = null,
    val suggestedCategoryName: String? = null,
    val suggestedCategoryId: String? = null,
    val suggestedPrice: Double? = null,
    val brand: String? = null,
    val existingRecordId: String? = null
)

data class PantryAdjustResult(
    val item: PantryItemEntity,
    val lowStockTriggered: Boolean
)

sealed interface PantryScanOutResult {
    data class Decremented(val item: PantryItemEntity, val lowStockTriggered: Boolean) : PantryScanOutResult
    data class NotInPantry(val barcode: String, val suggestedName: String?) : PantryScanOutResult
}

data class BatchImportSummary(
    val addedCount: Int,
    val restoredCount: Int,
    val updatedCount: Int,
    val alreadyExistsCount: Int
) {
    fun formatMessage(): String {
        val parts = mutableListOf<String>()
        if (addedCount > 0) parts += "Added $addedCount item${if (addedCount == 1) "" else "s"}"
        if (restoredCount > 0) parts += "$restoredCount moved back from Completed"
        if (updatedCount > 0) parts += "$updatedCount updated"
        if (alreadyExistsCount > 0) parts += "$alreadyExistsCount already on list"
        return if (parts.isEmpty()) "No items imported" else parts.joinToString(" • ")
    }
}

class CartVrRepository(
    private val dao: CartVrDao,
    private val organizerDao: OrganizerDao,
    private val storeDao: StoreDao,
    private val kitchenDao: KitchenDao,
    private val householdDao: HouseholdDao,
    private val prefs: AppPreferences,
    private val networkMonitor: NetworkMonitor,
    private val notificationBundler: NotificationBundler? = null,
    private val appContext: Context? = null
) {
    private val supabase = SupabaseProvider.client
    private val familyApi = FamilyApiClient()
    private val googleAuthManager = GoogleCalendarAuthManager()
    private val googleApiClient = GoogleCalendarApiClient()
    private val googleSyncEngine = GoogleCalendarSyncEngine(googleApiClient, organizerDao, householdDao, prefs)
    private val recipeAiClient = RecipeAiClient()
    val photoManager: LogbookPhotoManager? = appContext?.let { LogbookPhotoManager(it) }
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CrashLogger.coroutineExceptionHandler("CartVrRepository") { appContext }
    )
    private val syncMutex = Mutex()
    private val pendingPushRequested = java.util.concurrent.atomic.AtomicBoolean(false)
    private val googleSyncMutex = Mutex()
    private val realtimeMutex = Mutex()
    @OptIn(ExperimentalCoroutinesApi::class)
    private val realtimeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val random = SecureRandom()
    private val profileNameCache = ConcurrentHashMap<String, String>()

    @Volatile
    private var activeOpenListId: String? = null

    @Volatile
    private var isAppInForeground: Boolean = false

    private var realtimeChannel: RealtimeChannel? = null
    private var realtimeJob: Job? = null

    private val _syncState = MutableStateFlow(
        if (networkMonitor.isOnline.value) SyncState.SYNCED else SyncState.OFFLINE
    )
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val sessionStatus: Flow<SessionStatus> = supabase.auth.sessionStatus
    val userRole: Flow<String> = prefs.userRole
    val isAdmin: Flow<Boolean> = prefs.isAdmin
    val isKid: Flow<Boolean> = prefs.isKid
    val displayName: Flow<String?> = prefs.displayName

    val lists: Flow<List<ShoppingListEntity>> = dao.observeActiveLists()
    val listMembers: Flow<List<ListMemberEntity>> = dao.observeAllListMembers()
    val categories: Flow<List<CategoryEntity>> = dao.observeActiveCategories()
    val allShoppingItems: Flow<List<ShoppingItemEntity>> = dao.observeAllActiveShoppingItems()
    val regularItems: Flow<List<RegularItemEntity>> = dao.observeActiveRegularItems()
    val itemHistory: Flow<List<ItemHistoryEntity>> = dao.observeItemHistory()

    val householdProfiles: Flow<List<HouseholdProfileEntity>> = organizerDao.observeHouseholdProfiles()
    val taskLists: Flow<List<TaskListEntity>> = organizerDao.observeActiveTaskLists()
    val tasks: Flow<List<TaskEntity>> = organizerDao.observeActiveTasks()
    val taskSubtasks: Flow<List<TaskSubtaskEntity>> = organizerDao.observeActiveSubtasks()
    val calendarEvents: Flow<List<CalendarEventEntity>> = organizerDao.observeActiveCalendarEvents()
    val productBarcodes: Flow<List<ProductBarcodeEntity>> = storeDao.observeAllActiveProductBarcodes()
    val loyaltyCards: Flow<List<LoyaltyCardEntity>> = storeDao.observeAllActiveLoyaltyCards()
    val itemPriceMemory: Flow<List<ItemPriceMemoryEntity>> = kitchenDao.observeAllPriceMemory()
    val groceryTrips: Flow<List<GroceryTripEntity>> = kitchenDao.observeActiveGroceryTrips()
    val pantryItems: Flow<List<PantryItemEntity>> = kitchenDao.observeActivePantryItems()
    val recipes: Flow<List<RecipeEntity>> = kitchenDao.observeActiveRecipes()
    val recipeIngredients: Flow<List<RecipeIngredientEntity>> = kitchenDao.observeActiveRecipeIngredients()
    val mealPlanEntries: Flow<List<MealPlanEntryEntity>> = kitchenDao.observeActiveMealPlanEntries()
    val reusableChecklists: Flow<List<ReusableChecklistEntity>> = householdDao.observeActiveChecklists()
    val reusableChecklistItems: Flow<List<ReusableChecklistItemEntity>> = householdDao.observeActiveChecklistItems()
    val logbookEntries: Flow<List<LogbookEntryEntity>> = householdDao.observeActiveLogbookEntries()
    val pinboardNotes: Flow<List<PinboardNoteEntity>> = householdDao.observeActivePinboardNotes()
    val monthlyGroceryBudget: Flow<Double?> = prefs.monthlyGroceryBudget
    val calendarSyncConfigs: Flow<List<CalendarSyncConfigEntity>> = householdDao.observeCalendarSyncConfigs()
    val googleCalendarAccountEmail: Flow<String?> = prefs.googleCalendarAccountEmail
    val googleCalendarLastSyncedAt: Flow<String?> = prefs.googleCalendarLastSyncedAt
    val googleCalendarLastError: Flow<String?> = prefs.googleCalendarLastError
    val googleCalendarNeedsReauth: Flow<Boolean> = prefs.googleCalendarNeedsReauth
    val googleWritableCalendarIds: StateFlow<Set<String>> = googleSyncEngine.writableCalendarIds

    fun observeListItems(listId: String): Flow<List<ShoppingItemEntity>> =
        dao.observeListShoppingItems(listId)

    init {
        networkMonitor.isOnline
            .onEach { online ->
                if (!online) {
                    _syncState.value = SyncState.OFFLINE
                    scope.launch { closeRealtimeQuietly() }
                } else if (supabase.auth.currentUserOrNull() != null) {
                    scope.launch {
                        syncAll()
                        if (shouldKeepRealtimeOpen()) {
                            ensureRealtimeSubscribed()
                        }
                    }
                }
            }
            .launchIn(scope)
    }

    private fun shouldKeepRealtimeOpen(): Boolean =
        isAppInForeground || LiveSyncService.isRunning.value

    private suspend fun closeRealtimeQuietly() {
        realtimeMutex.withLock {
            closeRealtimeLocked()
        }
    }

    private suspend fun closeRealtimeLocked() {
        withContext(NonCancellable) {
            val prevChannel = realtimeChannel
            realtimeChannel = null
            val prevJob = realtimeJob
            realtimeJob = null
            runCatching { prevJob?.cancelAndJoin() }
            runCatching { prevChannel?.unsubscribe() }
            runCatching {
                if (prevChannel != null) {
                    supabase.realtime.removeChannel(prevChannel)
                }
            }
            runCatching { supabase.realtime.disconnect() }
        }
    }

    fun setActiveOpenListId(listId: String?) {
        activeOpenListId = listId
    }

    fun setAppForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
        if (inForeground) {
            if (networkMonitor.refresh() && currentUserId() != null) {
                scope.launch { ensureRealtimeSubscribed() }
            }
        } else if (!LiveSyncService.isRunning.value) {
            scope.launch { closeRealtimeQuietly() }
        }
    }

    private fun rescheduleRemindersAsync() {
        val ctx = appContext ?: return
        scope.launch {
            ReminderScheduler.rescheduleAll(ctx, organizerDao, prefs)
        }
    }

    private fun refreshWidgetsAsync() {
        appContext?.let { WidgetUpdater.refreshAll(it) }
    }

    suspend fun rescheduleReminders() {
        val ctx = appContext ?: return
        ReminderScheduler.rescheduleAll(ctx, organizerDao, prefs)
    }

    suspend fun cancelAllReminders() {
        val ctx = appContext ?: return
        ReminderScheduler.cancelAll(ctx, prefs)
    }

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    fun currentUserEmail(): String? = supabase.auth.currentUserOrNull()?.email

    fun currentUserDisplayName(): String {
        val uid = currentUserId()
        return when (uid) {
            "862590df-507f-4c03-9417-f3703b8327c2" -> "Henry"
            "fc1b039d-1b1a-4dce-bbc4-a4f8dd5a94d2" -> "Jolene"
            else -> currentUserEmail()?.substringBefore("@")
                ?.replaceFirstChar { it.uppercase() } ?: "Family"
        }
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        supabase.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        currentUserId()?.let { prefs.setUserId(it) }
        syncAll()
        ensureRealtimeSubscribed()
        refreshWidgetsAsync()
    }

    suspend fun signOut() {
        runCatching {
            realtimeJob?.cancel()
            realtimeChannel?.unsubscribe()
            realtimeChannel = null
            supabase.auth.signOut()
        }
        dao.clearShoppingItems()
        dao.clearRegularItems()
        dao.clearItemHistory()
        dao.clearListMembers()
        dao.clearShoppingLists()
        dao.clearCategories()
        organizerDao.clearAll()
        storeDao.clearProductBarcodes()
        storeDao.clearLoyaltyCards()
        kitchenDao.clearAll()
        householdDao.clearAll()
        photoManager?.clearAllCachedPhotos()
        prefs.clearSessionData()
        refreshWidgetsAsync()
    }

    private fun schedulePushPending() {
        pendingPushRequested.set(true)
        if (syncMutex.isLocked) return
        scope.launch {
            if (!networkMonitor.refresh()) {
                _syncState.value = SyncState.OFFLINE
                return@launch
            }
            val userId = currentUserId() ?: return@launch
            syncMutex.withLock {
                _syncState.value = SyncState.SYNCING
                _lastSyncError.value = null
                try {
                    var pushError: Throwable? = null
                    withTimeout(30_000L) {
                        while (pendingPushRequested.getAndSet(false)) {
                            val err = pushPendingChanges(userId)
                            if (err != null && pushError == null) {
                                pushError = err
                            }
                        }
                    }
                    if (pushError != null) {
                        throw pushError!!
                    }
                    networkMonitor.markOnline()
                    _syncState.value = SyncState.SYNCED
                    refreshWidgetsAsync()
                } catch (t: TimeoutCancellationException) {
                    CrashLogger.recordNonFatal(appContext, "SyncPush:Timeout", t)
                    _lastSyncError.value = "Sync timed out. Tap to retry."
                    _syncState.value = if (!networkMonitor.refresh()) {
                        SyncState.OFFLINE
                    } else {
                        SyncState.ERROR
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    CrashLogger.recordNonFatal(appContext, "SyncPush", err)
                    _lastSyncError.value = err.localizedMessage ?: err.javaClass.simpleName ?: "Unknown sync error"
                    _syncState.value = if (!networkMonitor.refresh() || err is java.io.IOException) {
                        SyncState.OFFLINE
                    } else {
                        SyncState.ERROR
                    }
                } finally {
                    if (_syncState.value == SyncState.SYNCING) {
                        _syncState.value = if (networkMonitor.refresh()) SyncState.SYNCED else SyncState.OFFLINE
                    }
                }
            }
        }
    }

    suspend fun syncAll(force: Boolean = false) {
        val online = networkMonitor.refresh()
        if (!force && !online) {
            _syncState.value = SyncState.OFFLINE
            return
        }
        val userId = currentUserId() ?: return
        if (!force && syncMutex.isLocked) {
            pendingPushRequested.set(true)
            return
        }

        syncMutex.withLock {
            _syncState.value = SyncState.SYNCING
            _lastSyncError.value = null
            try {
                withTimeout(45_000L) {
                    pendingPushRequested.set(false)
                    val householdId = resolveHouseholdId(userId)
                    var pushError = pushPendingChanges(userId)
                    pullRemoteData(userId, householdId)
                    while (pendingPushRequested.getAndSet(false)) {
                        val followUpError = pushPendingChanges(userId)
                        if (pushError == null) pushError = followUpError
                    }
                    if (pushError != null) {
                        throw pushError
                    }
                }
                prefs.setLastSyncedAt(Instant.now().toString())
                networkMonitor.markOnline()
                _syncState.value = SyncState.SYNCED
                if (shouldKeepRealtimeOpen()) {
                    scope.launch { ensureRealtimeSubscribed() }
                }
                refreshWidgetsAsync()
            } catch (t: TimeoutCancellationException) {
                CrashLogger.recordNonFatal(appContext, "SyncAll:Timeout", t)
                _lastSyncError.value = "Sync timed out. Tap to retry."
                _syncState.value = if (!networkMonitor.refresh()) {
                    SyncState.OFFLINE
                } else {
                    SyncState.ERROR
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                CrashLogger.recordNonFatal(appContext, "SyncAll", err)
                _lastSyncError.value = err.localizedMessage ?: err.javaClass.simpleName ?: "Unknown sync error"
                _syncState.value = if (!networkMonitor.refresh() || err is java.io.IOException) {
                    SyncState.OFFLINE
                } else {
                    SyncState.ERROR
                }
            } finally {
                if (_syncState.value == SyncState.SYNCING) {
                    _syncState.value = if (networkMonitor.refresh()) SyncState.SYNCED else SyncState.OFFLINE
                }
            }
        }
    }

    private suspend fun resolveHouseholdId(userId: String): String? {
        prefs.setUserId(userId)
        val members = runCatching {
            supabase.postgrest["household_members"]
                .select(columns = Columns.raw("household_id, user_id, role, households(id, name)")) {
                    filter { eq("user_id", userId) }
                }
                .decodeList<HouseholdMemberDto>()
        }.getOrNull()

        val first = members?.firstOrNull()
        if (first != null) {
            prefs.setHousehold(
                id = first.householdId,
                name = first.households?.name ?: "Janse van Rensburg"
            )
            if (first.role == "kid") {
                prefs.setMonthlyGroceryBudget(null)
            } else {
                runCatching {
                    val budgetDto = supabase.postgrest["households"]
                        .select(columns = Columns.raw("id, name, monthly_grocery_budget")) {
                            filter { eq("id", first.householdId) }
                        }
                        .decodeList<HouseholdBudgetDto>()
                        .firstOrNull()
                    if (budgetDto != null) {
                        prefs.setMonthlyGroceryBudget(budgetDto.monthlyGroceryBudget)
                    }
                }
            }
            val profile = runCatching {
                supabase.postgrest["profiles"]
                    .select { filter { eq("user_id", userId) } }
                    .decodeList<ProfileDto>()
                    .firstOrNull()
            }.getOrNull()
            val resolvedName = profile?.displayName ?: currentUserDisplayName()
            prefs.setUserProfile(displayName = resolvedName, role = first.role)
            return first.householdId
        }

        return prefs.householdId.first()
    }

    private suspend fun pushPendingChanges(userId: String): Throwable? {
        var firstError: Throwable? = null
        suspend fun pushStep(table: String, block: suspend () -> Unit) {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CrashLogger.recordNonFatal(appContext, "SyncPush:$table", t)
                if (firstError == null) {
                    firstError = t
                }
            }
        }

        pushStep("shopping_lists") {
            val pendingLists = dao.getPendingLists()
            if (pendingLists.isNotEmpty()) {
                supabase.postgrest["shopping_lists"].upsert(pendingLists.map { it.toDto() })
                pendingLists.forEach { list ->
                    if (!list.isShared && list.ownerId == userId) {
                        runCatching {
                            supabase.postgrest["list_members"].delete {
                                filter {
                                    eq("list_id", list.id)
                                    neq("user_id", list.ownerId)
                                }
                            }
                        }
                    } else if (list.deletedAt == null) {
                        runCatching {
                            supabase.postgrest["list_members"].upsert(
                                ListMemberDto(
                                    listId = list.id,
                                    userId = list.ownerId,
                                    role = "owner",
                                    joinedAt = list.createdAt
                                )
                            )
                        }
                    }
                }
                dao.upsertLists(pendingLists.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("categories") {
            val pendingCategories = dao.getPendingCategories()
            if (pendingCategories.isNotEmpty()) {
                supabase.postgrest["categories"].upsert(pendingCategories.map { it.toDto() })
                dao.upsertCategories(pendingCategories.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("shopping_items") {
            val pendingItems = dao.getPendingShoppingItems()
            if (pendingItems.isNotEmpty()) {
                val batchResult = runCatching {
                    supabase.postgrest["shopping_items"].upsert(pendingItems.map { it.toDto() })
                }
                if (batchResult.isSuccess) {
                    val unchanged = pendingItems.mapNotNull { pushed ->
                        val latest = dao.getShoppingItemById(pushed.id)
                        if (latest != null && latest.updatedAt == pushed.updatedAt) {
                            latest.copy(syncStatus = SyncStatus.SYNCED)
                        } else null
                    }
                    if (unchanged.isNotEmpty()) dao.upsertShoppingItems(unchanged)
                } else {
                    pendingItems.forEach { item ->
                        val singleResult = runCatching {
                            supabase.postgrest["shopping_items"].upsert(item.toDto())
                        }
                        if (singleResult.isSuccess) {
                            val latest = dao.getShoppingItemById(item.id)
                            if (latest != null && latest.updatedAt == item.updatedAt) {
                                dao.upsertShoppingItem(latest.copy(syncStatus = SyncStatus.SYNCED))
                            }
                        } else if (item.deletedAt == null) {
                            // Offline duplicate conflict: merge onto existing active remote row
                            val remoteListItems = runCatching {
                                supabase.postgrest["shopping_items"]
                                    .select { filter { eq("list_id", item.listId) } }
                                    .decodeList<ShoppingItemDto>()
                            }.getOrNull().orEmpty()
                            val match = remoteListItems.firstOrNull {
                                it.deletedAt == null && normalizedKey(it.name) == normalizedKey(item.name)
                            }
                            if (match != null) {
                                val merged = match.copy(
                                    quantity = item.quantity ?: match.quantity,
                                    note = item.note ?: match.note,
                                    isChecked = false,
                                    updatedBy = userId,
                                    updatedAt = Instant.now().toString()
                                )
                                runCatching {
                                    supabase.postgrest["shopping_items"].upsert(merged)
                                }
                                dao.hardDeleteShoppingItem(item.id)
                            }
                        }
                    }
                }
            }
        }

        pushStep("regular_items") {
            val pendingRegulars = dao.getPendingRegularItems()
            if (pendingRegulars.isNotEmpty()) {
                val batchResult = runCatching {
                    supabase.postgrest["regular_items"].upsert(pendingRegulars.map { it.toDto() })
                }
                if (batchResult.isSuccess) {
                    dao.upsertRegularItems(pendingRegulars.map { it.copy(syncStatus = SyncStatus.SYNCED) })
                } else {
                    pendingRegulars.forEach { reg ->
                        val singleResult = runCatching {
                            supabase.postgrest["regular_items"].upsert(reg.toDto())
                        }
                        if (singleResult.isSuccess) {
                            dao.upsertRegularItem(reg.copy(syncStatus = SyncStatus.SYNCED))
                        } else if (reg.deletedAt == null) {
                            // Redundant offline regular; drop local duplicate so pull adopts canonical remote row
                            dao.hardDeleteRegularItem(reg.id)
                        }
                    }
                }
            }
        }

        pushStep("item_history") {
            val pendingHistory = dao.getPendingItemHistory()
            if (pendingHistory.isNotEmpty()) {
                supabase.postgrest["item_history"].upsert(pendingHistory.map { it.toDto() }) {
                    onConflict = "user_id,normalized_name"
                }
                dao.upsertItemHistory(pendingHistory.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("task_lists") {
            val pendingTaskLists = organizerDao.getPendingTaskLists()
            if (pendingTaskLists.isNotEmpty()) {
                supabase.postgrest["task_lists"].upsert(pendingTaskLists.map { it.toDto() })
                organizerDao.upsertTaskLists(pendingTaskLists.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("tasks") {
            val pendingTasks = organizerDao.getPendingTasks()
            if (pendingTasks.isNotEmpty()) {
                val batchResult = runCatching {
                    supabase.postgrest["tasks"].upsert(pendingTasks.map { it.toDto() })
                }
                if (batchResult.isSuccess) {
                    val unchanged = pendingTasks.mapNotNull { pushed ->
                        val latest = organizerDao.getTaskById(pushed.id)
                        if (latest != null && latest.updatedAt == pushed.updatedAt) {
                            latest.copy(syncStatus = SyncStatus.SYNCED)
                        } else null
                    }
                    if (unchanged.isNotEmpty()) organizerDao.upsertTasks(unchanged)
                } else {
                    pendingTasks.forEach { task ->
                        val singleResult = runCatching {
                            supabase.postgrest["tasks"].upsert(task.toDto())
                        }
                        if (singleResult.isSuccess) {
                            val latest = organizerDao.getTaskById(task.id)
                            if (latest != null && latest.updatedAt == task.updatedAt) {
                                organizerDao.upsertTask(latest.copy(syncStatus = SyncStatus.SYNCED))
                            }
                        } else if (task.recurrenceSourceId != null && task.deletedAt == null) {
                            // Duplicate recurring next occurrence created offline; let canonical remote row win
                            organizerDao.hardDeleteTask(task.id)
                        }
                    }
                }
            }
        }

        pushStep("task_subtasks") {
            val pendingSubtasks = organizerDao.getPendingSubtasks()
            if (pendingSubtasks.isNotEmpty()) {
                supabase.postgrest["task_subtasks"].upsert(pendingSubtasks.map { it.toDto() })
                val latestById = organizerDao.getPendingSubtasks().associateBy { it.id }
                val unchanged = pendingSubtasks.mapNotNull { pushed ->
                    val latest = latestById[pushed.id]
                    if (latest != null && latest.updatedAt == pushed.updatedAt) {
                        latest.copy(syncStatus = SyncStatus.SYNCED)
                    } else null
                }
                if (unchanged.isNotEmpty()) organizerDao.upsertSubtasks(unchanged)
            }
        }

        pushStep("calendar_events") {
            val pendingEvents = organizerDao.getPendingCalendarEvents()
            if (pendingEvents.isNotEmpty()) {
                val batchResult = runCatching {
                    supabase.postgrest["calendar_events"].upsert(pendingEvents.map { it.toDto() })
                }
                if (batchResult.isSuccess) {
                    organizerDao.upsertCalendarEvents(pendingEvents.map { it.copy(syncStatus = SyncStatus.SYNCED) })
                } else {
                    pendingEvents.forEach { ev ->
                        val singleResult = runCatching {
                            supabase.postgrest["calendar_events"].upsert(ev.toDto())
                        }
                        if (singleResult.isSuccess) {
                            organizerDao.upsertCalendarEvent(ev.copy(syncStatus = SyncStatus.SYNCED))
                        } else if (ev.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE && ev.deletedAt == null) {
                            // Duplicate external event created concurrently; let canonical Supabase row win
                            organizerDao.hardDeleteCalendarEvent(ev.id)
                        }
                    }
                }
            }
        }

        pushStep("product_barcodes") {
            val pendingBarcodes = storeDao.getPendingProductBarcodes()
            if (pendingBarcodes.isNotEmpty()) {
                supabase.postgrest["product_barcodes"].upsert(pendingBarcodes.map { it.toDto() }) {
                    onConflict = "household_id,barcode"
                }
                storeDao.upsertProductBarcodes(pendingBarcodes.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("loyalty_cards") {
            val pendingCards = storeDao.getPendingLoyaltyCards()
            if (pendingCards.isNotEmpty()) {
                supabase.postgrest["loyalty_cards"].upsert(pendingCards.map { it.toDto() })
                storeDao.upsertLoyaltyCards(pendingCards.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("item_price_memory") {
            val pendingPrices = kitchenDao.getPendingPriceMemory()
            if (pendingPrices.isNotEmpty()) {
                supabase.postgrest["item_price_memory"].upsert(pendingPrices.map { it.toDto() }) {
                    onConflict = "household_id,normalized_name,list_key"
                }
                kitchenDao.upsertPriceMemories(pendingPrices.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("grocery_trips") {
            val pendingTrips = kitchenDao.getPendingGroceryTrips()
            if (pendingTrips.isNotEmpty()) {
                supabase.postgrest["grocery_trips"].upsert(pendingTrips.map { it.toDto() })
                kitchenDao.upsertGroceryTrips(pendingTrips.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("pantry_items") {
            val pendingPantry = kitchenDao.getPendingPantryItems()
            if (pendingPantry.isNotEmpty()) {
                supabase.postgrest["pantry_items"].upsert(pendingPantry.map { it.toDto() })
                kitchenDao.upsertPantryItems(pendingPantry.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("recipes") {
            val pendingRecipes = kitchenDao.getPendingRecipes()
            if (pendingRecipes.isNotEmpty()) {
                supabase.postgrest["recipes"].upsert(pendingRecipes.map { it.toDto() })
                kitchenDao.upsertRecipes(pendingRecipes.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("recipe_ingredients") {
            val pendingRecipeIngredients = kitchenDao.getPendingRecipeIngredients()
            if (pendingRecipeIngredients.isNotEmpty()) {
                supabase.postgrest["recipe_ingredients"].upsert(pendingRecipeIngredients.map { it.toDto() })
                kitchenDao.upsertRecipeIngredients(pendingRecipeIngredients.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("meal_plan_entries") {
            val pendingMealPlans = kitchenDao.getPendingMealPlanEntries()
            if (pendingMealPlans.isNotEmpty()) {
                supabase.postgrest["meal_plan_entries"].upsert(pendingMealPlans.map { it.toDto() })
                kitchenDao.upsertMealPlanEntries(pendingMealPlans.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("reusable_checklists") {
            val pendingChecklists = householdDao.getPendingChecklists()
            if (pendingChecklists.isNotEmpty()) {
                supabase.postgrest["reusable_checklists"].upsert(pendingChecklists.map { it.toDto() })
                householdDao.upsertChecklists(pendingChecklists.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        pushStep("reusable_checklist_items") {
            val pendingChecklistItems = householdDao.getPendingChecklistItems()
            if (pendingChecklistItems.isNotEmpty()) {
                supabase.postgrest["reusable_checklist_items"].upsert(pendingChecklistItems.map { it.toDto() })
                val unchanged = pendingChecklistItems.mapNotNull { pushed ->
                    val latest = householdDao.getChecklistItemById(pushed.id)
                    if (latest != null && latest.updatedAt == pushed.updatedAt) {
                        latest.copy(syncStatus = SyncStatus.SYNCED)
                    } else null
                }
                if (unchanged.isNotEmpty()) householdDao.upsertChecklistItems(unchanged)
            }
        }

        pushStep("logbook_entries") {
            val pendingLogbook = householdDao.getPendingLogbookEntries()
            for (entry in pendingLogbook) {
                var photoUploadOk = true
                if (entry.photoPendingUpload && !entry.photoPath.isNullOrBlank() && entry.deletedAt == null) {
                    photoUploadOk = photoManager?.uploadPhoto(entry.photoPath, entry.id)?.isSuccess == true
                }
                if (!photoUploadOk) {
                    continue
                }

                if (entry.deletedAt != null && !entry.photoPath.isNullOrBlank()) {
                    photoManager?.deleteRemotePhoto(entry.photoPath)
                }
                if (!entry.previousRemotePhotoPath.isNullOrBlank() && entry.previousRemotePhotoPath != entry.photoPath) {
                    photoManager?.deleteRemotePhoto(entry.previousRemotePhotoPath)
                }

                supabase.postgrest["logbook_entries"].upsert(entry.toDto())
                householdDao.upsertLogbookEntry(
                    entry.copy(
                        photoPendingUpload = false,
                        previousRemotePhotoPath = null,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
            }
        }

        pushStep("pinboard_notes") {
            val pendingPinboard = householdDao.getPendingPinboardNotes()
            if (pendingPinboard.isNotEmpty()) {
                supabase.postgrest["pinboard_notes"].upsert(pendingPinboard.map { it.toDto() })
                householdDao.upsertPinboardNotes(pendingPinboard.map { it.copy(syncStatus = SyncStatus.SYNCED) })
            }
        }

        return firstError
    }

    private suspend fun pullRemoteData(userId: String, householdId: String?) {
        val remoteLists = supabase.postgrest["shopping_lists"]
            .select()
            .decodeList<ShoppingListDto>()

        val remoteListEntities = remoteLists.map { it.toEntity() }
        val activeRemoteIds = remoteListEntities.map { it.id }
        val pendingListIds = dao.getPendingLists().mapTo(HashSet()) { it.id }
        val listsToUpsert = remoteListEntities.filterNot { it.id in pendingListIds }
        if (activeRemoteIds.isEmpty()) {
            dao.pruneAllSyncedLists()
        } else {
            dao.pruneSyncedListsNotIn(activeRemoteIds)
            if (listsToUpsert.isNotEmpty()) dao.upsertLists(listsToUpsert)
        }

        val remoteMembers = supabase.postgrest["list_members"]
            .select()
            .decodeList<ListMemberDto>()
        dao.replaceListMembers(remoteMembers.map { it.toEntity() })

        if (!householdId.isNullOrBlank()) {
            val remoteCategories = supabase.postgrest["categories"]
                .select { filter { eq("household_id", householdId) } }
                .decodeList<CategoryDto>()
            val pendingCatIds = dao.getPendingCategories().mapTo(HashSet()) { it.id }
            val catsToUpsert = remoteCategories.map { it.toEntity() }.filterNot { it.id in pendingCatIds }
            if (catsToUpsert.isNotEmpty()) dao.upsertCategories(catsToUpsert)

            val remoteRegulars = supabase.postgrest["regular_items"]
                .select { filter { eq("household_id", householdId) } }
                .decodeList<RegularItemDto>()
            val pendingRegIds = dao.getPendingRegularItems().mapTo(HashSet()) { it.id }
            val regsToUpsert = remoteRegulars.map { it.toEntity() }.filterNot { it.id in pendingRegIds }
            if (regsToUpsert.isNotEmpty()) dao.upsertRegularItems(regsToUpsert)

            runCatching {
                val remoteProfiles = supabase.postgrest["profiles"]
                    .select()
                    .decodeList<ProfileDto>()
                remoteProfiles.forEach { profile ->
                    if (profile.displayName.isNotBlank()) {
                        profileNameCache[profile.userId] = profile.displayName.trim()
                    }
                }
                organizerDao.upsertProfiles(remoteProfiles.map { it.toEntity() })
            }
        }

        val remoteItems = supabase.postgrest["shopping_items"]
            .select()
            .decodeList<ShoppingItemDto>()
            .mapNotNull { it.toEntity() }
        val pendingItemIds = dao.getPendingShoppingItems().mapTo(HashSet()) { it.id }
        val itemsToUpsert = remoteItems.filterNot { it.id in pendingItemIds }
        if (itemsToUpsert.isNotEmpty()) dao.upsertShoppingItems(itemsToUpsert)
        dao.pruneOrphanedSyncedItems()

        val remoteHistory = supabase.postgrest["item_history"]
            .select { filter { eq("user_id", userId) } }
            .decodeList<ItemHistoryDto>()
        val pendingHistoryIds = dao.getPendingItemHistory().mapTo(HashSet()) { it.id }
        val historyToUpsert = remoteHistory.map { it.toEntity() }.filterNot { it.id in pendingHistoryIds }
        if (historyToUpsert.isNotEmpty()) dao.upsertItemHistory(historyToUpsert)

        val remoteTaskLists = supabase.postgrest["task_lists"]
            .select()
            .decodeList<TaskListDto>()
            .map { it.toEntity() }
        val activeTaskListIds = remoteTaskLists.map { it.id }
        val pendingTaskListIds = organizerDao.getPendingTaskLists().mapTo(HashSet()) { it.id }
        val taskListsToUpsert = remoteTaskLists.filterNot { it.id in pendingTaskListIds }
        if (activeTaskListIds.isEmpty()) {
            organizerDao.pruneAllSyncedTaskLists()
        } else {
            organizerDao.pruneSyncedTaskListsNotIn(activeTaskListIds)
            if (taskListsToUpsert.isNotEmpty()) organizerDao.upsertTaskLists(taskListsToUpsert)
        }

        val remoteTasks = supabase.postgrest["tasks"]
            .select()
            .decodeList<TaskDto>()
            .map { it.toEntity() }
        val activeTaskIds = remoteTasks.map { it.id }
        val pendingTaskIds = organizerDao.getPendingTasks().mapTo(HashSet()) { it.id }
        val tasksToUpsert = remoteTasks.filterNot { it.id in pendingTaskIds }
        if (activeTaskIds.isEmpty()) {
            organizerDao.pruneAllSyncedTasks()
        } else {
            organizerDao.pruneSyncedTasksNotIn(activeTaskIds)
            if (tasksToUpsert.isNotEmpty()) organizerDao.upsertTasks(tasksToUpsert)
        }

        val remoteSubtasks = supabase.postgrest["task_subtasks"]
            .select()
            .decodeList<TaskSubtaskDto>()
            .map { it.toEntity() }
        val activeSubtaskIds = remoteSubtasks.map { it.id }
        val pendingSubtaskIds = organizerDao.getPendingSubtasks().mapTo(HashSet()) { it.id }
        val subtasksToUpsert = remoteSubtasks.filterNot { it.id in pendingSubtaskIds }
        if (activeSubtaskIds.isEmpty()) {
            organizerDao.pruneAllSyncedSubtasks()
        } else {
            organizerDao.pruneSyncedSubtasksNotIn(activeSubtaskIds)
            if (subtasksToUpsert.isNotEmpty()) organizerDao.upsertSubtasks(subtasksToUpsert)
        }

        val remoteEvents = supabase.postgrest["calendar_events"]
            .select()
            .decodeList<CalendarEventDto>()
            .map { it.toEntity() }
        val activeEventIds = remoteEvents.map { it.id }
        val pendingEventIds = organizerDao.getPendingCalendarEvents().mapTo(HashSet()) { it.id }
        val eventsToUpsert = remoteEvents.filterNot { it.id in pendingEventIds }
        if (activeEventIds.isEmpty()) {
            organizerDao.pruneAllSyncedCalendarEvents()
        } else {
            organizerDao.pruneSyncedCalendarEventsNotIn(activeEventIds)
            if (eventsToUpsert.isNotEmpty()) organizerDao.upsertCalendarEvents(eventsToUpsert)
        }

        if (!householdId.isNullOrBlank()) {
            val remoteBarcodes = supabase.postgrest["product_barcodes"]
                .select()
                .decodeList<ProductBarcodeDto>()
                .map { it.toEntity() }
            val activeBarcodeIds = remoteBarcodes.map { it.id }
            val pendingBarcodeIds = storeDao.getPendingProductBarcodes().mapTo(HashSet()) { it.id }
            val barcodesToUpsert = remoteBarcodes.filterNot { it.id in pendingBarcodeIds }
            if (activeBarcodeIds.isEmpty()) {
                storeDao.pruneAllSyncedProductBarcodes()
            } else {
                storeDao.pruneSyncedProductBarcodesNotIn(activeBarcodeIds)
                if (barcodesToUpsert.isNotEmpty()) storeDao.upsertProductBarcodes(barcodesToUpsert)
            }
        }

        val remoteCards = supabase.postgrest["loyalty_cards"]
            .select()
            .decodeList<LoyaltyCardDto>()
            .map { it.toEntity() }
        val activeCardIds = remoteCards.map { it.id }
        val pendingCardIds = storeDao.getPendingLoyaltyCards().mapTo(HashSet()) { it.id }
        val cardsToUpsert = remoteCards.filterNot { it.id in pendingCardIds }
        if (activeCardIds.isEmpty()) {
            storeDao.pruneAllSyncedLoyaltyCards()
        } else {
            storeDao.pruneSyncedLoyaltyCardsNotIn(activeCardIds)
            if (cardsToUpsert.isNotEmpty()) storeDao.upsertLoyaltyCards(cardsToUpsert)
        }

        if (!householdId.isNullOrBlank()) {
            val remotePrices = supabase.postgrest["item_price_memory"]
                .select()
                .decodeList<ItemPriceMemoryDto>()
                .map { it.toEntity() }
            val activePriceIds = remotePrices.map { it.id }
            val pendingPriceIds = kitchenDao.getPendingPriceMemory().mapTo(HashSet()) { it.id }
            val pricesToUpsert = remotePrices.filterNot { it.id in pendingPriceIds }
            if (activePriceIds.isEmpty()) {
                kitchenDao.pruneAllSyncedPriceMemory()
            } else {
                kitchenDao.pruneSyncedPriceMemoryNotIn(activePriceIds)
                if (pricesToUpsert.isNotEmpty()) kitchenDao.upsertPriceMemories(pricesToUpsert)
            }
        }

        val remoteTrips = supabase.postgrest["grocery_trips"]
            .select()
            .decodeList<GroceryTripDto>()
            .map { it.toEntity() }
        val activeTripIds = remoteTrips.map { it.id }
        val pendingTripIds = kitchenDao.getPendingGroceryTrips().mapTo(HashSet()) { it.id }
        val tripsToUpsert = remoteTrips.filterNot { it.id in pendingTripIds }
        if (activeTripIds.isEmpty()) {
            kitchenDao.pruneAllSyncedGroceryTrips()
        } else {
            kitchenDao.pruneSyncedGroceryTripsNotIn(activeTripIds)
            if (tripsToUpsert.isNotEmpty()) kitchenDao.upsertGroceryTrips(tripsToUpsert)
        }

        val remotePantry = supabase.postgrest["pantry_items"]
            .select()
            .decodeList<PantryItemDto>()
            .map { it.toEntity() }
        val activePantryIds = remotePantry.map { it.id }
        val pendingPantryIds = kitchenDao.getPendingPantryItems().mapTo(HashSet()) { it.id }
        val pantryToUpsert = remotePantry.filterNot { it.id in pendingPantryIds }
        if (activePantryIds.isEmpty()) {
            kitchenDao.pruneAllSyncedPantryItems()
        } else {
            kitchenDao.pruneSyncedPantryItemsNotIn(activePantryIds)
            if (pantryToUpsert.isNotEmpty()) kitchenDao.upsertPantryItems(pantryToUpsert)
        }

        val remoteRecipes = supabase.postgrest["recipes"]
            .select()
            .decodeList<RecipeDto>()
            .map { it.toEntity() }
        val activeRecipeIds = remoteRecipes.map { it.id }
        val pendingRecipeIds = kitchenDao.getPendingRecipes().mapTo(HashSet()) { it.id }
        val recipesToUpsert = remoteRecipes.filterNot { it.id in pendingRecipeIds }
        if (activeRecipeIds.isEmpty()) {
            kitchenDao.pruneAllSyncedRecipes()
        } else {
            kitchenDao.pruneSyncedRecipesNotIn(activeRecipeIds)
            if (recipesToUpsert.isNotEmpty()) kitchenDao.upsertRecipes(recipesToUpsert)
        }

        val remoteIngredients = supabase.postgrest["recipe_ingredients"]
            .select()
            .decodeList<RecipeIngredientDto>()
            .map { it.toEntity() }
        val activeIngredientIds = remoteIngredients.map { it.id }
        val pendingIngredientIds = kitchenDao.getPendingRecipeIngredients().mapTo(HashSet()) { it.id }
        val ingredientsToUpsert = remoteIngredients.filterNot { it.id in pendingIngredientIds }
        if (activeIngredientIds.isEmpty()) {
            kitchenDao.pruneAllSyncedRecipeIngredients()
        } else {
            kitchenDao.pruneSyncedRecipeIngredientsNotIn(activeIngredientIds)
            if (ingredientsToUpsert.isNotEmpty()) kitchenDao.upsertRecipeIngredients(ingredientsToUpsert)
        }

        val remoteMealPlans = supabase.postgrest["meal_plan_entries"]
            .select()
            .decodeList<MealPlanEntryDto>()
            .map { it.toEntity() }
        val activeMealPlanIds = remoteMealPlans.map { it.id }
        val pendingMealPlanIds = kitchenDao.getPendingMealPlanEntries().mapTo(HashSet()) { it.id }
        val mealPlansToUpsert = remoteMealPlans.filterNot { it.id in pendingMealPlanIds }
        if (activeMealPlanIds.isEmpty()) {
            kitchenDao.pruneAllSyncedMealPlanEntries()
        } else {
            kitchenDao.pruneSyncedMealPlanEntriesNotIn(activeMealPlanIds)
            if (mealPlansToUpsert.isNotEmpty()) kitchenDao.upsertMealPlanEntries(mealPlansToUpsert)
        }

        val remoteChecklists = supabase.postgrest["reusable_checklists"]
            .select()
            .decodeList<ReusableChecklistDto>()
            .map { it.toEntity() }
        val activeChecklistIds = remoteChecklists.map { it.id }
        val pendingChecklistIds = householdDao.getPendingChecklists().mapTo(HashSet()) { it.id }
        val checklistsToUpsert = remoteChecklists.filterNot { it.id in pendingChecklistIds }
        if (activeChecklistIds.isEmpty()) {
            householdDao.pruneAllSyncedChecklists()
        } else {
            householdDao.pruneSyncedChecklistsNotIn(activeChecklistIds)
            if (checklistsToUpsert.isNotEmpty()) householdDao.upsertChecklists(checklistsToUpsert)
        }

        val remoteChecklistItems = supabase.postgrest["reusable_checklist_items"]
            .select()
            .decodeList<ReusableChecklistItemDto>()
            .map { it.toEntity() }
        val activeChecklistItemIds = remoteChecklistItems.map { it.id }
        val pendingChecklistItemIds = householdDao.getPendingChecklistItems().mapTo(HashSet()) { it.id }
        val checklistItemsToUpsert = remoteChecklistItems.filterNot { it.id in pendingChecklistItemIds }
        if (activeChecklistItemIds.isEmpty()) {
            householdDao.pruneAllSyncedChecklistItems()
        } else {
            householdDao.pruneSyncedChecklistItemsNotIn(activeChecklistItemIds)
            if (checklistItemsToUpsert.isNotEmpty()) householdDao.upsertChecklistItems(checklistItemsToUpsert)
        }

        val isKidAccount = prefs.isKid.first()
        if (isKidAccount) {
            householdDao.clearLogbookEntries()
            householdDao.clearPinboardNotes()
            kitchenDao.clearGroceryTrips()
            storeDao.clearLoyaltyCards()
            photoManager?.clearAllCachedPhotos()
        } else {
            val remoteLogbookDtos = supabase.postgrest["logbook_entries"]
                .select()
                .decodeList<LogbookEntryDto>()
            val pendingLogbookMap = householdDao.getPendingLogbookEntries().associateBy { it.id }
            val existingLogbookMap = householdDao.observeActiveLogbookEntries().first().associateBy { it.id }
            val remoteLogbookEntities = remoteLogbookDtos.mapNotNull { dto ->
                if (dto.id in pendingLogbookMap) {
                    null
                } else {
                    val prev = existingLogbookMap[dto.id]
                    if (prev != null && prev.photoPath != dto.photoPath) {
                        photoManager?.deleteLocalPhoto(dto.id)
                    }
                    dto.toEntity()
                }
            }
            val activeLogbookIds = remoteLogbookDtos.map { it.id }
            if (activeLogbookIds.isEmpty()) {
                householdDao.pruneAllSyncedLogbookEntries()
            } else {
                householdDao.pruneSyncedLogbookEntriesNotIn(activeLogbookIds)
                if (remoteLogbookEntities.isNotEmpty()) {
                    householdDao.upsertLogbookEntries(remoteLogbookEntities)
                }
            }

            val remotePinboard = supabase.postgrest["pinboard_notes"]
                .select()
                .decodeList<PinboardNoteDto>()
                .map { it.toEntity() }
            val activePinboardIds = remotePinboard.map { it.id }
            val pendingPinboardIds = householdDao.getPendingPinboardNotes().mapTo(HashSet()) { it.id }
            val pinboardToUpsert = remotePinboard.filterNot { it.id in pendingPinboardIds }
            if (activePinboardIds.isEmpty()) {
                householdDao.pruneAllSyncedPinboardNotes()
            } else {
                householdDao.pruneSyncedPinboardNotesNotIn(activePinboardIds)
                if (pinboardToUpsert.isNotEmpty()) householdDao.upsertPinboardNotes(pinboardToUpsert)
            }
        }

        rescheduleRemindersAsync()
    }

    private fun CoroutineScope.collectRealtimeSafe(
        tableName: String,
        block: suspend () -> Unit
    ) = launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(appContext, "Realtime:$tableName", t)
        }
    }

    suspend fun ensureRealtimeSubscribed(forceReconnect: Boolean = false) {
        realtimeMutex.withLock {
            if (!shouldKeepRealtimeOpen() && !forceReconnect) return
            if (!networkMonitor.refresh() || currentUserId() == null) return
            if (realtimeChannel != null && !forceReconnect) return

            if (forceReconnect) {
                closeRealtimeLocked()
            }

            val subscribeResult = runCatching {
                val channel = supabase.realtime.channel("cartvr-live")
                realtimeChannel = channel

            val itemChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "shopping_items"
            }
            val listChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "shopping_lists"
            }
            val memberChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "list_members"
            }
            val categoryChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "categories"
            }
            val regularChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "regular_items"
            }
            val taskListChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "task_lists"
            }
            val taskChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "tasks"
            }
            val subtaskChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "task_subtasks"
            }
            val eventChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "calendar_events"
            }
            val productBarcodeChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "product_barcodes"
            }
            val loyaltyCardChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "loyalty_cards"
            }
            val householdChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "households"
            }
            val priceMemoryChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "item_price_memory"
            }
            val groceryTripChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "grocery_trips"
            }
            val pantryItemChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "pantry_items"
            }
            val recipeChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "recipes"
            }
            val recipeIngredientChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "recipe_ingredients"
            }
            val mealPlanChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "meal_plan_entries"
            }
            val checklistChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "reusable_checklists"
            }
            val checklistItemChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "reusable_checklist_items"
            }
            val logbookChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "logbook_entries"
            }
            val pinboardChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "pinboard_notes"
            }

            realtimeJob?.cancel()
            realtimeJob = scope.launch(realtimeDispatcher) {
                collectRealtimeSafe("shopping_items") {
                    itemChanges.collect { action -> handleShoppingItemRealtime(action) }
                }
                collectRealtimeSafe("shopping_lists") {
                    listChanges.collect { action -> handleListRealtime(action) }
                }
                collectRealtimeSafe("list_members") {
                    memberChanges.collect { syncAll() }
                }
                collectRealtimeSafe("categories") {
                    categoryChanges.collect { action -> handleCategoryRealtime(action) }
                }
                collectRealtimeSafe("regular_items") {
                    regularChanges.collect { action -> handleRegularRealtime(action) }
                }
                collectRealtimeSafe("task_lists") {
                    taskListChanges.collect { action -> handleTaskListRealtime(action) }
                }
                collectRealtimeSafe("tasks") {
                    taskChanges.collect { action -> handleTaskRealtime(action) }
                }
                collectRealtimeSafe("task_subtasks") {
                    subtaskChanges.collect { action -> handleSubtaskRealtime(action) }
                }
                collectRealtimeSafe("calendar_events") {
                    eventChanges.collect { action -> handleCalendarEventRealtime(action) }
                }
                collectRealtimeSafe("product_barcodes") {
                    productBarcodeChanges.collect { action -> handleProductBarcodeRealtime(action) }
                }
                collectRealtimeSafe("loyalty_cards") {
                    loyaltyCardChanges.collect { action -> handleLoyaltyCardRealtime(action) }
                }
                collectRealtimeSafe("households") {
                    householdChanges.collect { action -> handleHouseholdRealtime(action) }
                }
                collectRealtimeSafe("item_price_memory") {
                    priceMemoryChanges.collect { action -> handlePriceMemoryRealtime(action) }
                }
                collectRealtimeSafe("grocery_trips") {
                    groceryTripChanges.collect { action -> handleGroceryTripRealtime(action) }
                }
                collectRealtimeSafe("pantry_items") {
                    pantryItemChanges.collect { action -> handlePantryItemRealtime(action) }
                }
                collectRealtimeSafe("recipes") {
                    recipeChanges.collect { action -> handleRecipeRealtime(action) }
                }
                collectRealtimeSafe("recipe_ingredients") {
                    recipeIngredientChanges.collect { action -> handleRecipeIngredientRealtime(action) }
                }
                collectRealtimeSafe("meal_plan_entries") {
                    mealPlanChanges.collect { action -> handleMealPlanRealtime(action) }
                }
                collectRealtimeSafe("reusable_checklists") {
                    checklistChanges.collect { action -> handleChecklistRealtime(action) }
                }
                collectRealtimeSafe("reusable_checklist_items") {
                    checklistItemChanges.collect { action -> handleChecklistItemRealtime(action) }
                }
                collectRealtimeSafe("logbook_entries") {
                    logbookChanges.collect { action -> handleLogbookRealtime(action) }
                }
                collectRealtimeSafe("pinboard_notes") {
                    pinboardChanges.collect { action -> handlePinboardRealtime(action) }
                }
            }

            channel.subscribe()
        }

        if (subscribeResult.isFailure) {
            subscribeResult.exceptionOrNull()?.let { err ->
                if (err !is CancellationException) {
                    CrashLogger.recordNonFatal(appContext, "Realtime.subscribe", err)
                }
            }
            closeRealtimeLocked()
        }
        }
    }

    private suspend fun handleShoppingItemRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert -> {
                val entity = action.decodeRecord<ShoppingItemDto>().toEntity() ?: return
                val previous = dao.getShoppingItemById(entity.id)
                if (previous != null && previous.syncStatus != SyncStatus.SYNCED) return
                dao.upsertShoppingItem(entity)
                maybeEmitRealtimeNotification(previous = previous, current = entity, isInsert = true)
            }
            is PostgresAction.Update -> {
                val entity = action.decodeRecord<ShoppingItemDto>().toEntity() ?: return
                val previous = dao.getShoppingItemById(entity.id)
                if (previous != null && previous.syncStatus != SyncStatus.SYNCED) return
                dao.upsertShoppingItem(entity)
                maybeEmitRealtimeNotification(previous = previous, current = entity, isInsert = false)
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                dao.hardDeleteShoppingItem(id)
            }
            else -> Unit
        }
        refreshWidgetsAsync()
    }

    private suspend fun maybeEmitRealtimeNotification(
        previous: ShoppingItemEntity?,
        current: ShoppingItemEntity,
        isInsert: Boolean
    ) {
        val bundler = notificationBundler ?: return
        if (!prefs.notificationsEnabled.first()) return
        val currentUid = currentUserId() ?: return
        val actorId = current.updatedBy ?: current.addedBy ?: return
        if (actorId == currentUid || current.deletedAt != null) return

        val list = dao.getListById(current.listId) ?: return
        if (!list.isShared || list.deletedAt != null) return

        val notifyOnChecked = prefs.notifyOnChecked.first()
        val kind = when {
            isInsert && !current.isChecked -> ItemChangeKind.ADDED
            !isInsert && !current.isChecked && (previous == null || previous.isChecked) -> ItemChangeKind.ADDED
            current.isChecked && (previous == null || !previous.isChecked) -> {
                if (notifyOnChecked) ItemChangeKind.CHECKED else return
            }
            else -> return
        }

        if (isAppInForeground && activeOpenListId == current.listId) {
            bundler.advanceLastNotifiedAt(current.updatedAt)
            return
        }

        val actorName = resolveActorName(actorId)
        bundler.enqueueRealtimeChange(
            PendingListChange(
                itemId = current.id,
                listId = current.listId,
                listName = list.name,
                itemName = current.name,
                quantity = current.quantity,
                actorName = actorName,
                kind = kind,
                updatedAt = current.updatedAt
            )
        )
    }

    private suspend fun resolveActorName(userId: String): String {
        profileNameCache[userId]?.let { return it }

        val fetched = runCatching {
            supabase.postgrest["profiles"]
                .select { filter { eq("user_id", userId) } }
                .decodeList<ProfileDto>()
                .firstOrNull()
                ?.displayName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()

        if (fetched != null) {
            profileNameCache[userId] = fetched
            return fetched
        }

        return when (userId) {
            "862590df-507f-4c03-9417-f3703b8327c2" -> "Henry"
            "fc1b039d-1b1a-4dce-bbc4-a4f8dd5a94d2" -> "Jolene"
            else -> "Family"
        }
    }

    suspend fun awaitAuthReady(): String? {
        withTimeoutOrNull(8_000L) {
            sessionStatus.first { it !is SessionStatus.Initializing }
        }
        return currentUserId()
    }

    suspend fun pollAndNotifyBackgroundChanges() {
        val bundler = notificationBundler ?: return
        val currentUid = awaitAuthReady() ?: return
        if (!prefs.notificationsEnabled.first()) return

        val sinceIso = prefs.lastNotifiedAt.first()
        if (sinceIso.isNullOrBlank()) {
            syncAll(force = true)
            prefs.setLastNotifiedAt(Instant.now().toString())
            return
        }

        val previousItemsById = dao.observeAllActiveShoppingItems().first().associateBy { it.id }
        val previousTasksById = organizerDao.observeActiveTasks().first().associateBy { it.id }
        val previousEventsById = organizerDao.observeActiveCalendarEvents().first().associateBy { it.id }

        syncAll(force = true)
        if (_syncState.value == SyncState.OFFLINE) return

        val sinceInstant = runCatching { Instant.parse(sinceIso) }.getOrNull() ?: Instant.now()
        val sharedLists = dao.observeActiveLists().first()
            .filter { it.isShared && it.deletedAt == null }
            .associateBy { it.id }

        val notifyOnChecked = prefs.notifyOnChecked.first()
        val allActiveItems = dao.observeAllActiveShoppingItems().first()
        val changes = mutableListOf<PendingListChange>()
        var latestSeenIso: String? = null

        for (item in allActiveItems) {
            val list = sharedLists[item.listId] ?: continue
            val updatedInstant = runCatching { Instant.parse(item.updatedAt) }.getOrNull() ?: continue
            if (!updatedInstant.isAfter(sinceInstant)) continue

            if (latestSeenIso == null || updatedInstant.isAfter(Instant.parse(latestSeenIso))) {
                latestSeenIso = item.updatedAt
            }

            if (isAppInForeground && activeOpenListId == item.listId) continue

            val actorId = item.updatedBy ?: item.addedBy ?: continue
            if (actorId == currentUid) continue

            val prev = previousItemsById[item.id]
            val kind = if (item.isChecked) {
                if (!notifyOnChecked || prev?.isChecked == true) continue
                ItemChangeKind.CHECKED
            } else {
                val createdInstant = runCatching { Instant.parse(item.createdAt) }.getOrNull()
                val isNewlyCreated = createdInstant != null && createdInstant.isAfter(sinceInstant)
                val isNewlyAppeared = prev == null || prev.isChecked
                if (!isNewlyCreated && !isNewlyAppeared) continue
                ItemChangeKind.ADDED
            }

            changes += PendingListChange(
                itemId = item.id,
                listId = item.listId,
                listName = list.name,
                itemName = item.name,
                quantity = item.quantity,
                actorName = resolveActorName(actorId),
                kind = kind,
                updatedAt = item.updatedAt
            )
        }

        if (changes.isNotEmpty()) {
            bundler.postImmediateBatch(changes)
        }

        // Check shared task assignments
        if (prefs.notifyTaskAssignments.first()) {
            val activeTasks = organizerDao.observeActiveTasks().first()
            for (task in activeTasks) {
                val updatedInstant = runCatching { Instant.parse(task.updatedAt) }.getOrNull() ?: continue
                if (!updatedInstant.isAfter(sinceInstant)) continue
                if (latestSeenIso == null || updatedInstant.isAfter(Instant.parse(latestSeenIso))) {
                    latestSeenIso = task.updatedAt
                }
                val prev = previousTasksById[task.id]
                maybeNotifySharedTask(previous = prev, current = task)
            }
        }

        // Check shared calendar events
        if (prefs.notifySharedCalendar.first()) {
            val activeEvents = organizerDao.observeActiveCalendarEvents().first()
            for (event in activeEvents) {
                val updatedInstant = runCatching { Instant.parse(event.updatedAt) }.getOrNull() ?: continue
                if (!updatedInstant.isAfter(sinceInstant)) continue
                if (latestSeenIso == null || updatedInstant.isAfter(Instant.parse(latestSeenIso))) {
                    latestSeenIso = event.updatedAt
                }
                val prev = previousEventsById[event.id]
                maybeNotifySharedCalendarEvent(previous = prev, current = event)
            }
        }

        bundler.advanceLastNotifiedAt(latestSeenIso ?: Instant.now().toString())
    }

    private suspend fun handleListRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<ShoppingListDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<ShoppingListDto>()
                }
                val userId = currentUserId()
                if (!dto.isShared && dto.ownerId != userId) {
                    dao.deleteItemsByListId(dto.id)
                    dao.hardDeleteList(dto.id)
                } else {
                    dao.upsertList(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                dao.deleteItemsByListId(id)
                dao.hardDeleteList(id)
            }
            else -> Unit
        }
        refreshWidgetsAsync()
    }

    private suspend fun handleCategoryRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert -> dao.upsertCategory(action.decodeRecord<CategoryDto>().toEntity())
            is PostgresAction.Update -> dao.upsertCategory(action.decodeRecord<CategoryDto>().toEntity())
            else -> Unit
        }
    }

    private suspend fun handleRegularRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert -> dao.upsertRegularItem(action.decodeRecord<RegularItemDto>().toEntity())
            is PostgresAction.Update -> dao.upsertRegularItem(action.decodeRecord<RegularItemDto>().toEntity())
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                dao.hardDeleteRegularItem(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleTaskListRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<TaskListDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<TaskListDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    organizerDao.deleteSubtasksByListId(dto.id)
                    organizerDao.deleteTasksByListId(dto.id)
                    organizerDao.hardDeleteTaskList(dto.id)
                } else {
                    organizerDao.upsertTaskList(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                organizerDao.deleteSubtasksByListId(id)
                organizerDao.deleteTasksByListId(id)
                organizerDao.hardDeleteTaskList(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleTaskRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<TaskDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<TaskDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    organizerDao.deleteSubtasksByTaskId(dto.id)
                    organizerDao.hardDeleteTask(dto.id)
                } else {
                    val previous = organizerDao.getTaskById(dto.id)
                    if (previous != null && previous.syncStatus != SyncStatus.SYNCED) return
                    val entity = dto.toEntity()
                    organizerDao.upsertTask(entity)
                    maybeNotifySharedTask(previous = previous, current = entity)
                    rescheduleRemindersAsync()
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                organizerDao.deleteSubtasksByTaskId(id)
                organizerDao.hardDeleteTask(id)
                rescheduleRemindersAsync()
            }
            else -> Unit
        }
        refreshWidgetsAsync()
    }

    private suspend fun handleSubtaskRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<TaskSubtaskDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<TaskSubtaskDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    organizerDao.hardDeleteSubtask(dto.id)
                } else {
                    if (organizerDao.getPendingSubtasks().any { it.id == dto.id }) return
                    organizerDao.upsertSubtask(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                organizerDao.hardDeleteSubtask(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleCalendarEventRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<CalendarEventDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<CalendarEventDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    organizerDao.hardDeleteCalendarEvent(dto.id)
                } else {
                    val previous = organizerDao.getCalendarEventById(dto.id)
                    if (previous != null && previous.syncStatus != SyncStatus.SYNCED) return
                    val entity = dto.toEntity()
                    organizerDao.upsertCalendarEvent(entity)
                    maybeNotifySharedCalendarEvent(previous = previous, current = entity)
                    rescheduleRemindersAsync()
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                organizerDao.hardDeleteCalendarEvent(id)
                rescheduleRemindersAsync()
            }
            else -> Unit
        }
        refreshWidgetsAsync()
    }

    private suspend fun handleProductBarcodeRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert -> {
                storeDao.upsertProductBarcode(action.decodeRecord<ProductBarcodeDto>().toEntity())
            }
            is PostgresAction.Update -> {
                storeDao.upsertProductBarcode(action.decodeRecord<ProductBarcodeDto>().toEntity())
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                storeDao.hardDeleteProductBarcode(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleLoyaltyCardRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<LoyaltyCardDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<LoyaltyCardDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    storeDao.hardDeleteLoyaltyCard(dto.id)
                } else {
                    storeDao.upsertLoyaltyCard(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                storeDao.hardDeleteLoyaltyCard(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleHouseholdRealtime(action: PostgresAction) {
        if (action is PostgresAction.Update) {
            val dto = runCatching { action.decodeRecord<HouseholdBudgetDto>() }.getOrNull() ?: return
            if (dto.id == prefs.householdId.first()) {
                prefs.setMonthlyGroceryBudget(dto.monthlyGroceryBudget)
            }
        }
    }

    private suspend fun handlePriceMemoryRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert -> {
                kitchenDao.upsertPriceMemory(action.decodeRecord<ItemPriceMemoryDto>().toEntity())
            }
            is PostgresAction.Update -> {
                kitchenDao.upsertPriceMemory(action.decodeRecord<ItemPriceMemoryDto>().toEntity())
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                kitchenDao.hardDeletePriceMemory(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleGroceryTripRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<GroceryTripDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<GroceryTripDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    kitchenDao.hardDeleteGroceryTrip(dto.id)
                } else {
                    kitchenDao.upsertGroceryTrip(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                kitchenDao.hardDeleteGroceryTrip(id)
            }
            else -> Unit
        }
    }

    private suspend fun handlePantryItemRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<PantryItemDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<PantryItemDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    kitchenDao.hardDeletePantryItem(dto.id)
                } else {
                    kitchenDao.upsertPantryItem(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                kitchenDao.hardDeletePantryItem(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleRecipeRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<RecipeDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<RecipeDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    kitchenDao.deleteIngredientsByRecipeId(dto.id)
                    kitchenDao.hardDeleteRecipe(dto.id)
                } else {
                    kitchenDao.upsertRecipe(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                kitchenDao.deleteIngredientsByRecipeId(id)
                kitchenDao.hardDeleteRecipe(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleRecipeIngredientRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<RecipeIngredientDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<RecipeIngredientDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    kitchenDao.hardDeleteRecipeIngredient(dto.id)
                } else {
                    kitchenDao.upsertRecipeIngredient(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                kitchenDao.hardDeleteRecipeIngredient(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleMealPlanRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<MealPlanEntryDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<MealPlanEntryDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    kitchenDao.hardDeleteMealPlanEntry(dto.id)
                } else {
                    kitchenDao.upsertMealPlanEntry(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                kitchenDao.hardDeleteMealPlanEntry(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleChecklistRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<ReusableChecklistDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<ReusableChecklistDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    householdDao.deleteItemsByChecklistId(dto.id)
                    householdDao.hardDeleteChecklist(dto.id)
                } else {
                    val existing = householdDao.getChecklistById(dto.id)
                    if (existing != null && existing.syncStatus != SyncStatus.SYNCED) return
                    householdDao.upsertChecklist(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                householdDao.deleteItemsByChecklistId(id)
                householdDao.hardDeleteChecklist(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleChecklistItemRealtime(action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<ReusableChecklistItemDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<ReusableChecklistItemDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    householdDao.hardDeleteChecklistItem(dto.id)
                } else {
                    val existing = householdDao.getChecklistItemById(dto.id)
                    if (existing != null && existing.syncStatus != SyncStatus.SYNCED) return
                    householdDao.upsertChecklistItem(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                householdDao.hardDeleteChecklistItem(id)
            }
            else -> Unit
        }
    }

    private suspend fun handleLogbookRealtime(action: PostgresAction) {
        if (prefs.isKid.first()) return
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<LogbookEntryDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<LogbookEntryDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    photoManager?.deleteLocalPhoto(dto.id)
                    householdDao.hardDeleteLogbookEntry(dto.id)
                } else {
                    val existing = householdDao.getLogbookEntryById(dto.id)
                    if (existing?.photoPendingUpload == true) return
                    if (existing != null && existing.photoPath != dto.photoPath) {
                        photoManager?.deleteLocalPhoto(dto.id)
                    }
                    householdDao.upsertLogbookEntry(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                photoManager?.deleteLocalPhoto(id)
                householdDao.hardDeleteLogbookEntry(id)
            }
            else -> Unit
        }
    }

    private suspend fun handlePinboardRealtime(action: PostgresAction) {
        if (prefs.isKid.first()) return
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val dto = if (action is PostgresAction.Insert) {
                    action.decodeRecord<PinboardNoteDto>()
                } else {
                    (action as PostgresAction.Update).decodeRecord<PinboardNoteDto>()
                }
                if (!dto.isShared && dto.ownerId != currentUserId()) {
                    householdDao.hardDeletePinboardNote(dto.id)
                } else {
                    val existing = householdDao.getPinboardNoteById(dto.id)
                    if (existing != null && existing.syncStatus != SyncStatus.SYNCED) return
                    householdDao.upsertPinboardNote(dto.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord["id"]?.toString()?.trim('"') ?: return
                householdDao.hardDeletePinboardNote(id)
            }
            else -> Unit
        }
    }

    private suspend fun maybeNotifySharedTask(previous: TaskEntity?, current: TaskEntity) {
        val ctx = appContext ?: return
        val bundler = notificationBundler ?: return
        if (!prefs.notificationsEnabled.first() || !prefs.notifyTaskAssignments.first()) return
        val currentUid = currentUserId() ?: return
        val actorId = current.updatedBy ?: current.ownerId
        if (!current.isShared || current.deletedAt != null || current.status == "done") return
        if (actorId == currentUid) return
        if (current.assignedTo != currentUid || previous?.assignedTo == currentUid) return

        val key = "task:${current.id}:${current.updatedAt}"
        if (!bundler.markKeySeen(key)) return

        val actorName = resolveActorName(actorId)
        val dueSuffix = current.dueDate?.takeIf { it.isNotBlank() }?.let { " (due $it)" }.orEmpty()
        NotificationHelper.postFamilyUpdateNotification(
            context = ctx,
            dedupKey = key,
            title = "Task assigned to you",
            body = "$actorName assigned \"${current.title}\"$dueSuffix",
            taskId = current.id
        )
        bundler.advanceLastNotifiedAt(current.updatedAt)
    }

    private suspend fun maybeNotifySharedCalendarEvent(
        previous: CalendarEventEntity?,
        current: CalendarEventEntity
    ) {
        val ctx = appContext ?: return
        val bundler = notificationBundler ?: return
        if (!prefs.notificationsEnabled.first() || !prefs.notifySharedCalendar.first()) return
        val currentUid = currentUserId() ?: return
        val actorId = current.updatedBy ?: current.ownerId
        if (!current.isShared || current.deletedAt != null) return
        if (actorId == currentUid) return

        val isMeaningfulUpdate = previous == null ||
            previous.title != current.title ||
            previous.startAt != current.startAt ||
            previous.endAt != current.endAt ||
            previous.location != current.location ||
            previous.isShared != current.isShared
        if (!isMeaningfulUpdate) return

        val key = "event:${current.id}:${current.updatedAt}"
        if (!bundler.markKeySeen(key)) return

        val actorName = resolveActorName(actorId)
        val occDate = runCatching {
            Instant.parse(current.startAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        }.getOrDefault(LocalDate.now().toString())

        val verb = if (previous == null) "added" else "updated"
        NotificationHelper.postFamilyUpdateNotification(
            context = ctx,
            dedupKey = key,
            title = "Family Calendar",
            body = "$actorName $verb \"${current.title}\" ($occDate)",
            eventId = current.id,
            eventDateIso = occDate
        )
        bundler.advanceLastNotifiedAt(current.updatedAt)
    }

    // --- List Management (Private vs Shared) ---

    private fun generateShareCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun createList(
        name: String,
        iconKey: String,
        colorHex: String,
        isShared: Boolean
    ): ShoppingListEntity? {
        val userId = currentUserId() ?: return null
        val now = Instant.now().toString()
        val existingCount = dao.observeActiveLists().first().size
        val newList = ShoppingListEntity(
            id = UUID.randomUUID().toString(),
            ownerId = userId,
            name = name.trim(),
            iconKey = iconKey,
            colorHex = colorHex,
            isShared = isShared,
            shareCode = if (isShared) generateShareCode() else null,
            sortOrder = existingCount,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        dao.upsertList(newList)
        dao.upsertListMembers(
            listOf(
                ListMemberEntity(
                    listId = newList.id,
                    userId = userId,
                    role = "owner",
                    joinedAt = now
                )
            )
        )
        scope.launch { syncAll() }
        return newList
    }

    suspend fun updateList(
        list: ShoppingListEntity,
        newName: String,
        iconKey: String,
        colorHex: String
    ) {
        if (list.ownerId != currentUserId()) return
        val now = Instant.now().toString()
        dao.upsertList(
            list.copy(
                name = newName.trim(),
                iconKey = iconKey,
                colorHex = colorHex,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun enableSharing(list: ShoppingListEntity): ShoppingListEntity {
        val now = Instant.now().toString()
        val updated = list.copy(
            isShared = true,
            shareCode = list.shareCode ?: generateShareCode(),
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        dao.upsertList(updated)
        scope.launch { syncAll() }
        return updated
    }

    suspend fun makeListPrivate(list: ShoppingListEntity) {
        if (list.ownerId != currentUserId()) return
        val now = Instant.now().toString()
        dao.removeNonOwnerMembers(list.id, list.ownerId)
        dao.upsertList(
            list.copy(
                isShared = false,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun deleteList(list: ShoppingListEntity) {
        if (list.ownerId != currentUserId()) return
        val now = Instant.now().toString()
        dao.upsertList(
            list.copy(
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_DELETE
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun leaveSharedList(list: ShoppingListEntity): Result<Unit> = runCatching {
        val userId = currentUserId() ?: error("Not signed in")
        if (list.ownerId == userId) error("Owner cannot leave their own list")
        if (networkMonitor.isOnline.value) {
            supabase.postgrest["list_members"].delete {
                filter {
                    eq("list_id", list.id)
                    eq("user_id", userId)
                }
            }
        }
        dao.removeMember(list.id, userId)
        dao.deleteItemsByListId(list.id)
        dao.hardDeleteList(list.id)
    }

    suspend fun joinListByCode(rawCode: String): Result<ShoppingListEntity?> = runCatching {
        val code = rawCode.trim().uppercase()
        require(code.isNotEmpty()) { "Invite code cannot be empty" }
        val joinedListId = supabase.postgrest.rpc(
            function = "join_list_by_code",
            parameters = buildJsonObject { put("p_share_code", code) }
        ).decodeAs<String>().trim('"')

        syncAll()
        dao.getListById(joinedListId)
    }

    // --- Shopping Items & History Learning ---

    private fun normalizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")

    private fun normalizedKey(raw: String): String =
        normalizeName(raw).lowercase()

    suspend fun suggestedPriceFor(name: String, listId: String? = null): Double? {
        val householdId = prefs.householdId.first() ?: return null
        val key = normalizedKey(name)
        if (key.isEmpty()) return null
        if (!listId.isNullOrBlank()) {
            kitchenDao.findPriceMemory(householdId, key, listId)?.let { return ZarMoney.roundZar(it.lastPrice) }
        }
        return kitchenDao.findPriceMemory(householdId, key, "*")?.let { ZarMoney.roundZar(it.lastPrice) }
    }

    private suspend fun savePriceMemoryInternal(
        householdId: String?,
        name: String,
        listId: String?,
        price: Double?,
        userId: String?
    ) {
        if (householdId.isNullOrBlank() || price == null || !price.isFinite() || price <= 0.0) return
        val key = normalizedKey(name)
        if (key.isEmpty()) return
        val rounded = ZarMoney.roundZar(price)
        val now = Instant.now().toString()
        val listKeys = buildList {
            if (!listId.isNullOrBlank()) add(listId)
            add("*")
        }.distinct()
        for (listKey in listKeys) {
            val existing = kitchenDao.findPriceMemory(householdId, key, listKey)
            val entry = if (existing != null) {
                existing.copy(
                    lastPrice = rounded,
                    updatedBy = userId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
            } else {
                ItemPriceMemoryEntity(
                    id = UUID.randomUUID().toString(),
                    householdId = householdId,
                    normalizedName = key,
                    listKey = listKey,
                    lastPrice = rounded,
                    updatedBy = userId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
            }
            kitchenDao.upsertPriceMemory(entry)
        }
    }

    suspend fun addShoppingItem(
        listId: String,
        categoryId: String?,
        name: String,
        quantity: String?,
        note: String?,
        saveAsRegular: Boolean = false,
        estimatedPrice: Double? = null
    ): ItemMutationResult {
        val userId = currentUserId()
        val householdId = prefs.householdId.first()
        val now = Instant.now().toString()
        val cleanName = normalizeName(name)
        if (cleanName.isEmpty()) return ItemMutationResult.DuplicateBlocked("Item name cannot be empty")
        val cleanQty = quantity?.trim()?.ifBlank { null }
        val cleanNote = note?.trim()?.ifBlank { null }
        val explicitPrice = estimatedPrice?.takeIf { it.isFinite() && it > 0.0 }?.let { ZarMoney.roundZar(it) }
        val resolvedPrice = explicitPrice ?: suggestedPriceFor(cleanName, listId)

        val listName = dao.getListById(listId)?.name ?: "list"
        val existing = dao.getActiveShoppingItemsForList(listId)
            .firstOrNull { normalizedKey(it.name) == normalizedKey(cleanName) }

        if (existing != null) {
            if (existing.isChecked) {
                val finalPrice = explicitPrice ?: existing.estimatedPrice ?: resolvedPrice
                val restored = existing.copy(
                    quantity = cleanQty ?: existing.quantity,
                    note = cleanNote ?: existing.note,
                    categoryId = categoryId ?: existing.categoryId,
                    estimatedPrice = finalPrice,
                    isChecked = false,
                    updatedBy = userId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
                dao.upsertShoppingItem(restored)
                if (explicitPrice != null) {
                    savePriceMemoryInternal(householdId, cleanName, listId, explicitPrice, userId)
                }
                if (userId != null) {
                    upsertHistoryInternal(
                        userId = userId,
                        name = restored.name,
                        quantity = restored.quantity,
                        categoryId = restored.categoryId,
                        forceUpdateCategory = false
                    )
                }
                refreshWidgetsAsync()
                scope.launch { syncAll() }
                return ItemMutationResult.RestoredFromCompleted(existing.name, listName)
            }

            val hasNewDetails = (cleanQty != null && cleanQty != existing.quantity) ||
                (cleanNote != null && cleanNote != existing.note) ||
                (explicitPrice != null && explicitPrice != existing.estimatedPrice)
            if (hasNewDetails) {
                val updated = existing.copy(
                    quantity = cleanQty ?: existing.quantity,
                    note = cleanNote ?: existing.note,
                    estimatedPrice = explicitPrice ?: existing.estimatedPrice,
                    updatedBy = userId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
                dao.upsertShoppingItem(updated)
                if (explicitPrice != null) {
                    savePriceMemoryInternal(householdId, cleanName, listId, explicitPrice, userId)
                }
                refreshWidgetsAsync()
                scope.launch { syncAll() }
                return ItemMutationResult.UpdatedExisting(existing.name, listName)
            }
            return ItemMutationResult.AlreadyExists(existing.name, listName)
        }

        val item = ShoppingItemEntity(
            id = UUID.randomUUID().toString(),
            listId = listId,
            householdId = householdId,
            categoryId = categoryId,
            name = cleanName,
            quantity = cleanQty,
            note = cleanNote,
            isChecked = false,
            estimatedPrice = resolvedPrice,
            addedBy = userId,
            updatedBy = userId,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        dao.upsertShoppingItem(item)
        if (explicitPrice != null) {
            savePriceMemoryInternal(householdId, cleanName, listId, explicitPrice, userId)
        }

        if (userId != null) {
            upsertHistoryInternal(
                userId = userId,
                name = cleanName,
                quantity = cleanQty,
                categoryId = categoryId,
                forceUpdateCategory = false
            )
        }

        if (saveAsRegular && !householdId.isNullOrBlank()) {
            val existingRegular = dao.getActiveRegularItems()
                .any { normalizedKey(it.name) == normalizedKey(cleanName) }
            if (!existingRegular) {
                val regular = RegularItemEntity(
                    id = UUID.randomUUID().toString(),
                    householdId = householdId,
                    defaultListId = listId,
                    defaultCategoryId = categoryId,
                    name = cleanName,
                    defaultQuantity = cleanQty,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
                dao.upsertRegularItem(regular)
            }
        }

        refreshWidgetsAsync()
        scope.launch { syncAll() }
        return ItemMutationResult.Added(cleanName, listName)
    }

    suspend fun updateShoppingItem(
        item: ShoppingItemEntity,
        learnCategory: Boolean = false
    ): ItemMutationResult {
        val cleanName = normalizeName(item.name)
        if (cleanName.isEmpty()) return ItemMutationResult.DuplicateBlocked("Item name cannot be empty")
        val duplicate = dao.getActiveShoppingItemsForList(item.listId)
            .any { it.id != item.id && normalizedKey(it.name) == normalizedKey(cleanName) }
        if (duplicate) {
            return ItemMutationResult.DuplicateBlocked("\"$cleanName\" is already on this list")
        }

        val now = Instant.now().toString()
        val userId = currentUserId()
        val roundedPrice = item.estimatedPrice?.takeIf { it.isFinite() && it > 0.0 }?.let { ZarMoney.roundZar(it) }
        val normalizedItem = item.copy(
            name = cleanName,
            quantity = item.quantity?.trim()?.ifBlank { null },
            note = item.note?.trim()?.ifBlank { null },
            estimatedPrice = roundedPrice,
            updatedBy = userId,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        dao.upsertShoppingItem(normalizedItem)
        if (roundedPrice != null) {
            val hhId = item.householdId ?: prefs.householdId.first()
            savePriceMemoryInternal(hhId, cleanName, item.listId, roundedPrice, userId)
        }
        if (learnCategory && userId != null) {
            upsertHistoryInternal(
                userId = userId,
                name = normalizedItem.name,
                quantity = normalizedItem.quantity,
                categoryId = normalizedItem.categoryId,
                forceUpdateCategory = true
            )
        }
        scope.launch { syncAll() }
        return ItemMutationResult.Added(cleanName)
    }

    private suspend fun upsertHistoryInternal(
        userId: String,
        name: String,
        quantity: String?,
        categoryId: String?,
        forceUpdateCategory: Boolean
    ) {
        val normalized = name.trim().lowercase()
        if (normalized.isEmpty()) return
        val now = Instant.now().toString()
        val existing = dao.getHistoryByNormalizedName(userId, normalized)
        val updated = if (existing != null) {
            existing.copy(
                displayName = name.trim(),
                defaultQuantity = quantity ?: existing.defaultQuantity,
                defaultCategoryId = if (forceUpdateCategory || existing.defaultCategoryId == null) {
                    categoryId
                } else {
                    existing.defaultCategoryId
                },
                useCount = existing.useCount + if (forceUpdateCategory) 0 else 1,
                lastUsedAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            ItemHistoryEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                normalizedName = normalized,
                displayName = name.trim(),
                defaultQuantity = quantity,
                defaultCategoryId = categoryId,
                useCount = 1,
                lastUsedAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }
        dao.upsertItemHistoryEntry(updated)
    }

    suspend fun toggleItemChecked(item: ShoppingItemEntity) {
        val now = Instant.now().toString()
        dao.upsertShoppingItem(
            item.copy(
                isChecked = !item.isChecked,
                updatedBy = currentUserId(),
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        refreshWidgetsAsync()
        schedulePushPending()
    }

    suspend fun softDeleteItem(item: ShoppingItemEntity) {
        val now = Instant.now().toString()
        dao.upsertShoppingItem(
            item.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_DELETE
            )
        )
        refreshWidgetsAsync()
        scope.launch { syncAll() }
    }

    suspend fun clearCompletedInList(listId: String) {
        val now = Instant.now().toString()
        val userId = currentUserId()
        val items = dao.observeListShoppingItems(listId).first().filter { it.isChecked }
        if (items.isEmpty()) return
        dao.upsertShoppingItems(
            items.map {
                it.copy(
                    updatedBy = userId,
                    updatedAt = now,
                    deletedAt = now,
                    syncStatus = SyncStatus.PENDING_DELETE
                )
            }
        )
        refreshWidgetsAsync()
        scope.launch { syncAll() }
    }

    suspend fun addRegularToShoppingList(
        regular: RegularItemEntity,
        fallbackListId: String
    ): ItemMutationResult {
        val targetListId = regular.defaultListId ?: fallbackListId
        return addShoppingItem(
            listId = targetListId,
            categoryId = regular.defaultCategoryId,
            name = regular.name,
            quantity = regular.defaultQuantity,
            note = null,
            saveAsRegular = false
        )
    }

    suspend fun saveRegularItem(
        name: String,
        defaultQuantity: String?,
        defaultListId: String?,
        defaultCategoryId: String?,
        existingId: String? = null
    ): ItemMutationResult {
        val householdId = prefs.householdId.first()
            ?: return ItemMutationResult.DuplicateBlocked("Household not ready yet")
        val cleanName = normalizeName(name)
        if (cleanName.isEmpty()) return ItemMutationResult.DuplicateBlocked("Item name cannot be empty")

        val duplicate = dao.getActiveRegularItems()
            .any { it.id != existingId && normalizedKey(it.name) == normalizedKey(cleanName) }
        if (duplicate) {
            return ItemMutationResult.DuplicateBlocked("\"$cleanName\" is already in Regulars")
        }

        val cleanQty = defaultQuantity?.trim()?.ifBlank { null }
        val now = Instant.now().toString()
        val entity = RegularItemEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            householdId = householdId,
            defaultListId = defaultListId,
            defaultCategoryId = defaultCategoryId,
            name = cleanName,
            defaultQuantity = cleanQty,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        dao.upsertRegularItem(entity)
        val userId = currentUserId()
        if (userId != null) {
            upsertHistoryInternal(
                userId = userId,
                name = cleanName,
                quantity = cleanQty,
                categoryId = defaultCategoryId,
                forceUpdateCategory = true
            )
        }
        scope.launch { syncAll() }
        return ItemMutationResult.Added(cleanName)
    }

    suspend fun softDeleteRegularItem(regular: RegularItemEntity) {
        val now = Instant.now().toString()
        dao.upsertRegularItem(
            regular.copy(
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_DELETE
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun updateCategoryOrder(reordered: List<CategoryEntity>) {
        val now = Instant.now().toString()
        val updated = reordered.mapIndexed { index, category ->
            category.copy(
                sortOrder = index,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }
        dao.upsertCategories(updated)
        scope.launch { syncAll() }
    }

    // --- Task Manager (Folders, Tasks & Subtasks) ---

    suspend fun saveTaskList(
        existing: TaskListEntity?,
        name: String,
        iconKey: String,
        colorHex: String,
        isShared: Boolean,
        defaultView: String
    ): TaskListEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first() ?: return null
        val cleanName = normalizeName(name)
        if (cleanName.isEmpty()) return null
        val now = Instant.now().toString()

        val list = if (existing == null) {
            val count = organizerDao.observeActiveTaskLists().first().size
            TaskListEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                name = cleanName,
                iconKey = iconKey,
                colorHex = colorHex,
                isShared = isShared,
                defaultView = defaultView,
                sortOrder = count,
                createdAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            existing.copy(
                name = cleanName,
                iconKey = iconKey,
                colorHex = colorHex,
                isShared = isShared,
                defaultView = defaultView,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        organizerDao.upsertTaskList(list)
        if (existing != null && existing.isShared != isShared) {
            organizerDao.updateTasksSharedForList(list.id, isShared, now)
            organizerDao.updateSubtasksSharedForList(list.id, isShared, now)
        }
        scope.launch { syncAll() }
        return list
    }

    suspend fun updateTaskListDefaultView(list: TaskListEntity, defaultView: String) {
        if (list.defaultView == defaultView) return
        val now = Instant.now().toString()
        organizerDao.upsertTaskList(
            list.copy(
                defaultView = defaultView,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun softDeleteTaskList(list: TaskListEntity) {
        val now = Instant.now().toString()
        val tasksInList = organizerDao.getActiveTasksForList(list.id)
        if (tasksInList.isNotEmpty()) {
            organizerDao.upsertTasks(
                tasksInList.map {
                    it.copy(
                        updatedBy = currentUserId(),
                        updatedAt = now,
                        deletedAt = now,
                        syncStatus = SyncStatus.PENDING_DELETE
                    )
                }
            )
        }
        organizerDao.upsertTaskList(
            list.copy(
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_DELETE
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun saveTask(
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
    ): Pair<TaskEntity?, String?> {
        val userId = currentUserId() ?: return null to null
        val householdId = prefs.householdId.first() ?: return null to null
        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null to null

        val parentList = organizerDao.getTaskListById(taskListId)
        val inheritedShared = parentList?.isShared ?: existing?.isShared ?: true
        val now = Instant.now().toString()
        val wasDone = existing?.status == "done"
        val isNowDone = status == "done"

        val saved = if (existing == null) {
            TaskEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                taskListId = taskListId,
                ownerId = userId,
                assignedTo = assignedTo,
                title = cleanTitle,
                notes = notes?.trim()?.ifBlank { null },
                status = status,
                priority = priority,
                isShared = inheritedShared,
                dueDate = dueDate?.ifBlank { null },
                dueTime = if (dueDate.isNullOrBlank()) null else dueTime?.ifBlank { null },
                reminderMinutesBefore = if (dueDate.isNullOrBlank()) null else reminderMinutesBefore,
                recurrenceRule = recurrenceRule?.ifBlank { null },
                completedAt = if (isNowDone) now else null,
                updatedBy = userId,
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            existing.copy(
                taskListId = taskListId,
                assignedTo = assignedTo,
                title = cleanTitle,
                notes = notes?.trim()?.ifBlank { null },
                status = status,
                priority = priority,
                isShared = inheritedShared,
                dueDate = dueDate?.ifBlank { null },
                dueTime = if (dueDate.isNullOrBlank()) null else dueTime?.ifBlank { null },
                reminderMinutesBefore = if (dueDate.isNullOrBlank()) null else reminderMinutesBefore,
                recurrenceRule = recurrenceRule?.ifBlank { null },
                completedAt = if (isNowDone) (existing.completedAt ?: now) else null,
                updatedBy = userId,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        organizerDao.upsertTask(saved)

        if (existing != null && existing.isShared != inheritedShared) {
            organizerDao.updateSubtasksSharedForTask(saved.id, inheritedShared, now)
        }

        if (existing == null && initialSubtasks.isNotEmpty()) {
            val subtasks = initialSubtasks
                .map { normalizeName(it) }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, subTitle ->
                    TaskSubtaskEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = saved.id,
                        householdId = householdId,
                        ownerId = userId,
                        isShared = inheritedShared,
                        title = subTitle,
                        isCompleted = false,
                        sortOrder = idx,
                        createdAt = now,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING_UPSERT
                    )
                }
            if (subtasks.isNotEmpty()) {
                organizerDao.upsertSubtasks(subtasks)
            }
        }

        val nextDue = if (isNowDone && !wasDone) {
            spawnNextRecurringTaskIfNeeded(saved)
        } else {
            null
        }

        rescheduleRemindersAsync()
        refreshWidgetsAsync()
        scope.launch { syncAll() }
        return saved to nextDue
    }

    suspend fun setTaskStatus(task: TaskEntity, newStatus: String): String? {
        if (task.status == newStatus) return null
        val userId = currentUserId() ?: return null
        val now = Instant.now().toString()
        val wasDone = task.status == "done"
        val isNowDone = newStatus == "done"

        val updated = task.copy(
            status = newStatus,
            completedAt = if (isNowDone) now else null,
            updatedBy = userId,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        organizerDao.upsertTask(updated)

        val nextDue = if (isNowDone && !wasDone) {
            spawnNextRecurringTaskIfNeeded(updated)
        } else {
            null
        }

        rescheduleRemindersAsync()
        refreshWidgetsAsync()
        schedulePushPending()
        return nextDue
    }

    private suspend fun spawnNextRecurringTaskIfNeeded(completedTask: TaskEntity): String? {
        val rule = completedTask.recurrenceRule?.takeIf { it.isNotBlank() } ?: return null
        if (organizerDao.hasTaskWithRecurrenceSource(completedTask.id)) return null

        val nextDueDate = TaskRecurrence.computeNextDueDate(
            rule = rule,
            currentDueDateIso = completedTask.dueDate
        ) ?: return null

        val userId = currentUserId() ?: completedTask.ownerId
        val now = Instant.now().toString()
        val nextTask = TaskEntity(
            id = UUID.randomUUID().toString(),
            householdId = completedTask.householdId,
            taskListId = completedTask.taskListId,
            ownerId = completedTask.ownerId,
            assignedTo = completedTask.assignedTo,
            title = completedTask.title,
            notes = completedTask.notes,
            status = "todo",
            priority = completedTask.priority,
            isShared = completedTask.isShared,
            dueDate = nextDueDate,
            dueTime = completedTask.dueTime,
            reminderMinutesBefore = completedTask.reminderMinutesBefore,
            recurrenceRule = rule,
            recurrenceSourceId = completedTask.id,
            completedAt = null,
            updatedBy = userId,
            sortOrder = completedTask.sortOrder,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        organizerDao.upsertTask(nextTask)

        val existingSubtasks = organizerDao.getActiveSubtasksForTask(completedTask.id)
        if (existingSubtasks.isNotEmpty()) {
            organizerDao.upsertSubtasks(
                existingSubtasks.mapIndexed { idx, sub ->
                    TaskSubtaskEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = nextTask.id,
                        householdId = completedTask.householdId,
                        ownerId = completedTask.ownerId,
                        isShared = completedTask.isShared,
                        title = sub.title,
                        isCompleted = false,
                        sortOrder = idx,
                        createdAt = now,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING_UPSERT
                    )
                }
            )
        }

        return nextDueDate
    }

    suspend fun softDeleteTask(task: TaskEntity) {
        val now = Instant.now().toString()
        val subtasks = organizerDao.getActiveSubtasksForTask(task.id)
        if (subtasks.isNotEmpty()) {
            organizerDao.upsertSubtasks(
                subtasks.map {
                    it.copy(
                        updatedAt = now,
                        deletedAt = now,
                        syncStatus = SyncStatus.PENDING_DELETE
                    )
                }
            )
        }
        organizerDao.upsertTask(
            task.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_DELETE
            )
        )
        rescheduleRemindersAsync()
        refreshWidgetsAsync()
        scope.launch { syncAll() }
    }

    suspend fun addSubtask(task: TaskEntity, title: String) {
        val userId = currentUserId() ?: return
        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return
        val now = Instant.now().toString()
        val existing = organizerDao.getActiveSubtasksForTask(task.id)
        val subtask = TaskSubtaskEntity(
            id = UUID.randomUUID().toString(),
            taskId = task.id,
            householdId = task.householdId,
            ownerId = userId,
            isShared = task.isShared,
            title = cleanTitle,
            isCompleted = false,
            sortOrder = existing.size,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        organizerDao.upsertSubtask(subtask)
        scope.launch { syncAll() }
    }

    suspend fun toggleSubtask(subtask: TaskSubtaskEntity) {
        val now = Instant.now().toString()
        organizerDao.upsertSubtask(
            subtask.copy(
                isCompleted = !subtask.isCompleted,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        schedulePushPending()
    }

    suspend fun softDeleteSubtask(subtask: TaskSubtaskEntity) {
        val now = Instant.now().toString()
        organizerDao.upsertSubtask(
            subtask.copy(
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_DELETE
            )
        )
        scope.launch { syncAll() }
    }

    // --- Family Calendar & Member Accent Color ---

    suspend fun saveCalendarEvent(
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
        externalCalendarId: String? = existing?.externalCalendarId
    ): CalendarEventEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first() ?: return null
        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null

        val zone = ZoneId.systemDefault()
        val startInstant: Instant
        val endInstant: Instant
        if (isAllDay) {
            startInstant = date.atStartOfDay(zone).toInstant()
            endInstant = date.atTime(23, 59).atZone(zone).toInstant()
        } else {
            startInstant = date.atTime(startTime).atZone(zone).toInstant()
            val resolvedEndTime = if (!endTime.isAfter(startTime)) {
                startTime.plusHours(1)
            } else {
                endTime
            }
            val endDate = if (!resolvedEndTime.isAfter(startTime)) date.plusDays(1) else date
            endInstant = endDate.atTime(resolvedEndTime).atZone(zone).toInstant()
        }

        val resolvedMembersCsv = if (!isShared) {
            userId
        } else {
            assignedMemberIds.filter { it.isNotBlank() }.distinct().joinToString(",")
        }

        val targetExternalCalId = externalCalendarId?.trim()?.ifBlank { null }
        val resolvedExternalProvider: String?
        val resolvedExternalCalId: String?
        val resolvedExternalEventId: String?
        val resolvedExternalEtag: String?

        if (existing != null && existing.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE) {
            resolvedExternalProvider = existing.externalProvider
            resolvedExternalCalId = existing.externalCalendarId
            resolvedExternalEventId = existing.externalEventId
            resolvedExternalEtag = null
        } else if (targetExternalCalId != null) {
            resolvedExternalProvider = GoogleCalendarSyncEngine.PROVIDER_GOOGLE
            resolvedExternalCalId = targetExternalCalId
            resolvedExternalEventId = existing?.externalEventId
            resolvedExternalEtag = null
        } else {
            resolvedExternalProvider = existing?.externalProvider
            resolvedExternalCalId = existing?.externalCalendarId
            resolvedExternalEventId = existing?.externalEventId
            resolvedExternalEtag = existing?.externalEtag
        }

        val now = Instant.now().toString()
        val event = if (existing == null) {
            CalendarEventEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                title = cleanTitle,
                location = location?.trim()?.ifBlank { null },
                notes = notes?.trim()?.ifBlank { null },
                startAt = startInstant.toString(),
                endAt = endInstant.toString(),
                isAllDay = isAllDay,
                isShared = isShared,
                assignedMemberIdsCsv = resolvedMembersCsv,
                colorHex = colorHex?.ifBlank { null },
                recurrenceRule = recurrenceRule?.ifBlank { null },
                reminderMinutesBefore = reminderMinutesBefore,
                externalProvider = resolvedExternalProvider,
                externalCalendarId = resolvedExternalCalId,
                externalEventId = resolvedExternalEventId,
                externalEtag = resolvedExternalEtag,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            existing.copy(
                title = cleanTitle,
                location = location?.trim()?.ifBlank { null },
                notes = notes?.trim()?.ifBlank { null },
                startAt = startInstant.toString(),
                endAt = endInstant.toString(),
                isAllDay = isAllDay,
                isShared = isShared,
                assignedMemberIdsCsv = resolvedMembersCsv,
                colorHex = colorHex?.ifBlank { null },
                recurrenceRule = recurrenceRule?.ifBlank { null },
                reminderMinutesBefore = reminderMinutesBefore,
                externalProvider = resolvedExternalProvider,
                externalCalendarId = resolvedExternalCalId,
                externalEventId = resolvedExternalEventId,
                externalEtag = resolvedExternalEtag,
                updatedBy = userId,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        organizerDao.upsertCalendarEvent(event)
        rescheduleRemindersAsync()
        refreshWidgetsAsync()
        scope.launch {
            if (event.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE && !event.externalCalendarId.isNullOrBlank()) {
                pushSingleGoogleEventSilent(event)
            }
            syncAll()
        }
        return event
    }

    suspend fun stopRepeatingEventFromDate(event: CalendarEventEntity, fromDate: LocalDate) {
        val zone = ZoneId.systemDefault()
        val startDate = runCatching {
            Instant.parse(event.startAt).atZone(zone).toLocalDate()
        }.getOrNull()

        if (startDate == null || !fromDate.isAfter(startDate)) {
            softDeleteCalendarEvent(event)
            return
        }

        val updatedRule = CalendarRecurrence.withUntilDate(event.recurrenceRule, fromDate.minusDays(1))
        val now = Instant.now().toString()
        val updated = event.copy(
            recurrenceRule = updatedRule,
            externalEtag = if (event.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE) null else event.externalEtag,
            updatedBy = currentUserId(),
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        organizerDao.upsertCalendarEvent(updated)
        rescheduleRemindersAsync()
        refreshWidgetsAsync()
        scope.launch {
            if (updated.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE && !updated.externalCalendarId.isNullOrBlank()) {
                pushSingleGoogleEventSilent(updated)
            }
            syncAll()
        }
    }

    suspend fun softDeleteCalendarEvent(event: CalendarEventEntity) {
        val now = Instant.now().toString()
        val nextEtag = if (event.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE && !event.externalEventId.isNullOrBlank()) {
            GoogleCalendarSyncEngine.ETAG_PENDING_DELETE
        } else {
            event.externalEtag
        }
        val deleted = event.copy(
            externalEtag = nextEtag,
            updatedBy = currentUserId(),
            updatedAt = now,
            deletedAt = now,
            syncStatus = SyncStatus.PENDING_DELETE
        )
        organizerDao.upsertCalendarEvent(deleted)
        rescheduleRemindersAsync()
        refreshWidgetsAsync()
        scope.launch {
            if (deleted.externalProvider == GoogleCalendarSyncEngine.PROVIDER_GOOGLE && !deleted.externalCalendarId.isNullOrBlank()) {
                pushSingleGoogleEventSilent(deleted)
            }
            syncAll()
        }
    }

    suspend fun updateMyAccentColor(colorHex: String) {
        val userId = currentUserId() ?: return
        organizerDao.updateProfileAccentColor(userId, colorHex)
        runCatching {
            supabase.postgrest["profiles"].update({
                set("accent_color", colorHex)
            }) {
                filter { eq("user_id", userId) }
            }
        }
    }

    // --- Family Admin & Invites ---

    private fun generateFamilyInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = buildString(6) {
            repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
        return "FAM-$suffix"
    }

    suspend fun fetchFamilyOverview(): Result<FamilyOverviewResponse> {
        val token = supabase.auth.currentSessionOrNull()?.accessToken
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return familyApi.fetchFamilyOverview(token)
    }

    suspend fun createFamilyInvite(
        invitedName: String,
        role: String,
        autoListIds: List<String>
    ): Result<FamilyInviteDto> = runCatching {
        val userId = currentUserId() ?: error("Not signed in")
        val householdId = resolveHouseholdId(userId) ?: error("Household not found")
        val code = generateFamilyInviteCode()
        val payload = FamilyInviteInsertDto(
            householdId = householdId,
            code = code,
            invitedName = invitedName.trim(),
            role = role,
            autoListIds = autoListIds,
            createdBy = userId
        )
        supabase.postgrest["family_invites"]
            .insert(payload) { select() }
            .decodeSingle<FamilyInviteDto>()
    }

    suspend fun revokeFamilyInvite(inviteId: String): Result<Unit> = runCatching {
        supabase.postgrest["family_invites"].update({
            set("revoked_at", Instant.now().toString())
        }) {
            filter { eq("id", inviteId) }
        }
    }

    suspend fun createMemberDirectly(
        displayName: String,
        email: String,
        password: String,
        role: String,
        autoListIds: List<String>
    ): Result<EdgeActionResponse> {
        val token = supabase.auth.currentSessionOrNull()?.accessToken
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return familyApi.createMemberDirectly(
            accessToken = token,
            displayName = displayName,
            email = email,
            password = password,
            role = role,
            autoListIds = autoListIds
        )
    }

    suspend fun removeFamilyMember(targetUserId: String): Result<Unit> {
        val token = supabase.auth.currentSessionOrNull()?.accessToken
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return familyApi.removeMember(token, targetUserId)
    }

    suspend fun updateFamilyMemberRole(targetUserId: String, role: String): Result<Unit> {
        val token = supabase.auth.currentSessionOrNull()?.accessToken
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return familyApi.updateMemberRole(token, targetUserId, role)
    }

    suspend fun previewFamilyInvite(code: String): Result<InvitePreviewResponse> =
        familyApi.previewInvite(code)

    suspend fun acceptFamilyInvite(
        code: String,
        email: String,
        password: String,
        displayName: String
    ): Result<Unit> {
        val res = familyApi.acceptInvite(code, email, password, displayName)
        return res.fold(
            onSuccess = { signIn(email, password) },
            onFailure = { Result.failure(it) }
        )
    }

    // --- Barcode Lookup & Household Product Library ---

    suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult {
        val barcode = rawBarcode.trim()
        val activeCategories = categories.first()
        val activeHistory = itemHistory.first()
        val userId = currentUserId()
        val householdId = prefs.householdId.first()
            ?: if (userId != null && networkMonitor.isOnline.value) resolveHouseholdId(userId) else null

        if (!householdId.isNullOrBlank()) {
            val local = storeDao.findProductBarcode(householdId, barcode)
            if (local != null) {
                val matchedCategoryId = local.categoryName?.let { savedName ->
                    activeCategories.firstOrNull {
                        it.name.equals(savedName, ignoreCase = true)
                    }?.id
                } ?: SmartItemParser.parse(local.name, activeCategories, activeHistory).suggestedCategoryId

                return BarcodeLookupResult(
                    barcode = barcode,
                    source = BarcodeLookupSource.HOUSEHOLD_LIBRARY,
                    suggestedName = local.name,
                    suggestedQuantity = local.defaultQuantity,
                    suggestedCategoryName = local.categoryName,
                    suggestedCategoryId = matchedCategoryId,
                    suggestedPrice = local.lastPrice ?: suggestedPriceFor(local.name, null),
                    brand = local.brand,
                    existingRecordId = local.id
                )
            }
        }

        if (networkMonitor.refresh()) {
            val remote = OpenFoodFactsClient.lookupProduct(barcode)
            if (remote != null) {
                val parsed = SmartItemParser.parse(remote.name, activeCategories, activeHistory)
                val catName = activeCategories.firstOrNull { it.id == parsed.suggestedCategoryId }?.name
                return BarcodeLookupResult(
                    barcode = barcode,
                    source = BarcodeLookupSource.OPEN_FOOD_FACTS,
                    suggestedName = remote.name,
                    suggestedQuantity = remote.quantity,
                    suggestedCategoryName = catName,
                    suggestedCategoryId = parsed.suggestedCategoryId,
                    suggestedPrice = suggestedPriceFor(remote.name, null),
                    brand = remote.brand
                )
            }
        }

        return BarcodeLookupResult(
            barcode = barcode,
            source = BarcodeLookupSource.UNKNOWN
        )
    }

    suspend fun saveBarcodeAndAddToList(
        barcode: String,
        name: String,
        quantity: String?,
        categoryId: String?,
        brand: String?,
        source: String,
        listId: String,
        saveAsRegular: Boolean,
        estimatedPrice: Double? = null
    ): ItemMutationResult {
        val userId = currentUserId()
        val householdId = prefs.householdId.first()
            ?: if (userId != null && networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        val cleanBarcode = barcode.trim()
        val cleanName = normalizeName(name)
        if (cleanName.isEmpty()) {
            return ItemMutationResult.DuplicateBlocked("Item name cannot be empty")
        }
        val cleanQty = quantity?.trim()?.ifBlank { null }
        val roundedPrice = estimatedPrice?.takeIf { it.isFinite() && it > 0.0 }?.let { ZarMoney.roundZar(it) }
        val activeCategories = categories.first()
        val categoryName = activeCategories.firstOrNull { it.id == categoryId }?.name
        val now = Instant.now().toString()

        if (cleanBarcode.isNotEmpty() && !householdId.isNullOrBlank()) {
            val existing = storeDao.findProductBarcodeAnyState(householdId, cleanBarcode)
            val entity = if (existing != null) {
                existing.copy(
                    name = cleanName,
                    defaultQuantity = cleanQty,
                    categoryName = categoryName ?: existing.categoryName,
                    brand = brand ?: existing.brand,
                    lastPrice = roundedPrice ?: existing.lastPrice,
                    source = if (existing.source == "manual") source else existing.source,
                    updatedAt = now,
                    deletedAt = null,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
            } else {
                ProductBarcodeEntity(
                    id = UUID.randomUUID().toString(),
                    householdId = householdId,
                    barcode = cleanBarcode,
                    name = cleanName,
                    defaultQuantity = cleanQty,
                    categoryName = categoryName,
                    brand = brand,
                    lastPrice = roundedPrice,
                    source = source,
                    createdBy = userId,
                    createdAt = now,
                    updatedAt = now,
                    deletedAt = null,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
            }
            storeDao.upsertProductBarcode(entity)
        }

        return addShoppingItem(
            listId = listId,
            categoryId = categoryId,
            name = cleanName,
            quantity = cleanQty,
            note = null,
            saveAsRegular = saveAsRegular,
            estimatedPrice = roundedPrice
        )
    }

    // --- Loyalty Cards ---

    suspend fun saveLoyaltyCard(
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
        val userId = currentUserId() ?: return
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return

        val now = Instant.now().toString()
        val existing = existingId?.let { storeDao.getLoyaltyCardById(it) }
        val cleanStore = storeName.trim().ifBlank { "Store Card" }
        val cleanCardName = cardName.trim().ifBlank { cleanStore }
        val cleanNumber = cardNumber.trim()
        val cleanNotes = notes?.trim()?.ifBlank { null }

        val entity = if (existing != null) {
            existing.copy(
                storeName = cleanStore,
                cardName = cleanCardName,
                cardNumber = cleanNumber,
                barcodeFormat = barcodeFormat,
                accentColor = accentColor,
                notes = cleanNotes,
                linkedListId = linkedListId,
                isShared = isShared,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            LoyaltyCardEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                storeName = cleanStore,
                cardName = cleanCardName,
                cardNumber = cleanNumber,
                barcodeFormat = barcodeFormat,
                accentColor = accentColor,
                notes = cleanNotes,
                linkedListId = linkedListId,
                isShared = isShared,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        storeDao.upsertLoyaltyCard(entity)
        scope.launch { syncAll() }
    }

    suspend fun softDeleteLoyaltyCard(card: LoyaltyCardEntity) {
        val now = Instant.now().toString()
        storeDao.upsertLoyaltyCard(
            card.copy(
                deletedAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    // --- Fast Capture Batch Imports (Share-to-CartVR & Voice Quick-Add) ---

    suspend fun addImportedShoppingItems(
        listId: String,
        items: List<ParsedItemInput>
    ): BatchImportSummary {
        var added = 0
        var restored = 0
        var updated = 0
        var alreadyExists = 0

        for (parsed in items) {
            if (parsed.name.isBlank()) continue
            when (
                addShoppingItem(
                    listId = listId,
                    categoryId = parsed.suggestedCategoryId,
                    name = parsed.name,
                    quantity = parsed.quantity,
                    note = parsed.note,
                    saveAsRegular = false
                )
            ) {
                is ItemMutationResult.Added -> added++
                is ItemMutationResult.RestoredFromCompleted -> restored++
                is ItemMutationResult.UpdatedExisting -> updated++
                is ItemMutationResult.AlreadyExists -> alreadyExists++
                is ItemMutationResult.DuplicateBlocked -> Unit
            }
        }
        refreshWidgetsAsync()
        return BatchImportSummary(
            addedCount = added,
            restoredCount = restored,
            updatedCount = updated,
            alreadyExistsCount = alreadyExists
        )
    }

    suspend fun addImportedTasks(
        taskListId: String,
        parentTaskId: String?,
        titles: List<String>
    ): Int {
        val cleanTitles = titles.map { normalizeName(it) }.filter { it.isNotEmpty() }
        if (cleanTitles.isEmpty()) return 0

        if (!parentTaskId.isNullOrBlank()) {
            val parentTask = organizerDao.getTaskById(parentTaskId) ?: return 0
            cleanTitles.forEach { title ->
                addSubtask(parentTask, title)
            }
            refreshWidgetsAsync()
            return cleanTitles.size
        }

        var count = 0
        cleanTitles.forEach { title ->
            val (created, _) = saveTask(
                existing = null,
                taskListId = taskListId,
                title = title,
                notes = null,
                assignedTo = null,
                status = "todo",
                priority = "normal",
                dueDate = null,
                dueTime = null,
                reminderMinutesBefore = null,
                recurrenceRule = null,
                initialSubtasks = emptyList()
            )
            if (created != null) count++
        }
        refreshWidgetsAsync()
        return count
    }

    // --- Monthly Grocery Budget & Trips ---

    suspend fun updateMonthlyGroceryBudget(amount: Double?): Result<Unit> = runCatching {
        val rounded = amount?.takeIf { it.isFinite() && it > 0.0 }?.let { ZarMoney.roundZar(it) }
        prefs.setMonthlyGroceryBudget(rounded)
        val householdId = prefs.householdId.first()
            ?: currentUserId()?.let { resolveHouseholdId(it) }
            ?: error("Household not ready")
        supabase.postgrest["households"].update({
            set("monthly_grocery_budget", rounded)
        }) {
            filter { eq("id", householdId) }
        }
    }

    suspend fun saveGroceryTrip(
        existingId: String? = null,
        listId: String?,
        storeName: String,
        totalAmount: Double,
        itemCount: Int,
        tripDate: String,
        notes: String?,
        isShared: Boolean
    ): GroceryTripEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanStore = storeName.trim().ifBlank { "Groceries" }
        val cleanAmount = ZarMoney.roundZar(totalAmount)
        val now = Instant.now().toString()
        val existing = existingId?.let { id -> kitchenDao.observeActiveGroceryTrips().first().firstOrNull { it.id == id } }

        val trip = if (existing != null) {
            existing.copy(
                listId = listId,
                storeName = cleanStore,
                totalAmount = cleanAmount,
                itemCount = itemCount.coerceAtLeast(0),
                tripDate = tripDate.ifBlank { LocalDate.now().toString() },
                notes = notes?.trim()?.ifBlank { null },
                isShared = isShared,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            GroceryTripEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                listId = listId,
                storeName = cleanStore,
                totalAmount = cleanAmount,
                itemCount = itemCount.coerceAtLeast(0),
                tripDate = tripDate.ifBlank { LocalDate.now().toString() },
                notes = notes?.trim()?.ifBlank { null },
                isShared = isShared,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        kitchenDao.upsertGroceryTrip(trip)
        scope.launch { syncAll() }
        return trip
    }

    suspend fun softDeleteGroceryTrip(trip: GroceryTripEntity) {
        val now = Instant.now().toString()
        kitchenDao.upsertGroceryTrip(
            trip.copy(
                deletedAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun clearCompletedAndOptionallyLogTrip(
        listId: String,
        saveTrip: Boolean,
        storeName: String,
        finalAmount: Double?,
        notes: String?
    ): GroceryTripEntity? {
        val list = dao.getListById(listId)
        val checkedItems = dao.observeListShoppingItems(listId).first().filter { it.isChecked }
        var createdTrip: GroceryTripEntity? = null
        if (saveTrip && finalAmount != null && finalAmount > 0.0) {
            createdTrip = saveGroceryTrip(
                existingId = null,
                listId = listId,
                storeName = storeName.ifBlank { list?.name ?: "Groceries" },
                totalAmount = finalAmount,
                itemCount = checkedItems.size,
                tripDate = LocalDate.now().toString(),
                notes = notes,
                isShared = list?.isShared ?: true
            )
        }
        clearCompletedInList(listId)
        return createdTrip
    }

    // --- Freezer & Pantry Inventory Tracker ---

    private fun isPantryLow(item: PantryItemEntity): Boolean {
        if (item.quantity <= 0.0) return true
        val threshold = item.lowStockThreshold ?: return false
        return item.quantity <= threshold
    }

    suspend fun savePantryItem(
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
    ): PantryItemEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanName = normalizeName(name)
        if (cleanName.isEmpty()) return null
        val cleanQty = ZarMoney.roundQty(quantity)
        val cleanThreshold = lowStockThreshold?.let { ZarMoney.roundQty(it) }
        val cleanUnit = unit?.trim()?.ifBlank { null }
        val cleanBarcode = barcode?.trim()?.ifBlank { null }
        val cleanExpiry = expiryDate?.trim()?.ifBlank { null }
        val cleanNotes = notes?.trim()?.ifBlank { null }
        val now = Instant.now().toString()
        val existing = existingId?.let { kitchenDao.getPantryItemById(it) }

        val entity = if (existing != null) {
            existing.copy(
                name = cleanName,
                storageArea = storageArea.ifBlank { "Pantry" },
                quantity = cleanQty,
                unit = cleanUnit,
                lowStockThreshold = cleanThreshold,
                expiryDate = cleanExpiry,
                barcode = cleanBarcode,
                defaultListId = defaultListId,
                notes = cleanNotes,
                isShared = isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            PantryItemEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                name = cleanName,
                storageArea = storageArea.ifBlank { "Pantry" },
                quantity = cleanQty,
                unit = cleanUnit,
                lowStockThreshold = cleanThreshold,
                expiryDate = cleanExpiry,
                barcode = cleanBarcode,
                defaultListId = defaultListId,
                notes = cleanNotes,
                isShared = isShared,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        kitchenDao.upsertPantryItem(entity)
        scope.launch { syncAll() }
        return entity
    }

    suspend fun softDeletePantryItem(item: PantryItemEntity) {
        val now = Instant.now().toString()
        kitchenDao.upsertPantryItem(
            item.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun adjustPantryQuantity(item: PantryItemEntity, delta: Double): PantryAdjustResult {
        val nextQty = ZarMoney.roundQty((item.quantity + delta).coerceAtLeast(0.0))
        val updated = item.copy(
            quantity = nextQty,
            updatedBy = currentUserId(),
            updatedAt = Instant.now().toString(),
            syncStatus = SyncStatus.PENDING_UPSERT
        )
        kitchenDao.upsertPantryItem(updated)
        scope.launch { syncAll() }
        val triggered = delta < 0.0 && isPantryLow(updated)
        return PantryAdjustResult(item = updated, lowStockTriggered = triggered)
    }

    suspend fun findPantryItemByBarcode(rawBarcode: String): PantryItemEntity? {
        val clean = rawBarcode.trim()
        if (clean.isEmpty()) return null
        val uid = currentUserId()
        return kitchenDao.getActivePantryItemsSnapshot().firstOrNull { item ->
            item.barcode == clean && (item.isShared || uid == null || item.ownerId == uid)
        }
    }

    suspend fun scanOutPantryByBarcode(rawBarcode: String): PantryScanOutResult {
        val clean = rawBarcode.trim()
        val match = findPantryItemByBarcode(clean)
        if (match != null) {
            val res = adjustPantryQuantity(match, -1.0)
            return PantryScanOutResult.Decremented(res.item, res.lowStockTriggered)
        }
        val lookup = lookupBarcode(clean)
        return PantryScanOutResult.NotInPantry(
            barcode = clean,
            suggestedName = lookup.suggestedName.ifBlank { null }
        )
    }

    suspend fun addPantryItemToShoppingList(
        pantryItem: PantryItemEntity,
        fallbackListId: String
    ): ItemMutationResult {
        val targetListId = pantryItem.defaultListId ?: fallbackListId
        val activeCategories = categories.first()
        val activeHistory = itemHistory.first()
        val parsed = SmartItemParser.parse(pantryItem.name, activeCategories, activeHistory)
        return addShoppingItem(
            listId = targetListId,
            categoryId = parsed.suggestedCategoryId ?: activeCategories.lastOrNull()?.id,
            name = pantryItem.name,
            quantity = null,
            note = null,
            saveAsRegular = false
        )
    }

    // --- Family Recipe Vault & Weekly Meal Planner ---

    suspend fun saveRecipe(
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
        ingredients: List<RecipeIngredientDraft>
    ): RecipeEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now().toString()
        val existing = existingId?.let { kitchenDao.getRecipeById(it) }
        val stepsJson = MealPlannerEngine.encodeStepsJson(steps)
        val cleanCategory = category.trim().ifBlank { "Quick Weeknight" }
        val cleanTags = tagsCsv.trim()
        val cleanServings = servings.coerceIn(1, 50)
        val cleanPrep = prepMinutes.coerceAtLeast(0)
        val cleanCook = cookMinutes.coerceAtLeast(0)
        val cleanNotes = notes?.trim()?.ifBlank { null }

        val saved = if (existing != null) {
            existing.copy(
                title = cleanTitle,
                category = cleanCategory,
                tagsCsv = cleanTags,
                servings = cleanServings,
                prepMinutes = cleanPrep,
                cookMinutes = cleanCook,
                stepsJson = stepsJson,
                notes = cleanNotes,
                isShared = isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            RecipeEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                title = cleanTitle,
                category = cleanCategory,
                tagsCsv = cleanTags,
                servings = cleanServings,
                prepMinutes = cleanPrep,
                cookMinutes = cleanCook,
                stepsJson = stepsJson,
                notes = cleanNotes,
                isShared = isShared,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        kitchenDao.upsertRecipe(saved)
        if (existing != null && existing.isShared != isShared) {
            kitchenDao.updateIngredientsSharedForRecipe(saved.id, isShared, now)
        }

        val existingIngredients = kitchenDao.getActiveIngredientsForRecipe(saved.id)
        val validDrafts = ingredients.mapNotNull { draft ->
            val cleanIngName = normalizeName(draft.name)
            if (cleanIngName.isEmpty()) null else draft.copy(name = cleanIngName)
        }
        val keptIds = validDrafts.mapNotNull { it.id }.toSet()

        val deletedIngredients = existingIngredients
            .filter { it.id !in keptIds }
            .map {
                it.copy(
                    updatedAt = now,
                    deletedAt = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
            }
        if (deletedIngredients.isNotEmpty()) {
            kitchenDao.upsertRecipeIngredients(deletedIngredients)
        }

        val existingMap = existingIngredients.associateBy { it.id }
        val upsertedIngredients = validDrafts.mapIndexed { idx, draft ->
            val prev = draft.id?.let { existingMap[it] }
            val qty = draft.quantity?.takeIf { it.isFinite() && it > 0.0 }?.let { ZarMoney.roundQty(it) }
            val unit = draft.unit?.trim()?.ifBlank { null }
            val qtyText = draft.quantityText?.trim()?.ifBlank { null }
                ?: MealPlannerEngine.formatQuantity(qty, unit, null)
            RecipeIngredientEntity(
                id = prev?.id ?: draft.id ?: UUID.randomUUID().toString(),
                recipeId = saved.id,
                householdId = householdId,
                ownerId = prev?.ownerId ?: saved.ownerId,
                name = draft.name,
                quantity = qty,
                unit = unit,
                quantityText = qtyText,
                categoryName = draft.categoryName?.trim()?.ifBlank { null },
                sortOrder = idx,
                isShared = saved.isShared,
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }
        if (upsertedIngredients.isNotEmpty()) {
            kitchenDao.upsertRecipeIngredients(upsertedIngredients)
        }

        scope.launch { syncAll() }
        return saved
    }

    suspend fun softDeleteRecipe(recipe: RecipeEntity) {
        val now = Instant.now().toString()
        val ingredients = kitchenDao.getActiveIngredientsForRecipe(recipe.id)
        if (ingredients.isNotEmpty()) {
            kitchenDao.upsertRecipeIngredients(
                ingredients.map {
                    it.copy(
                        updatedAt = now,
                        deletedAt = now,
                        syncStatus = SyncStatus.PENDING_UPSERT
                    )
                }
            )
        }
        kitchenDao.upsertRecipe(
            recipe.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun saveMealPlanEntry(
        existingId: String? = null,
        planDate: String,
        mealSlot: String,
        recipeId: String?,
        customTitle: String?,
        servingsOverride: Int?,
        notes: String?,
        isShared: Boolean
    ): MealPlanEntryEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanRecipeId = recipeId?.trim()?.ifBlank { null }
        val cleanCustomTitle = customTitle?.trim()?.ifBlank { null }
        if (cleanRecipeId == null && cleanCustomTitle == null) return null

        val cleanDate = planDate.trim().ifBlank { LocalDate.now().toString() }
        val cleanSlot = mealSlot.trim().lowercase().ifBlank { "dinner" }
        val cleanServings = servingsOverride?.takeIf { it > 0 }
        val cleanNotes = notes?.trim()?.ifBlank { null }
        val now = Instant.now().toString()
        val existing = existingId?.let { id ->
            kitchenDao.observeActiveMealPlanEntries().first().firstOrNull { it.id == id }
        }

        val entry = if (existing != null) {
            existing.copy(
                planDate = cleanDate,
                mealSlot = cleanSlot,
                recipeId = cleanRecipeId,
                customTitle = cleanCustomTitle,
                servingsOverride = cleanServings,
                notes = cleanNotes,
                isShared = isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            MealPlanEntryEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                planDate = cleanDate,
                mealSlot = cleanSlot,
                recipeId = cleanRecipeId,
                customTitle = cleanCustomTitle,
                servingsOverride = cleanServings,
                notes = cleanNotes,
                isShared = isShared,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        kitchenDao.upsertMealPlanEntry(entry)
        scope.launch { syncAll() }
        return entry
    }

    suspend fun softDeleteMealPlanEntry(entry: MealPlanEntryEntity) {
        val now = Instant.now().toString()
        kitchenDao.upsertMealPlanEntry(
            entry.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    // --- Reusable Trip & Event Checklists ---

    suspend fun saveChecklist(
        existingId: String? = null,
        title: String,
        category: String,
        iconKey: String,
        notes: String?,
        isShared: Boolean
    ): ReusableChecklistEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now().toString()
        val existing = existingId?.let { householdDao.getChecklistById(it) }

        val saved = if (existing != null) {
            existing.copy(
                title = cleanTitle,
                category = category.trim().ifBlank { "Holiday & Travel" },
                iconKey = iconKey.ifBlank { "luggage" },
                notes = notes?.trim()?.ifBlank { null },
                isShared = isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            ReusableChecklistEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                title = cleanTitle,
                category = category.trim().ifBlank { "Holiday & Travel" },
                iconKey = iconKey.ifBlank { "luggage" },
                notes = notes?.trim()?.ifBlank { null },
                isShared = isShared,
                lastResetAt = null,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        householdDao.upsertChecklist(saved)
        if (existing != null && existing.isShared != isShared) {
            householdDao.updateChecklistItemsShared(saved.id, isShared, now)
        }
        scope.launch { syncAll() }
        return saved
    }

    suspend fun softDeleteChecklist(checklist: ReusableChecklistEntity) {
        val now = Instant.now().toString()
        val items = householdDao.getActiveItemsForChecklist(checklist.id)
        if (items.isNotEmpty()) {
            householdDao.upsertChecklistItems(
                items.map {
                    it.copy(
                        updatedBy = currentUserId(),
                        updatedAt = now,
                        deletedAt = now,
                        syncStatus = SyncStatus.PENDING_UPSERT
                    )
                }
            )
        }
        householdDao.upsertChecklist(
            checklist.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun saveChecklistItem(
        checklist: ReusableChecklistEntity,
        existingId: String? = null,
        sectionName: String?,
        title: String,
        quantity: String?
    ): ReusableChecklistItemEntity? {
        val userId = currentUserId() ?: return null
        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null
        val cleanSection = sectionName?.trim()?.ifBlank { null }
        val cleanQty = quantity?.trim()?.ifBlank { null }
        val now = Instant.now().toString()
        val existing = existingId?.let { householdDao.getChecklistItemById(it) }
        val currentCount = householdDao.getActiveItemsForChecklist(checklist.id).size

        val saved = if (existing != null) {
            existing.copy(
                sectionName = cleanSection,
                title = cleanTitle,
                quantity = cleanQty,
                isShared = checklist.isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            ReusableChecklistItemEntity(
                id = UUID.randomUUID().toString(),
                checklistId = checklist.id,
                householdId = checklist.householdId,
                ownerId = userId,
                sectionName = cleanSection,
                title = cleanTitle,
                quantity = cleanQty,
                isChecked = false,
                sortOrder = currentCount,
                isShared = checklist.isShared,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }
        householdDao.upsertChecklistItem(saved)
        scope.launch { syncAll() }
        return saved
    }

    suspend fun toggleChecklistItem(item: ReusableChecklistItemEntity) {
        val now = Instant.now().toString()
        householdDao.upsertChecklistItem(
            item.copy(
                isChecked = !item.isChecked,
                updatedBy = currentUserId(),
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        schedulePushPending()
    }

    suspend fun softDeleteChecklistItem(item: ReusableChecklistItemEntity) {
        val now = Instant.now().toString()
        householdDao.upsertChecklistItem(
            item.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun resetChecklist(checklist: ReusableChecklistEntity) {
        val now = Instant.now().toString()
        val userId = currentUserId()
        val items = householdDao.getActiveItemsForChecklist(checklist.id)
        val resetItems = items.filter { it.isChecked }.map {
            it.copy(
                isChecked = false,
                updatedBy = userId,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }
        if (resetItems.isNotEmpty()) {
            householdDao.upsertChecklistItems(resetItems)
        }
        householdDao.upsertChecklist(
            checklist.copy(
                lastResetAt = now,
                updatedBy = userId,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    // --- Home, Car & Pet Logbook ---

    suspend fun saveLogbookEntry(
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
        service: LogbookServiceDetails = LogbookServiceDetails()
    ): LogbookEntryEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now().toString()
        val existing = existingId?.let { householdDao.getLogbookEntryById(it) }
        val entryId = existing?.id ?: UUID.randomUUID().toString()

        var nextPhotoPath = existing?.photoPath
        var nextPendingUpload = existing?.photoPendingUpload ?: false
        var prevRemoteToDelete = existing?.previousRemotePhotoPath

        if (removePhoto) {
            photoManager?.deleteLocalPhoto(entryId)
            if (!existing?.photoPath.isNullOrBlank()) {
                prevRemoteToDelete = existing?.photoPath
            }
            nextPhotoPath = null
            nextPendingUpload = false
        } else if (newLocalPhotoUri != null) {
            val cached = photoManager?.compressAndCachePhoto(newLocalPhotoUri, entryId)
            if (cached != null) {
                val targetRemotePath = "$householdId/$userId/$entryId.jpg"
                if (!existing?.photoPath.isNullOrBlank() && existing?.photoPath != targetRemotePath) {
                    prevRemoteToDelete = existing?.photoPath
                }
                nextPhotoPath = targetRemotePath
                nextPendingUpload = true
            }
        }

        val cleanMileage = service.serviceMileageKm?.takeIf { it in 0..3_000_000 }
        val cleanNextKm = service.nextServiceKm?.takeIf { it in 0..3_000_000 }
        val cleanCost = service.serviceCost?.takeIf { it.isFinite() && it >= 0.0 }?.let { ZarMoney.roundZar(it) }
        val cleanProvider = service.serviceProvider?.trim()?.ifBlank { null }
        val cleanInvoiceNo = service.invoiceNumber?.trim()?.ifBlank { null }

        val entry = if (existing != null) {
            existing.copy(
                category = category.trim().ifBlank { "home" },
                title = cleanTitle,
                subtitle = subtitle?.trim()?.ifBlank { null },
                referenceCode = referenceCode?.trim()?.ifBlank { null },
                contactPhone = contactPhone?.trim()?.ifBlank { null },
                lastDate = lastDate?.trim()?.ifBlank { null },
                nextDueDate = nextDueDate?.trim()?.ifBlank { null },
                notes = notes?.trim()?.ifBlank { null },
                serviceMileageKm = cleanMileage,
                serviceCost = cleanCost,
                serviceProvider = cleanProvider,
                invoiceNumber = cleanInvoiceNo,
                nextServiceKm = cleanNextKm,
                photoPath = nextPhotoPath,
                photoPendingUpload = nextPendingUpload,
                previousRemotePhotoPath = prevRemoteToDelete,
                isShared = isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            LogbookEntryEntity(
                id = entryId,
                householdId = householdId,
                ownerId = userId,
                category = category.trim().ifBlank { "home" },
                title = cleanTitle,
                subtitle = subtitle?.trim()?.ifBlank { null },
                referenceCode = referenceCode?.trim()?.ifBlank { null },
                contactPhone = contactPhone?.trim()?.ifBlank { null },
                lastDate = lastDate?.trim()?.ifBlank { null },
                nextDueDate = nextDueDate?.trim()?.ifBlank { null },
                notes = notes?.trim()?.ifBlank { null },
                serviceMileageKm = cleanMileage,
                serviceCost = cleanCost,
                serviceProvider = cleanProvider,
                invoiceNumber = cleanInvoiceNo,
                nextServiceKm = cleanNextKm,
                photoPath = nextPhotoPath,
                photoPendingUpload = nextPendingUpload,
                previousRemotePhotoPath = prevRemoteToDelete,
                isShared = isShared,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        householdDao.upsertLogbookEntry(entry)
        scope.launch { syncAll() }
        return entry
    }

    suspend fun upsertServiceDueCalendarReminder(entry: LogbookEntryEntity): CalendarEventEntity? {
        val dueIso = entry.nextDueDate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val dueDate = runCatching { LocalDate.parse(dueIso) }.getOrNull() ?: return null
        val isVehicle = entry.category.equals(LogbookCategory.VEHICLES.key, ignoreCase = true)

        val eventTitle = if (isVehicle) "${entry.title} — Service Due" else "${entry.title} Due"
        val legacyTitle = "${entry.title} Due"
        val location = entry.serviceProvider?.takeIf { it.isNotBlank() }
            ?: entry.subtitle?.takeIf { it.isNotBlank() }

        val notesText = buildList {
            if (isVehicle) {
                val kmPart = entry.nextServiceKm?.let { HouseholdHelpers.formatKm(it) }
                if (kmPart != null) {
                    add("Next service due at $kmPart or on $dueIso (whichever comes first).")
                } else {
                    add("12-month service due on $dueIso.")
                }
            }
            entry.lastDate?.takeIf { it.isNotBlank() }?.let { add("Previous service: $it") }
            entry.invoiceNumber?.takeIf { it.isNotBlank() }?.let { add("Invoice: $it") }
            entry.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString("\n").ifBlank { null }

        val defaultLead = prefs.defaultEventReminderMinutes.first()
        val reminderMinutes = if (defaultLead >= 0) defaultLead else 1440

        val zone = ZoneId.systemDefault()
        val activeEvents = organizerDao.observeActiveCalendarEvents().first()
        val existingMatch = activeEvents.firstOrNull { ev ->
            val evDate = runCatching { Instant.parse(ev.startAt).atZone(zone).toLocalDate() }.getOrNull()
            evDate == dueDate && (
                ev.title.equals(eventTitle, ignoreCase = true) ||
                    ev.title.equals(legacyTitle, ignoreCase = true)
                )
        }

        return saveCalendarEvent(
            existing = existingMatch,
            title = eventTitle,
            location = location,
            notes = notesText,
            date = dueDate,
            isAllDay = true,
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(10, 0),
            isShared = entry.isShared,
            assignedMemberIds = existingMatch?.assignedMemberIdsCsv
                ?.split(',')
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            colorHex = existingMatch?.colorHex,
            recurrenceRule = existingMatch?.recurrenceRule,
            reminderMinutesBefore = reminderMinutes
        )
    }

    suspend fun softDeleteLogbookEntry(entry: LogbookEntryEntity) {
        val now = Instant.now().toString()
        photoManager?.deleteLocalPhoto(entry.id)
        householdDao.upsertLogbookEntry(
            entry.copy(
                photoPendingUpload = false,
                previousRemotePhotoPath = entry.photoPath ?: entry.previousRemotePhotoPath,
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    suspend fun ensureLogbookPhotoFile(entry: LogbookEntryEntity): File? {
        val pm = photoManager ?: return null
        val local = pm.localFileFor(entry.id)
        if (local.exists() && local.length() > 0L) return local
        val remote = entry.photoPath?.takeIf { it.isNotBlank() } ?: return null
        return pm.ensureLocalPhotoDownloaded(entry.id, remote)
    }

    // --- Shared Family Pinboard ---

    suspend fun savePinboardNote(
        existingId: String? = null,
        category: String,
        title: String,
        body: String,
        copyValue: String?,
        isPinned: Boolean,
        colorHex: String,
        isShared: Boolean
    ): PinboardNoteEntity? {
        val userId = currentUserId() ?: return null
        val householdId = prefs.householdId.first()
            ?: if (networkMonitor.isOnline.value) resolveHouseholdId(userId) else null
        if (householdId.isNullOrBlank()) return null

        val cleanTitle = normalizeName(title)
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now().toString()
        val existing = existingId?.let { householdDao.getPinboardNoteById(it) }

        val note = if (existing != null) {
            existing.copy(
                category = category.trim().ifBlank { "General" },
                title = cleanTitle,
                body = body.trim(),
                copyValue = copyValue?.trim()?.ifBlank { null },
                isPinned = isPinned,
                colorHex = colorHex.ifBlank { "#0D9488" },
                isShared = isShared,
                updatedBy = userId,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        } else {
            PinboardNoteEntity(
                id = UUID.randomUUID().toString(),
                householdId = householdId,
                ownerId = userId,
                category = category.trim().ifBlank { "General" },
                title = cleanTitle,
                body = body.trim(),
                copyValue = copyValue?.trim()?.ifBlank { null },
                isPinned = isPinned,
                colorHex = colorHex.ifBlank { "#0D9488" },
                isShared = isShared,
                updatedBy = userId,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        }

        householdDao.upsertPinboardNote(note)
        scope.launch { syncAll() }
        return note
    }

    suspend fun togglePinboardPinned(note: PinboardNoteEntity) {
        val now = Instant.now().toString()
        householdDao.upsertPinboardNote(
            note.copy(
                isPinned = !note.isPinned,
                updatedBy = currentUserId(),
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        schedulePushPending()
    }

    suspend fun softDeletePinboardNote(note: PinboardNoteEntity) {
        val now = Instant.now().toString()
        householdDao.upsertPinboardNote(
            note.copy(
                updatedBy = currentUserId(),
                updatedAt = now,
                deletedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        scope.launch { syncAll() }
    }

    // --- Google Calendar Two-Way Sync (Phase 4B) ---

    suspend fun hasEnabledGoogleCalendars(): Boolean {
        if (prefs.userRole.first() == "kid") return false
        return householdDao.getCalendarSyncConfigsSnapshot().any { it.isEnabled }
    }

    suspend fun authorizeGoogleCalendar(): GoogleAuthOutcome {
        val ctx = appContext ?: return GoogleAuthOutcome.Failed("App context unavailable.")
        if (prefs.userRole.first() == "kid") {
            return GoogleAuthOutcome.Failed("Google Calendar Sync is not available in Kids' View.")
        }
        return googleAuthManager.authorize(ctx)
    }

    suspend fun onGoogleTokenObtained(
        accessToken: String,
        alsoSync: Boolean = true
    ): Result<GoogleSyncSummary> {
        val ctx = appContext
        if (prefs.userRole.first() == "kid") {
            return Result.failure(IllegalStateException("Google Calendar Sync is not available in Kids' View."))
        }
        val listResult = runCatching {
            googleSyncEngine.refreshCalendarList(accessToken)
        }
        if (listResult.isFailure) {
            val err = listResult.exceptionOrNull()
            if (err is GoogleAuthExpiredException && ctx != null) {
                googleAuthManager.clearCachedToken(ctx, accessToken)
                prefs.setGoogleCalendarNeedsReauth(true)
            }
            prefs.setGoogleCalendarLastError(err?.localizedMessage ?: "Failed to load Google Calendars")
            return Result.failure(err ?: IllegalStateException("Failed to load Google Calendars"))
        }
        return if (alsoSync) {
            syncGoogleCalendarsWithToken(accessToken)
        } else {
            Result.success(GoogleSyncSummary())
        }
    }

    suspend fun syncGoogleCalendarsWithToken(accessToken: String): Result<GoogleSyncSummary> {
        val ctx = appContext ?: return Result.failure(IllegalStateException("App context unavailable."))
        if (prefs.userRole.first() == "kid") {
            return Result.success(GoogleSyncSummary())
        }
        if (!networkMonitor.refresh()) {
            return Result.failure(IllegalStateException("No internet connection."))
        }
        val userId = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in to CartVR."))
        val householdId = prefs.householdId.first() ?: resolveHouseholdId(userId)
            ?: return Result.failure(IllegalStateException("Household not found."))

        return googleSyncMutex.withLock {
            try {
                val summary = googleSyncEngine.syncEnabledCalendars(accessToken, userId, householdId)
                rescheduleRemindersAsync()
                refreshWidgetsAsync()
                scope.launch { syncAll() }
                Result.success(summary)
            } catch (_: GoogleAuthExpiredException) {
                googleAuthManager.clearCachedToken(ctx, accessToken)
                when (val retryAuth = googleAuthManager.authorize(ctx)) {
                    is GoogleAuthOutcome.Authorized -> {
                        val retryResult = runCatching {
                            googleSyncEngine.syncEnabledCalendars(retryAuth.accessToken, userId, householdId)
                        }
                        retryResult.onSuccess {
                            rescheduleRemindersAsync()
                            refreshWidgetsAsync()
                            scope.launch { syncAll() }
                        }.onFailure { err ->
                            prefs.setGoogleCalendarLastError(err.localizedMessage ?: "Google Calendar sync failed")
                        }
                        retryResult
                    }
                    is GoogleAuthOutcome.NeedsConsent -> {
                        val msg = "Google asked you to re-confirm Calendar permission."
                        prefs.setGoogleCalendarNeedsReauth(true)
                        prefs.setGoogleCalendarLastError(msg)
                        Result.failure(GoogleAuthExpiredException(msg))
                    }
                    is GoogleAuthOutcome.Failed -> {
                        prefs.setGoogleCalendarLastError(retryAuth.message)
                        Result.failure(IllegalStateException(retryAuth.message))
                    }
                }
            } catch (err: Throwable) {
                if (err is CancellationException) throw err
                CrashLogger.recordNonFatal(ctx, "GoogleCalendarSync", err)
                prefs.setGoogleCalendarLastError(err.localizedMessage ?: "Google Calendar sync failed")
                Result.failure(err)
            }
        }
    }

    suspend fun syncGoogleCalendarsSilent(): Result<GoogleSyncSummary> {
        val ctx = appContext ?: return Result.success(GoogleSyncSummary())
        if (prefs.userRole.first() == "kid") return Result.success(GoogleSyncSummary())
        if (prefs.googleCalendarAccountEmail.first().isNullOrBlank() || prefs.googleCalendarNeedsReauth.first()) {
            return Result.success(GoogleSyncSummary())
        }
        if (!networkMonitor.refresh()) return Result.success(GoogleSyncSummary())
        if (currentUserId() == null) return Result.success(GoogleSyncSummary())
        if (householdDao.getCalendarSyncConfigsSnapshot().none { it.isEnabled }) {
            return Result.success(GoogleSyncSummary())
        }

        return when (val auth = googleAuthManager.authorize(ctx)) {
            is GoogleAuthOutcome.Authorized -> syncGoogleCalendarsWithToken(auth.accessToken)
            is GoogleAuthOutcome.NeedsConsent -> {
                val msg = "Google Calendar access needs confirmation. Tap Reconnect in Calendar Sync."
                prefs.setGoogleCalendarNeedsReauth(true)
                prefs.setGoogleCalendarLastError(msg)
                Result.failure(GoogleAuthExpiredException(msg))
            }
            is GoogleAuthOutcome.Failed -> {
                prefs.setGoogleCalendarLastError(auth.message)
                Result.failure(IllegalStateException(auth.message))
            }
        }
    }

    private suspend fun pushSingleGoogleEventSilent(event: CalendarEventEntity) {
        val ctx = appContext ?: return
        val calId = event.externalCalendarId ?: return
        if (prefs.userRole.first() == "kid" || !networkMonitor.refresh()) return
        val config = householdDao.getCalendarSyncConfigByExternalId(calId) ?: return
        if (!config.isEnabled || !config.twoWayPush) return

        googleSyncMutex.withLock {
            val auth = googleAuthManager.authorize(ctx)
            if (auth is GoogleAuthOutcome.Authorized) {
                runCatching {
                    googleSyncEngine.pushSingleEvent(auth.accessToken, event, config)
                }.onFailure { err ->
                    if (err is GoogleCalendarApiException && err.statusCode == 403) {
                        householdDao.upsertCalendarSyncConfig(config.copy(twoWayPush = false))
                    } else if (err is GoogleAuthExpiredException) {
                        googleAuthManager.clearCachedToken(ctx, auth.accessToken)
                        prefs.setGoogleCalendarNeedsReauth(true)
                    }
                }
            } else if (auth is GoogleAuthOutcome.NeedsConsent) {
                prefs.setGoogleCalendarNeedsReauth(true)
            }
        }
    }

    suspend fun updateCalendarSyncConfig(config: CalendarSyncConfigEntity) {
        val previous = householdDao.getCalendarSyncConfigByExternalId(config.externalCalendarId)
        householdDao.upsertCalendarSyncConfig(config)

        val userId = currentUserId()
        if (previous != null && previous.shareWithFamily != config.shareWithFamily && userId != null) {
            val existingEvents = organizerDao.getExternalCalendarEventsForCalendar(
                ownerId = userId,
                externalCalendarId = config.externalCalendarId,
                provider = GoogleCalendarSyncEngine.PROVIDER_GOOGLE
            )
            val now = Instant.now().toString()
            val updatedEvents = existingEvents
                .filter { it.deletedAt == null }
                .map { ev ->
                    ev.copy(
                        isShared = config.shareWithFamily,
                        assignedMemberIdsCsv = if (config.shareWithFamily) ev.assignedMemberIdsCsv else userId,
                        updatedBy = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING_UPSERT
                    )
                }
            if (updatedEvents.isNotEmpty()) {
                organizerDao.upsertCalendarEvents(updatedEvents)
                rescheduleRemindersAsync()
                refreshWidgetsAsync()
                scope.launch { syncAll() }
            }
        }

        if (config.isEnabled && previous?.isEnabled != true) {
            scope.launch { syncGoogleCalendarsSilent() }
        }
    }

    suspend fun disconnectGoogleCalendar(removeSyncedCopies: Boolean) {
        val ctx = appContext
        if (ctx != null) {
            val auth = googleAuthManager.authorize(ctx)
            if (auth is GoogleAuthOutcome.Authorized) {
                googleApiClient.revokeTokenBestEffort(auth.accessToken)
                googleAuthManager.clearCachedToken(ctx, auth.accessToken)
            }
        }
        householdDao.clearCalendarSyncConfigs()
        prefs.clearGoogleCalendarData()

        val userId = currentUserId()
        if (removeSyncedCopies && userId != null) {
            val syncedEvents = organizerDao.getActiveExternalCalendarEventsForOwner(
                ownerId = userId,
                provider = GoogleCalendarSyncEngine.PROVIDER_GOOGLE
            )
            if (syncedEvents.isNotEmpty()) {
                val now = Instant.now().toString()
                organizerDao.upsertCalendarEvents(
                    syncedEvents.map { ev ->
                        ev.copy(
                            externalEtag = GoogleCalendarSyncEngine.ETAG_DELETED,
                            updatedBy = userId,
                            updatedAt = now,
                            deletedAt = now,
                            syncStatus = SyncStatus.PENDING_DELETE
                        )
                    }
                )
                rescheduleRemindersAsync()
                refreshWidgetsAsync()
                scope.launch { syncAll() }
            }
        }
    }

    suspend fun extractRecipeWithAi(
        url: String?,
        text: String?,
        imageUris: List<Uri>,
        videoUri: Uri?,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>,
        onProgress: (String) -> Unit = {}
    ): RecipeAiOutcome {
        val cleanUrl = url?.trim()?.ifBlank { null }
        val cleanText = text?.trim()?.ifBlank { null }
        val ctx = appContext

        val imageParts = mutableListOf<AiMediaPartDto>()
        var audioPart: AiMediaPartDto? = null

        if (ctx != null && imageUris.isNotEmpty()) {
            onProgress("Preparing ${imageUris.size.coerceAtMost(4)} screenshot(s)…")
            val encodedImages = RecipeMediaExtractor.prepareImagesForAi(ctx, imageUris)
            for (img in encodedImages) {
                imageParts.add(AiMediaPartDto(img.mimeType, img.dataBase64))
            }
        }

        if (ctx != null && videoUri != null) {
            onProgress("Extracting video audio & keyframes…")
            val videoPayload = RecipeMediaExtractor.prepareVideoForAi(ctx, videoUri)
            val remainingSlots = (10 - imageParts.size).coerceAtLeast(0)
            for (frame in videoPayload.keyframes.take(remainingSlots)) {
                imageParts.add(AiMediaPartDto(frame.mimeType, frame.dataBase64))
            }
            videoPayload.audio?.let { audio ->
                audioPart = AiMediaPartDto(audio.mimeType, audio.dataBase64)
            }
        }

        val token = supabase.auth.currentSessionOrNull()?.accessToken
        var aiErrorMessage: String? = null

        if (networkMonitor.refresh() && !token.isNullOrBlank()) {
            onProgress("Gemini AI is extracting the recipe…")
            val request = RecipeAiRequestDto(
                url = cleanUrl,
                text = cleanText,
                images = imageParts,
                audio = audioPart,
                availableCategories = categories.map { it.name }.filter { it.isNotBlank() }
            )
            val aiResult = recipeAiClient.extractRecipe(
                accessToken = token,
                request = request,
                categories = categories,
                history = history
            )
            if (aiResult.isSuccess) {
                return aiResult.getOrThrow()
            } else {
                aiErrorMessage = aiResult.exceptionOrNull()?.message
            }
        } else if (!networkMonitor.isOnline.value) {
            aiErrorMessage = "No internet connection."
        } else {
            aiErrorMessage = "Sign in to your household account to use AI recipe extraction."
        }

        // Offline / fallback extraction for text or screenshots
        if (cleanText != null && !cleanText.matches(Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE))) {
            onProgress("Using offline recipe parser…")
            val draft = RecipeTextParser.parse(cleanText, categories, history)
            val note = aiErrorMessage?.let { "Offline parser used ($it)" } ?: "Offline parser used"
            return RecipeAiOutcome.Success(draft = draft, usedAi = false, infoBanner = note)
        }

        if (ctx != null && imageUris.isNotEmpty()) {
            onProgress("Reading screenshot text offline…")
            val ocrParts = mutableListOf<String>()
            for (uri in imageUris.take(4)) {
                val read = InvoiceTextRecognizer.readText(ctx, uri)
                if (!read.isNullOrBlank()) ocrParts.add(read)
            }
            val combinedOcr = ocrParts.joinToString("\n")
            if (combinedOcr.isNotBlank()) {
                val draft = RecipeTextParser.parse(combinedOcr, categories, history)
                val note = aiErrorMessage?.let { "Offline screenshot OCR used ($it)" } ?: "Offline screenshot OCR used"
                return RecipeAiOutcome.Success(draft = draft, usedAi = false, infoBanner = note)
            }
        }

        return RecipeAiOutcome.Failure(
            aiErrorMessage ?: "Couldn't extract recipe. Connect to the internet or paste the recipe text."
        )
    }
}
