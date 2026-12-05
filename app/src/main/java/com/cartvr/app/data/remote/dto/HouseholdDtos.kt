package com.cartvr.app.data.remote.dto

import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.data.local.entity.PinboardNoteEntity
import com.cartvr.app.data.local.entity.ReusableChecklistEntity
import com.cartvr.app.data.local.entity.ReusableChecklistItemEntity
import com.cartvr.app.data.local.entity.SyncStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ReusableChecklistDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val category: String = "Holiday & Travel",
    @SerialName("icon_key") val iconKey: String = "luggage",
    val notes: String? = null,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("last_reset_at") val lastResetAt: String? = null,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class ReusableChecklistItemDto(
    val id: String,
    @SerialName("checklist_id") val checklistId: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("section_name") val sectionName: String? = null,
    val title: String,
    val quantity: String? = null,
    @SerialName("is_checked") val isChecked: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class LogbookEntryDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    val category: String = "home",
    val title: String,
    val subtitle: String? = null,
    @SerialName("reference_code") val referenceCode: String? = null,
    @SerialName("contact_phone") val contactPhone: String? = null,
    @SerialName("last_date") val lastDate: String? = null,
    @SerialName("next_due_date") val nextDueDate: String? = null,
    val notes: String? = null,
    @SerialName("service_mileage_km") val serviceMileageKm: Int? = null,
    @SerialName("service_cost") val serviceCost: Double? = null,
    @SerialName("service_provider") val serviceProvider: String? = null,
    @SerialName("invoice_number") val invoiceNumber: String? = null,
    @SerialName("next_service_km") val nextServiceKm: Int? = null,
    @SerialName("photo_path") val photoPath: String? = null,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class PinboardNoteDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    val category: String = "General",
    val title: String,
    val body: String = "",
    @SerialName("copy_value") val copyValue: String? = null,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("color_hex") val colorHex: String = "#0D9488",
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

fun ReusableChecklistDto.toEntity() = ReusableChecklistEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    title = title,
    category = category,
    iconKey = iconKey,
    notes = notes,
    isShared = isShared,
    lastResetAt = lastResetAt,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun ReusableChecklistEntity.toDto() = ReusableChecklistDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    title = title,
    category = category,
    iconKey = iconKey,
    notes = notes,
    isShared = isShared,
    lastResetAt = lastResetAt,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun ReusableChecklistItemDto.toEntity() = ReusableChecklistItemEntity(
    id = id,
    checklistId = checklistId,
    householdId = householdId,
    ownerId = ownerId,
    sectionName = sectionName,
    title = title,
    quantity = quantity,
    isChecked = isChecked,
    sortOrder = sortOrder,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun ReusableChecklistItemEntity.toDto() = ReusableChecklistItemDto(
    id = id,
    checklistId = checklistId,
    householdId = householdId,
    ownerId = ownerId,
    sectionName = sectionName,
    title = title,
    quantity = quantity,
    isChecked = isChecked,
    sortOrder = sortOrder,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun LogbookEntryDto.toEntity(
    photoPendingUpload: Boolean = false,
    previousRemotePhotoPath: String? = null
) = LogbookEntryEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    category = category,
    title = title,
    subtitle = subtitle,
    referenceCode = referenceCode,
    contactPhone = contactPhone,
    lastDate = lastDate,
    nextDueDate = nextDueDate,
    notes = notes,
    serviceMileageKm = serviceMileageKm,
    serviceCost = serviceCost,
    serviceProvider = serviceProvider,
    invoiceNumber = invoiceNumber,
    nextServiceKm = nextServiceKm,
    photoPath = photoPath,
    photoPendingUpload = photoPendingUpload,
    previousRemotePhotoPath = previousRemotePhotoPath,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun LogbookEntryEntity.toDto() = LogbookEntryDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    category = category,
    title = title,
    subtitle = subtitle,
    referenceCode = referenceCode,
    contactPhone = contactPhone,
    lastDate = lastDate,
    nextDueDate = nextDueDate,
    notes = notes,
    serviceMileageKm = serviceMileageKm,
    serviceCost = serviceCost,
    serviceProvider = serviceProvider,
    invoiceNumber = invoiceNumber,
    nextServiceKm = nextServiceKm,
    photoPath = photoPath,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun PinboardNoteDto.toEntity() = PinboardNoteEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    category = category,
    title = title,
    body = body,
    copyValue = copyValue,
    isPinned = isPinned,
    colorHex = colorHex,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun PinboardNoteEntity.toDto() = PinboardNoteDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    category = category,
    title = title,
    body = body,
    copyValue = copyValue,
    isPinned = isPinned,
    colorHex = colorHex,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)
