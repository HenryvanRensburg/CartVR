package com.cartvr.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.cartvr.app.data.local.entity.CalendarSyncConfigEntity
import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.data.local.entity.PinboardNoteEntity
import com.cartvr.app.data.local.entity.ReusableChecklistEntity
import com.cartvr.app.data.local.entity.ReusableChecklistItemEntity
import com.cartvr.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface HouseholdDao {

    // --- Reusable Checklists ---
    @Query("SELECT * FROM reusable_checklists WHERE deletedAt IS NULL ORDER BY title COLLATE NOCASE ASC")
    fun observeActiveChecklists(): Flow<List<ReusableChecklistEntity>>

    @Query("SELECT * FROM reusable_checklists WHERE id = :id LIMIT 1")
    suspend fun getChecklistById(id: String): ReusableChecklistEntity?

    @Query("SELECT * FROM reusable_checklists WHERE syncStatus != :synced")
    suspend fun getPendingChecklists(synced: String = SyncStatus.SYNCED): List<ReusableChecklistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklist(checklist: ReusableChecklistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklists(checklists: List<ReusableChecklistEntity>)

    @Query("DELETE FROM reusable_checklists WHERE id = :id")
    suspend fun hardDeleteChecklist(id: String)

    @Query("DELETE FROM reusable_checklists WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedChecklists(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM reusable_checklists WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedChecklistsNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    // --- Reusable Checklist Items ---
    @Query("SELECT * FROM reusable_checklist_items WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeActiveChecklistItems(): Flow<List<ReusableChecklistItemEntity>>

    @Query("SELECT * FROM reusable_checklist_items WHERE checklistId = :checklistId AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getActiveItemsForChecklist(checklistId: String): List<ReusableChecklistItemEntity>

    @Query("SELECT * FROM reusable_checklist_items WHERE id = :id LIMIT 1")
    suspend fun getChecklistItemById(id: String): ReusableChecklistItemEntity?

    @Query("SELECT * FROM reusable_checklist_items WHERE syncStatus != :synced")
    suspend fun getPendingChecklistItems(synced: String = SyncStatus.SYNCED): List<ReusableChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItem(item: ReusableChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItems(items: List<ReusableChecklistItemEntity>)

    @Query("UPDATE reusable_checklist_items SET isShared = :isShared, updatedAt = :updatedAt, syncStatus = :pending WHERE checklistId = :checklistId AND isShared != :isShared")
    suspend fun updateChecklistItemsShared(
        checklistId: String,
        isShared: Boolean,
        updatedAt: String,
        pending: String = SyncStatus.PENDING_UPSERT
    )

    @Query("DELETE FROM reusable_checklist_items WHERE checklistId = :checklistId")
    suspend fun deleteItemsByChecklistId(checklistId: String)

    @Query("DELETE FROM reusable_checklist_items WHERE id = :id")
    suspend fun hardDeleteChecklistItem(id: String)

    @Query("DELETE FROM reusable_checklist_items WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedChecklistItems(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM reusable_checklist_items WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedChecklistItemsNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    // --- Logbook Entries ---
    @Query("SELECT * FROM logbook_entries WHERE deletedAt IS NULL ORDER BY category ASC, title COLLATE NOCASE ASC")
    fun observeActiveLogbookEntries(): Flow<List<LogbookEntryEntity>>

    @Query("SELECT * FROM logbook_entries WHERE id = :id LIMIT 1")
    suspend fun getLogbookEntryById(id: String): LogbookEntryEntity?

    @Query("SELECT * FROM logbook_entries WHERE syncStatus != :synced OR photoPendingUpload = 1 OR previousRemotePhotoPath IS NOT NULL")
    suspend fun getPendingLogbookEntries(synced: String = SyncStatus.SYNCED): List<LogbookEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogbookEntry(entry: LogbookEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogbookEntries(entries: List<LogbookEntryEntity>)

    @Query("DELETE FROM logbook_entries WHERE id = :id")
    suspend fun hardDeleteLogbookEntry(id: String)

    @Query("DELETE FROM logbook_entries WHERE syncStatus = :synced AND photoPendingUpload = 0 AND previousRemotePhotoPath IS NULL")
    suspend fun pruneAllSyncedLogbookEntries(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM logbook_entries WHERE syncStatus = :synced AND photoPendingUpload = 0 AND previousRemotePhotoPath IS NULL AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedLogbookEntriesNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM logbook_entries")
    suspend fun clearLogbookEntries()

    // --- Pinboard Notes ---
    @Query("SELECT * FROM pinboard_notes WHERE deletedAt IS NULL ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActivePinboardNotes(): Flow<List<PinboardNoteEntity>>

    @Query("SELECT * FROM pinboard_notes WHERE id = :id LIMIT 1")
    suspend fun getPinboardNoteById(id: String): PinboardNoteEntity?

    @Query("SELECT * FROM pinboard_notes WHERE syncStatus != :synced")
    suspend fun getPendingPinboardNotes(synced: String = SyncStatus.SYNCED): List<PinboardNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPinboardNote(note: PinboardNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPinboardNotes(notes: List<PinboardNoteEntity>)

    @Query("DELETE FROM pinboard_notes WHERE id = :id")
    suspend fun hardDeletePinboardNote(id: String)

    @Query("DELETE FROM pinboard_notes WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedPinboardNotes(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM pinboard_notes WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedPinboardNotesNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM pinboard_notes")
    suspend fun clearPinboardNotes()

    // --- Calendar Sync Configs (Phase 4B local storage) ---
    @Query("SELECT * FROM calendar_sync_configs ORDER BY displayName COLLATE NOCASE ASC")
    fun observeCalendarSyncConfigs(): Flow<List<CalendarSyncConfigEntity>>

    @Query("SELECT * FROM calendar_sync_configs ORDER BY displayName COLLATE NOCASE ASC")
    suspend fun getCalendarSyncConfigsSnapshot(): List<CalendarSyncConfigEntity>

    @Query("SELECT * FROM calendar_sync_configs WHERE externalCalendarId = :externalCalendarId LIMIT 1")
    suspend fun getCalendarSyncConfigByExternalId(externalCalendarId: String): CalendarSyncConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarSyncConfig(config: CalendarSyncConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarSyncConfigs(configs: List<CalendarSyncConfigEntity>)

    @Query("DELETE FROM calendar_sync_configs WHERE id = :id")
    suspend fun deleteCalendarSyncConfig(id: String)

    @Query("DELETE FROM calendar_sync_configs")
    suspend fun clearCalendarSyncConfigs()

    // --- Sign-out Cleanup ---
    @Query("DELETE FROM reusable_checklist_items")
    suspend fun clearChecklistItems()

    @Query("DELETE FROM reusable_checklists")
    suspend fun clearChecklists()

    @Transaction
    suspend fun clearAll() {
        clearChecklistItems()
        clearChecklists()
        clearLogbookEntries()
        clearPinboardNotes()
        clearCalendarSyncConfigs()
    }
}
