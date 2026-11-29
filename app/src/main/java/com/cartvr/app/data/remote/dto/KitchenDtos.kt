package com.cartvr.app.data.remote.dto

import com.cartvr.app.data.local.entity.GroceryTripEntity
import com.cartvr.app.data.local.entity.ItemPriceMemoryEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.data.local.entity.SyncStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HouseholdBudgetDto(
    val id: String,
    val name: String = "Our Family",
    @SerialName("monthly_grocery_budget") val monthlyGroceryBudget: Double? = null
)

@Serializable
data class ItemPriceMemoryDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("normalized_name") val normalizedName: String,
    @SerialName("list_key") val listKey: String = "*",
    @SerialName("last_price") val lastPrice: Double,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("updated_at") val updatedAt: String
)

@Serializable
data class GroceryTripDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("list_id") val listId: String? = null,
    @SerialName("store_name") val storeName: String,
    @SerialName("total_amount") val totalAmount: Double,
    @SerialName("item_count") val itemCount: Int = 0,
    @SerialName("trip_date") val tripDate: String,
    val notes: String? = null,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class PantryItemDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    @SerialName("storage_area") val storageArea: String = "Pantry",
    val quantity: Double = 1.0,
    val unit: String? = null,
    @SerialName("low_stock_threshold") val lowStockThreshold: Double? = null,
    @SerialName("expiry_date") val expiryDate: String? = null,
    val barcode: String? = null,
    @SerialName("default_list_id") val defaultListId: String? = null,
    val notes: String? = null,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class RecipeDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val category: String = "Quick Weeknight",
    @SerialName("tags_csv") val tagsCsv: String = "",
    val servings: Int = 4,
    @SerialName("prep_minutes") val prepMinutes: Int = 15,
    @SerialName("cook_minutes") val cookMinutes: Int = 30,
    @SerialName("steps_json") val stepsJson: String = "[]",
    val notes: String? = null,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class RecipeIngredientDto(
    val id: String,
    @SerialName("recipe_id") val recipeId: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
    @SerialName("quantity_text") val quantityText: String? = null,
    @SerialName("category_name") val categoryName: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class MealPlanEntryDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("plan_date") val planDate: String,
    @SerialName("meal_slot") val mealSlot: String = "dinner",
    @SerialName("recipe_id") val recipeId: String? = null,
    @SerialName("custom_title") val customTitle: String? = null,
    @SerialName("servings_override") val servingsOverride: Int? = null,
    val notes: String? = null,
    @SerialName("is_shared") val isShared: Boolean = true,
    @SerialName("updated_by") val updatedBy: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

fun ItemPriceMemoryDto.toEntity() = ItemPriceMemoryEntity(
    id = id,
    householdId = householdId,
    normalizedName = normalizedName,
    listKey = listKey,
    lastPrice = lastPrice,
    updatedBy = updatedBy,
    updatedAt = updatedAt,
    syncStatus = SyncStatus.SYNCED
)

fun ItemPriceMemoryEntity.toDto() = ItemPriceMemoryDto(
    id = id,
    householdId = householdId,
    normalizedName = normalizedName,
    listKey = listKey,
    lastPrice = lastPrice,
    updatedBy = updatedBy,
    updatedAt = updatedAt
)

fun GroceryTripDto.toEntity() = GroceryTripEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    listId = listId,
    storeName = storeName,
    totalAmount = totalAmount,
    itemCount = itemCount,
    tripDate = tripDate,
    notes = notes,
    isShared = isShared,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun GroceryTripEntity.toDto() = GroceryTripDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    listId = listId,
    storeName = storeName,
    totalAmount = totalAmount,
    itemCount = itemCount,
    tripDate = tripDate,
    notes = notes,
    isShared = isShared,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun PantryItemDto.toEntity() = PantryItemEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    name = name,
    storageArea = storageArea,
    quantity = quantity,
    unit = unit,
    lowStockThreshold = lowStockThreshold,
    expiryDate = expiryDate,
    barcode = barcode,
    defaultListId = defaultListId,
    notes = notes,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun PantryItemEntity.toDto() = PantryItemDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    name = name,
    storageArea = storageArea,
    quantity = quantity,
    unit = unit,
    lowStockThreshold = lowStockThreshold,
    expiryDate = expiryDate,
    barcode = barcode,
    defaultListId = defaultListId,
    notes = notes,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun RecipeDto.toEntity() = RecipeEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    title = title,
    category = category,
    tagsCsv = tagsCsv,
    servings = servings,
    prepMinutes = prepMinutes,
    cookMinutes = cookMinutes,
    stepsJson = stepsJson,
    notes = notes,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun RecipeEntity.toDto() = RecipeDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    title = title,
    category = category,
    tagsCsv = tagsCsv,
    servings = servings,
    prepMinutes = prepMinutes,
    cookMinutes = cookMinutes,
    stepsJson = stepsJson,
    notes = notes,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun RecipeIngredientDto.toEntity() = RecipeIngredientEntity(
    id = id,
    recipeId = recipeId,
    householdId = householdId,
    ownerId = ownerId,
    name = name,
    quantity = quantity,
    unit = unit,
    quantityText = quantityText,
    categoryName = categoryName,
    sortOrder = sortOrder,
    isShared = isShared,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun RecipeIngredientEntity.toDto() = RecipeIngredientDto(
    id = id,
    recipeId = recipeId,
    householdId = householdId,
    ownerId = ownerId,
    name = name,
    quantity = quantity,
    unit = unit,
    quantityText = quantityText,
    categoryName = categoryName,
    sortOrder = sortOrder,
    isShared = isShared,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun MealPlanEntryDto.toEntity() = MealPlanEntryEntity(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    planDate = planDate,
    mealSlot = mealSlot,
    recipeId = recipeId,
    customTitle = customTitle,
    servingsOverride = servingsOverride,
    notes = notes,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    syncStatus = SyncStatus.SYNCED
)

fun MealPlanEntryEntity.toDto() = MealPlanEntryDto(
    id = id,
    householdId = householdId,
    ownerId = ownerId,
    planDate = planDate,
    mealSlot = mealSlot,
    recipeId = recipeId,
    customTitle = customTitle,
    servingsOverride = servingsOverride,
    notes = notes,
    isShared = isShared,
    updatedBy = updatedBy,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)
