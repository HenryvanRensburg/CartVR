package com.cartvr.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reusable_checklists",
    indices = [Index("householdId")]
)
data class ReusableChecklistEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val title: String,
    val category: String = "Holiday & Travel",
    val iconKey: String = "luggage",
    val notes: String? = null,
    val isShared: Boolean = true,
    val lastResetAt: String? = null,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "reusable_checklist_items",
    indices = [Index("checklistId")]
)
data class ReusableChecklistItemEntity(
    @PrimaryKey val id: String,
    val checklistId: String,
    val householdId: String,
    val ownerId: String,
    val sectionName: String? = null,
    val title: String,
    val quantity: String? = null,
    val isChecked: Boolean = false,
    val sortOrder: Int = 0,
    val isShared: Boolean = true,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "logbook_entries",
    indices = [Index("householdId")]
)
data class LogbookEntryEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val category: String = "home",
    val title: String,
    val subtitle: String? = null,
    val referenceCode: String? = null,
    val contactPhone: String? = null,
    val lastDate: String? = null,
    val nextDueDate: String? = null,
    val notes: String? = null,
    val serviceMileageKm: Int? = null,
    val serviceCost: Double? = null,
    val serviceProvider: String? = null,
    val invoiceNumber: String? = null,
    val nextServiceKm: Int? = null,
    val photoPath: String? = null,
    val photoPendingUpload: Boolean = false,
    val previousRemotePhotoPath: String? = null,
    val isShared: Boolean = true,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "pinboard_notes",
    indices = [Index("householdId")]
)
data class PinboardNoteEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val category: String = "General",
    val title: String,
    val body: String = "",
    val copyValue: String? = null,
    val isPinned: Boolean = false,
    val colorHex: String = "#0D9488",
    val isShared: Boolean = true,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "calendar_sync_configs",
    indices = [Index(value = ["accountEmail", "externalCalendarId"], unique = true)]
)
data class CalendarSyncConfigEntity(
    @PrimaryKey val id: String,
    val accountEmail: String,
    val externalCalendarId: String,
    val displayName: String,
    val colorHex: String = "#0D9488",
    val isEnabled: Boolean = false,
    val shareWithFamily: Boolean = false,
    val twoWayPush: Boolean = false,
    val syncToken: String? = null,
    val lastSyncedAt: String? = null
)
