package com.cartvr.app.ui.shopping

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.GroceryTripEntity
import com.cartvr.app.data.local.entity.ListMemberEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RegularItemEntity
import com.cartvr.app.data.local.entity.ShoppingItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.preferences.ThemeMode
import com.cartvr.app.data.sync.SyncState
import com.cartvr.app.domain.ZarMoney
import com.cartvr.app.ui.components.SyncStatusPill
import com.cartvr.app.ui.dashboard.DashboardScreen
import com.cartvr.app.ui.pantry.PantryScreen
import com.cartvr.app.ui.regulars.RegularsScreen
import java.time.YearMonth

enum class ShoppingSubTab(val label: String) {
    LISTS("Lists"),
    REGULARS("Regulars"),
    PANTRY("Pantry")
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
    onPantryAddToShoppingList: (PantryItemEntity) -> Unit = {}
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
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hi, $displayName",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = when (selectedSubTab) {
                        ShoppingSubTab.LISTS -> "Your shopping lists"
                        ShoppingSubTab.REGULARS -> "Household regular staples"
                        ShoppingSubTab.PANTRY -> "Freezer & pantry inventory"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SyncStatusPill(syncState = syncState, onClick = onSyncClick)
                IconButton(onClick = onOpenBarcodeScanner) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "Scan barcode",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onOpenPasteImport) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = "Paste / Import list",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onOpenLoyaltyWallet) {
                    Icon(
                        imageVector = Icons.Rounded.CreditCard,
                        contentDescription = "Loyalty Card Wallet",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (selectedSubTab == ShoppingSubTab.LISTS) {
                    IconButton(onClick = onOpenJoinDialog) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = "Join shared list",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                IconButton(onClick = { onToggleTheme(isCurrentlyDark) }) {
                    Icon(
                        imageVector = if (isCurrentlyDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle theme",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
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
        }
    }
}
