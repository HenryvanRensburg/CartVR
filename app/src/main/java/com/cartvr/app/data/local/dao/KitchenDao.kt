package com.cartvr.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.cartvr.app.data.local.entity.GroceryTripEntity
import com.cartvr.app.data.local.entity.ItemPriceMemoryEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface KitchenDao {

    // --- Item Price Memory ---
    @Query("SELECT * FROM item_price_memory")
    fun observeAllPriceMemory(): Flow<List<ItemPriceMemoryEntity>>

    @Query(
        """
        SELECT * FROM item_price_memory
        WHERE householdId = :householdId AND normalizedName = :normalizedName AND listKey = :listKey
        LIMIT 1
        """
    )
    suspend fun findPriceMemory(
        householdId: String,
        normalizedName: String,
        listKey: String
    ): ItemPriceMemoryEntity?

    @Query("SELECT * FROM item_price_memory WHERE syncStatus != :synced")
    suspend fun getPendingPriceMemory(synced: String = SyncStatus.SYNCED): List<ItemPriceMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPriceMemory(entry: ItemPriceMemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPriceMemories(entries: List<ItemPriceMemoryEntity>)

    @Query("DELETE FROM item_price_memory WHERE id = :id")
    suspend fun hardDeletePriceMemory(id: String)

    @Query("DELETE FROM item_price_memory WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedPriceMemory(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM item_price_memory WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedPriceMemoryNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    // --- Grocery Trips ---
    @Query("SELECT * FROM grocery_trips WHERE deletedAt IS NULL ORDER BY tripDate DESC, createdAt DESC")
    fun observeActiveGroceryTrips(): Flow<List<GroceryTripEntity>>

    @Query("SELECT * FROM grocery_trips WHERE syncStatus != :synced")
    suspend fun getPendingGroceryTrips(synced: String = SyncStatus.SYNCED): List<GroceryTripEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroceryTrip(trip: GroceryTripEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroceryTrips(trips: List<GroceryTripEntity>)

    @Query("DELETE FROM grocery_trips WHERE id = :id")
    suspend fun hardDeleteGroceryTrip(id: String)

    @Query("DELETE FROM grocery_trips WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedGroceryTrips(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM grocery_trips WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedGroceryTripsNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    // --- Pantry Items ---
    @Query("SELECT * FROM pantry_items WHERE deletedAt IS NULL ORDER BY storageArea ASC, name COLLATE NOCASE ASC")
    fun observeActivePantryItems(): Flow<List<PantryItemEntity>>

    @Query("SELECT * FROM pantry_items WHERE id = :id LIMIT 1")
    suspend fun getPantryItemById(id: String): PantryItemEntity?

    @Query("SELECT * FROM pantry_items WHERE deletedAt IS NULL AND barcode = :barcode LIMIT 1")
    suspend fun findPantryItemByBarcode(barcode: String): PantryItemEntity?

    @Query("SELECT * FROM pantry_items WHERE deletedAt IS NULL")
    suspend fun getActivePantryItemsSnapshot(): List<PantryItemEntity>

    @Query("SELECT * FROM pantry_items WHERE syncStatus != :synced")
    suspend fun getPendingPantryItems(synced: String = SyncStatus.SYNCED): List<PantryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPantryItem(item: PantryItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPantryItems(items: List<PantryItemEntity>)

    @Query("DELETE FROM pantry_items WHERE id = :id")
    suspend fun hardDeletePantryItem(id: String)

    @Query("DELETE FROM pantry_items WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedPantryItems(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM pantry_items WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedPantryItemsNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    // --- Recipes, Ingredients & Meal Plans (Phase 3B Foundation) ---
    @Query("SELECT * FROM recipes WHERE deletedAt IS NULL ORDER BY title COLLATE NOCASE ASC")
    fun observeActiveRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    suspend fun getRecipeById(id: String): RecipeEntity?

    @Query("SELECT * FROM recipes WHERE syncStatus != :synced")
    suspend fun getPendingRecipes(synced: String = SyncStatus.SYNCED): List<RecipeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipe(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipes(recipes: List<RecipeEntity>)

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun hardDeleteRecipe(id: String)

    @Query("DELETE FROM recipes WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedRecipes(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM recipes WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedRecipesNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    @Query("SELECT * FROM recipe_ingredients WHERE deletedAt IS NULL ORDER BY sortOrder ASC")
    fun observeActiveRecipeIngredients(): Flow<List<RecipeIngredientEntity>>

    @Query("SELECT * FROM recipe_ingredients WHERE recipeId = :recipeId AND deletedAt IS NULL ORDER BY sortOrder ASC")
    suspend fun getActiveIngredientsForRecipe(recipeId: String): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_ingredients WHERE syncStatus != :synced")
    suspend fun getPendingRecipeIngredients(synced: String = SyncStatus.SYNCED): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipeIngredient(ingredient: RecipeIngredientEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipeIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("UPDATE recipe_ingredients SET isShared = :isShared, updatedAt = :updatedAt, syncStatus = :pending WHERE recipeId = :recipeId AND isShared != :isShared")
    suspend fun updateIngredientsSharedForRecipe(
        recipeId: String,
        isShared: Boolean,
        updatedAt: String,
        pending: String = SyncStatus.PENDING_UPSERT
    )

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsByRecipeId(recipeId: String)

    @Query("DELETE FROM recipe_ingredients WHERE id = :id")
    suspend fun hardDeleteRecipeIngredient(id: String)

    @Query("DELETE FROM recipe_ingredients WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedRecipeIngredients(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM recipe_ingredients WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedRecipeIngredientsNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    @Query("SELECT * FROM meal_plan_entries WHERE deletedAt IS NULL ORDER BY planDate ASC")
    fun observeActiveMealPlanEntries(): Flow<List<MealPlanEntryEntity>>

    @Query("SELECT * FROM meal_plan_entries WHERE syncStatus != :synced")
    suspend fun getPendingMealPlanEntries(synced: String = SyncStatus.SYNCED): List<MealPlanEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMealPlanEntry(entry: MealPlanEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMealPlanEntries(entries: List<MealPlanEntryEntity>)

    @Query("DELETE FROM meal_plan_entries WHERE id = :id")
    suspend fun hardDeleteMealPlanEntry(id: String)

    @Query("DELETE FROM meal_plan_entries WHERE syncStatus = :synced")
    suspend fun pruneAllSyncedMealPlanEntries(synced: String = SyncStatus.SYNCED)

    @Query("DELETE FROM meal_plan_entries WHERE syncStatus = :synced AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedMealPlanEntriesNotIn(activeIds: List<String>, synced: String = SyncStatus.SYNCED)

    // --- Cleanup ---
    @Query("DELETE FROM item_price_memory")
    suspend fun clearPriceMemory()

    @Query("DELETE FROM grocery_trips")
    suspend fun clearGroceryTrips()

    @Query("DELETE FROM pantry_items")
    suspend fun clearPantryItems()

    @Query("DELETE FROM recipe_ingredients")
    suspend fun clearRecipeIngredients()

    @Query("DELETE FROM recipes")
    suspend fun clearRecipes()

    @Query("DELETE FROM meal_plan_entries")
    suspend fun clearMealPlanEntries()

    @Transaction
    suspend fun clearAll() {
        clearPriceMemory()
        clearGroceryTrips()
        clearPantryItems()
        clearRecipeIngredients()
        clearRecipes()
        clearMealPlanEntries()
    }
}
