package com.cartvr.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskListEntity
import com.cartvr.app.data.local.entity.TaskSubtaskEntity

@Database(
    entities = [
        ShoppingListEntity::class,
        ListMemberEntity::class,
        CategoryEntity::class,
        ShoppingItemEntity::class,
        RegularItemEntity::class,
        ItemHistoryEntity::class,
        HouseholdProfileEntity::class,
        TaskListEntity::class,
        TaskEntity::class,
        TaskSubtaskEntity::class,
        CalendarEventEntity::class,
        ProductBarcodeEntity::class,
        LoyaltyCardEntity::class,
        ItemPriceMemoryEntity::class,
        GroceryTripEntity::class,
        PantryItemEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        MealPlanEntryEntity::class,
        ReusableChecklistEntity::class,
        ReusableChecklistItemEntity::class,
        LogbookEntryEntity::class,
        PinboardNoteEntity::class,
        CalendarSyncConfigEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class CartVrDatabase : RoomDatabase() {
    abstract fun cartVrDao(): CartVrDao
    abstract fun organizerDao(): OrganizerDao
    abstract fun storeDao(): StoreDao
    abstract fun kitchenDao(): KitchenDao
    abstract fun householdDao(): HouseholdDao

    companion object {
        @Volatile
        private var INSTANCE: CartVrDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN updatedBy TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `household_profiles` (
                        `userId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `accentColor` TEXT NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_lists` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `defaultView` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_lists_householdId` ON `task_lists` (`householdId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasks` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `taskListId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `assignedTo` TEXT,
                        `title` TEXT NOT NULL,
                        `notes` TEXT,
                        `status` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `dueDate` TEXT,
                        `dueTime` TEXT,
                        `reminderMinutesBefore` INTEGER,
                        `recurrenceRule` TEXT,
                        `recurrenceSourceId` TEXT,
                        `completedAt` TEXT,
                        `updatedBy` TEXT,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_taskListId` ON `tasks` (`taskListId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_dueDate` ON `tasks` (`dueDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_assignedTo` ON `tasks` (`assignedTo`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_subtasks` (
                        `id` TEXT NOT NULL,
                        `taskId` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_subtasks_taskId` ON `task_subtasks` (`taskId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calendar_events` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `location` TEXT,
                        `notes` TEXT,
                        `startAt` TEXT NOT NULL,
                        `endAt` TEXT NOT NULL,
                        `isAllDay` INTEGER NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `assignedMemberIdsCsv` TEXT NOT NULL,
                        `colorHex` TEXT,
                        `recurrenceRule` TEXT,
                        `reminderMinutesBefore` INTEGER,
                        `externalProvider` TEXT,
                        `externalCalendarId` TEXT,
                        `externalEventId` TEXT,
                        `externalEtag` TEXT,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_householdId` ON `calendar_events` (`householdId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_startAt` ON `calendar_events` (`startAt`)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_barcodes` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `defaultQuantity` TEXT,
                        `categoryName` TEXT,
                        `brand` TEXT,
                        `source` TEXT NOT NULL,
                        `createdBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_product_barcodes_householdId_barcode` ON `product_barcodes` (`householdId`, `barcode`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loyalty_cards` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `storeName` TEXT NOT NULL,
                        `cardName` TEXT NOT NULL,
                        `cardNumber` TEXT NOT NULL,
                        `barcodeFormat` TEXT NOT NULL,
                        `accentColor` TEXT NOT NULL,
                        `notes` TEXT,
                        `linkedListId` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_cards_householdId` ON `loyalty_cards` (`householdId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_cards_linkedListId` ON `loyalty_cards` (`linkedListId`)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `product_barcodes` ADD COLUMN `lastPrice` REAL")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_price_memory` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `normalizedName` TEXT NOT NULL,
                        `listKey` TEXT NOT NULL,
                        `lastPrice` REAL NOT NULL,
                        `updatedBy` TEXT,
                        `updatedAt` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_price_memory_householdId_normalizedName_listKey` ON `item_price_memory` (`householdId`, `normalizedName`, `listKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grocery_trips` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `listId` TEXT,
                        `storeName` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `itemCount` INTEGER NOT NULL,
                        `tripDate` TEXT NOT NULL,
                        `notes` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_trips_householdId` ON `grocery_trips` (`householdId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_trips_tripDate` ON `grocery_trips` (`tripDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pantry_items` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `storageArea` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unit` TEXT,
                        `lowStockThreshold` REAL,
                        `expiryDate` TEXT,
                        `barcode` TEXT,
                        `defaultListId` TEXT,
                        `notes` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pantry_items_householdId` ON `pantry_items` (`householdId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pantry_items_barcode` ON `pantry_items` (`barcode`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recipes` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `tagsCsv` TEXT NOT NULL,
                        `servings` INTEGER NOT NULL,
                        `prepMinutes` INTEGER NOT NULL,
                        `cookMinutes` INTEGER NOT NULL,
                        `stepsJson` TEXT NOT NULL,
                        `notes` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_householdId` ON `recipes` (`householdId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recipe_ingredients` (
                        `id` TEXT NOT NULL,
                        `recipeId` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `quantity` REAL,
                        `unit` TEXT,
                        `quantityText` TEXT,
                        `categoryName` TEXT,
                        `sortOrder` INTEGER NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_ingredients_recipeId` ON `recipe_ingredients` (`recipeId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_plan_entries` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `planDate` TEXT NOT NULL,
                        `mealSlot` TEXT NOT NULL,
                        `recipeId` TEXT,
                        `customTitle` TEXT,
                        `servingsOverride` INTEGER,
                        `notes` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_plan_entries_householdId` ON `meal_plan_entries` (`householdId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_plan_entries_planDate` ON `meal_plan_entries` (`planDate`)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reusable_checklists` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `notes` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `lastResetAt` TEXT,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reusable_checklists_householdId` ON `reusable_checklists` (`householdId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reusable_checklist_items` (
                        `id` TEXT NOT NULL,
                        `checklistId` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `sectionName` TEXT,
                        `title` TEXT NOT NULL,
                        `quantity` TEXT,
                        `isChecked` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reusable_checklist_items_checklistId` ON `reusable_checklist_items` (`checklistId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `logbook_entries` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT,
                        `referenceCode` TEXT,
                        `contactPhone` TEXT,
                        `lastDate` TEXT,
                        `nextDueDate` TEXT,
                        `notes` TEXT,
                        `photoPath` TEXT,
                        `photoPendingUpload` INTEGER NOT NULL,
                        `previousRemotePhotoPath` TEXT,
                        `isShared` INTEGER NOT NULL,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_logbook_entries_householdId` ON `logbook_entries` (`householdId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pinboard_notes` (
                        `id` TEXT NOT NULL,
                        `householdId` TEXT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `copyValue` TEXT,
                        `isPinned` INTEGER NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `updatedBy` TEXT,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `deletedAt` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pinboard_notes_householdId` ON `pinboard_notes` (`householdId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calendar_sync_configs` (
                        `id` TEXT NOT NULL,
                        `accountEmail` TEXT NOT NULL,
                        `externalCalendarId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `shareWithFamily` INTEGER NOT NULL,
                        `twoWayPush` INTEGER NOT NULL,
                        `syncToken` TEXT,
                        `lastSyncedAt` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_calendar_sync_configs_accountEmail_externalCalendarId` ON `calendar_sync_configs` (`accountEmail`, `externalCalendarId`)")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE logbook_entries ADD COLUMN serviceMileageKm INTEGER")
                db.execSQL("ALTER TABLE logbook_entries ADD COLUMN serviceCost REAL")
                db.execSQL("ALTER TABLE logbook_entries ADD COLUMN serviceProvider TEXT")
                db.execSQL("ALTER TABLE logbook_entries ADD COLUMN invoiceNumber TEXT")
                db.execSQL("ALTER TABLE logbook_entries ADD COLUMN nextServiceKm INTEGER")
            }
        }

        fun getInstance(context: Context): CartVrDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CartVrDatabase::class.java,
                    "cartvr.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
