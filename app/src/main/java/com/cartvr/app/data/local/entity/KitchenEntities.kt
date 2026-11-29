package com.cartvr.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "item_price_memory",
    indices = [Index(value = ["householdId", "normalizedName", "listKey"], unique = true)]
)
data class ItemPriceMemoryEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val normalizedName: String,
    val listKey: String = "*",
    val lastPrice: Double,
    val updatedBy: String? = null,
    val updatedAt: String,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "grocery_trips",
    indices = [
        Index("householdId"),
        Index("tripDate")
    ]
)
data class GroceryTripEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val listId: String? = null,
    val storeName: String,
    val totalAmount: Double,
    val itemCount: Int = 0,
    val tripDate: String,
    val notes: String? = null,
    val isShared: Boolean = true,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "pantry_items",
    indices = [
        Index("householdId"),
        Index("barcode")
    ]
)
data class PantryItemEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val name: String,
    val storageArea: String = "Pantry",
    val quantity: Double = 1.0,
    val unit: String? = null,
    val lowStockThreshold: Double? = null,
    val expiryDate: String? = null,
    val barcode: String? = null,
    val defaultListId: String? = null,
    val notes: String? = null,
    val isShared: Boolean = true,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "recipes",
    indices = [Index("householdId")]
)
data class RecipeEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val title: String,
    val category: String = "Quick Weeknight",
    val tagsCsv: String = "",
    val servings: Int = 4,
    val prepMinutes: Int = 15,
    val cookMinutes: Int = 30,
    val stepsJson: String = "[]",
    val notes: String? = null,
    val isShared: Boolean = true,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "recipe_ingredients",
    indices = [Index("recipeId")]
)
data class RecipeIngredientEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val householdId: String,
    val ownerId: String,
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val quantityText: String? = null,
    val categoryName: String? = null,
    val sortOrder: Int = 0,
    val isShared: Boolean = true,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)

@Entity(
    tableName = "meal_plan_entries",
    indices = [
        Index("householdId"),
        Index("planDate")
    ]
)
data class MealPlanEntryEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val ownerId: String,
    val planDate: String,
    val mealSlot: String = "dinner",
    val recipeId: String? = null,
    val customTitle: String? = null,
    val servingsOverride: Int? = null,
    val notes: String? = null,
    val isShared: Boolean = true,
    val updatedBy: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val syncStatus: String = SyncStatus.SYNCED
)
