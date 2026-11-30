package com.cartvr.app.ui.shopping

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.GroceryTripEntity
import com.cartvr.app.data.local.entity.ListMemberEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.data.local.entity.RegularItemEntity
import com.cartvr.app.data.local.entity.ShoppingItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.preferences.ThemeMode
import com.cartvr.app.data.sync.SyncState
import com.cartvr.app.domain.MealSlot
import com.cartvr.app.domain.ZarMoney
import com.cartvr.app.ui.components.SyncStatusPill
import com.cartvr.app.ui.dashboard.DashboardScreen
import com.cartvr.app.ui.meals.MealsHubScreen
import com.cartvr.app.ui.pantry.PantryScreen
import com.cartvr.app.ui.regulars.RegularsScreen
import java.time.LocalDate
import java.time.YearMonth

enum class ShoppingSubTab(val label: String) {
    LISTS("Lists"),
    REGULARS("Regulars"),
    PANTRY("Pantry"),
    MEALS("Meals")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingHubScreen(
    selectedSubTab: ShoppingSubTab,
    onSubTabSelected: (ShoppingSubTab) -> Unit,
    displayName: String,
    currentUserId: String?,
    isAdmin: Boolean,
    syncState: SyncState,
    themeMode: ThemeMode,
    lists: List<ShoppingListEntity>,
    listMembers: List<ListMemberEntity>,
    allItems: List<ShoppingItemEntity>,
    regulars: List<RegularItemEntity>,
    categories: List<CategoryEntity>,
    pantryItems: List<PantryItemEntity> = emptyList(),
    groceryTrips: List<GroceryTripEntity> = emptyList(),
    monthlyBudget: Double? = null,
    showItemPrices: Boolean = true,
    onToggleTheme: (Boolean) -> Unit,
    onSyncClick: () -> Unit,
    onOpenJoinDialog: () -> Unit,
    onOpenLoyaltyWallet: () -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onOpenPasteImport: () -> Unit = {},
    onOpenBudget: () -> Unit = {},
    onListClick: (ShoppingListEntity) -> Unit,
    onEditList: (ShoppingListEntity) -> Unit,
    onShareList: (ShoppingListEntity) -> Unit,
    onMakePrivate: (ShoppingListEntity) -> Unit,
    onDeleteList: (ShoppingListEntity) -> Unit,
    onLeaveList: (ShoppingListEntity) -> Unit,
    onAddRegularToList: (RegularItemEntity) -> Unit,
    onSaveRegular: (name: String, qty: String?, listId: String?, categoryId: String?, existingId: String?) -> Unit,
    onDeleteRegular: (RegularItemEntity) -> Unit,
    onPantryScanIn: () -> Unit = {},
    onPantryScanOut: () -> Unit = {},
    onPantryAddManual: () -> Unit = {},
    onPantryEditItem: (PantryItemEntity) -> Unit = {},
    onPantryAdjustQuantity: (PantryItemEntity, Double) -> Unit = { _, _ -> },
    onPantryAddToShoppingList: (PantryItemEntity) -> Unit = {},
    recipes: List<RecipeEntity> = emptyList(),
    recipeIngredients: List<RecipeIngredientEntity> = emptyList(),
    mealPlanEntries: List<MealPlanEntryEntity> = emptyList(),
    onOpenRecipe: (RecipeEntity) -> Unit = {},
    onCreateRecipe: () -> Unit = {},
    onImportRecipe: () -> Unit = {},
    onPlanRecipe: (RecipeEntity) -> Unit = {},
    onAddMealSlot: (LocalDate, MealSlot) -> Unit = { _, _ -> },
    onEditMealSlot: (MealPlanEntryEntity) -> Unit = {},
    onShopWeek: (LocalDate) -> Unit = {}
) {
    val isCurrentlyDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val currentMonthPrefix = remember { YearMonth.now().toString() }
    val monthSpent = remember(groceryTrips, currentMonthPrefix) {
        ZarMoney.sumZar(
            groceryTrips
                .filter { it.tripDate.startsWith(currentMonthPrefix) }
                .map { it.totalAmount }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Shared Shopping Hub Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = "Shopping",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (selectedSubTab) {
                        ShoppingSubTab.LISTS -> "Your shopping lists"
                        ShoppingSubTab.REGULARS -> "Household regular staples"
                        ShoppingSubTab.PANTRY -> "Freezer & pantry inventory"
                        ShoppingSubTab.MEALS -> "Weekly meals & family recipes"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SyncStatusPill(syncState = syncState, onClick = onSyncClick)
                IconButton(onClick = { onToggleTheme(isCurrentlyDark) }) {
                    Icon(
                        imageVector = if (isCurrentlyDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle theme",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Quick-Tools Pill Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShoppingQuickActionPill(
                icon = Icons.Rounded.QrCodeScanner,
                label = "Scan",
                onClick = onOpenBarcodeScanner
            )
            ShoppingQuickActionPill(
                icon = Icons.Rounded.ContentPaste,
                label = "Import",
                onClick = onOpenPasteImport
            )
            ShoppingQuickActionPill(
                icon = Icons.Rounded.CreditCard,
                label = "Cards",
                onClick = onOpenLoyaltyWallet
            )
            if (selectedSubTab == ShoppingSubTab.LISTS) {
                ShoppingQuickActionPill(
                    icon = Icons.Rounded.GroupAdd,
                    label = "Join",
                    onClick = onOpenJoinDialog
                )
            }
        }

        // Top Lists | Regulars | Pantry Tabs
        SecondaryTabRow(
            selectedTabIndex = ShoppingSubTab.entries.indexOf(selectedSubTab),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
        ) {
            ShoppingSubTab.entries.forEach { subTab ->
                Tab(
                    selected = selectedSubTab == subTab,
                    onClick = { onSubTabSelected(subTab) },
                    text = {
                        Text(
                            text = subTab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        when (selectedSubTab) {
            ShoppingSubTab.LISTS -> {
                if (showItemPrices) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenBudget),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Monthly Spend",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    val subtitle = monthlyBudget?.let {
                                        "Target: ${ZarMoney.formatZar(it)}"
                                    } ?: "Tap to log slips or set a budget"
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ZarMoney.formatZar(monthSpent, alwaysShowCents = true),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                DashboardScreen(
                    displayName = displayName,
                    currentUserId = currentUserId,
                    syncState = syncState,
                    themeMode = themeMode,
                    lists = lists,
                    listMembers = listMembers,
                    allItems = allItems,
                    onToggleTheme = onToggleTheme,
                    onSyncClick = onSyncClick,
                    onOpenJoinDialog = onOpenJoinDialog,
                    onListClick = onListClick,
                    onEditList = onEditList,
                    onShareList = onShareList,
                    onMakePrivate = onMakePrivate,
                    onDeleteList = onDeleteList,
                    onLeaveList = onLeaveList,
                    embeddedInShoppingHub = true
                )
            }

            ShoppingSubTab.REGULARS -> {
                RegularsScreen(
                    regulars = regulars,
                    lists = lists,
                    allItems = allItems,
                    categories = categories,
                    isAdmin = isAdmin,
                    onAddToShoppingList = onAddRegularToList,
                    onSaveRegular = onSaveRegular,
                    onDeleteRegular = onDeleteRegular,
                    embeddedInShoppingHub = true
                )
            }

            ShoppingSubTab.PANTRY -> {
                PantryScreen(
                    items = pantryItems,
                    lists = lists,
                    onScanIn = onPantryScanIn,
                    onScanOut = onPantryScanOut,
                    onAddManual = onPantryAddManual,
                    onEditItem = onPantryEditItem,
                    onAdjustQuantity = onPantryAdjustQuantity,
                    onAddToShoppingList = onPantryAddToShoppingList
                )
            }

            ShoppingSubTab.MEALS -> {
                MealsHubScreen(
                    recipes = recipes,
                    recipeIngredients = recipeIngredients,
                    mealPlanEntries = mealPlanEntries,
                    onOpenRecipe = onOpenRecipe,
                    onCreateRecipe = onCreateRecipe,
                    onImportRecipe = onImportRecipe,
                    onPlanRecipe = onPlanRecipe,
                    onAddMealSlot = onAddMealSlot,
                    onEditMealSlot = onEditMealSlot,
                    onShopWeek = onShopWeek
                )
            }
        }
    }
}

@Composable
private fun ShoppingQuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
