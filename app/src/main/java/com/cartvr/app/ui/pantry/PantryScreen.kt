package com.cartvr.app.ui.pantry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.domain.ZarMoney
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val pantryStorageAreas = listOf(
    "Freezer",
    "Fridge",
    "Pantry",
    "Household & Bulk",
    "Pet Supplies"
)

private val pantryUnits = listOf(
    "packs",
    "kg",
    "g",
    "L",
    "ml",
    "tins",
    "bags",
    "bottles",
    "pcs"
)

private enum class PantryFilter(val label: String) {
    ALL("All"),
    RUNNING_LOW("Running Low"),
    EXPIRING_SOON("Expiring Soon")
}

fun PantryItemEntity.isLowOrEmpty(): Boolean {
    if (quantity <= 0.0) return true
    val threshold = lowStockThreshold ?: return false
    return quantity <= threshold
}

fun PantryItemEntity.daysUntilExpiry(today: LocalDate = LocalDate.now()): Long? {
    val raw = expiryDate?.takeIf { it.isNotBlank() } ?: return null
    val parsed = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return null
    return ChronoUnit.DAYS.between(today, parsed)
}

@Composable
fun PantryScreen(
    items: List<PantryItemEntity>,
    lists: List<ShoppingListEntity>,
    onScanIn: () -> Unit,
    onScanOut: () -> Unit,
    onAddManual: () -> Unit,
    onEditItem: (PantryItemEntity) -> Unit,
    onAdjustQuantity: (PantryItemEntity, Double) -> Unit,
    onAddToShoppingList: (PantryItemEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(PantryFilter.ALL) }
    val collapsedAreas = remember { mutableStateMapOf<String, Boolean>() }

    val today = remember { LocalDate.now() }
    val lowCount = remember(items) { items.count { it.isLowOrEmpty() } }
    val expiringCount = remember(items, today) {
        items.count { item ->
            val days = item.daysUntilExpiry(today)
            days != null && days <= 7L
        }
    }

    val filtered = remember(items, searchQuery, activeFilter, today) {
        val query = searchQuery.trim().lowercase()
        items.filter { item ->
            val matchesQuery = query.isEmpty() ||
                item.name.lowercase().contains(query) ||
                item.storageArea.lowercase().contains(query)
            val matchesFilter = when (activeFilter) {
                PantryFilter.ALL -> true
                PantryFilter.RUNNING_LOW -> item.isLowOrEmpty()
                PantryFilter.EXPIRING_SOON -> {
                    val days = item.daysUntilExpiry(today)
                    days != null && days <= 7L
                }
            }
            matchesQuery && matchesFilter
        }
    }

    val groupedByArea = remember(filtered) {
        pantryStorageAreas.mapNotNull { area ->
            val group = filtered.filter { it.storageArea.equals(area, ignoreCase = true) }
                .sortedBy { it.name.lowercase() }
            if (group.isEmpty()) null else area to group
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick Scan In / Scan Out / Add row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onScanIn,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan In +", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onScanOut,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan Out -", maxLines = 1)
                }
                Button(
                    onClick = onAddManual,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        if (items.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search freezer & pantry stock...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeFilter == PantryFilter.ALL,
                        onClick = { activeFilter = PantryFilter.ALL },
                        label = { Text("All (${items.size})") }
                    )
                    FilterChip(
                        selected = activeFilter == PantryFilter.RUNNING_LOW,
                        onClick = { activeFilter = PantryFilter.RUNNING_LOW },
                        label = { Text("Running Low ($lowCount)") }
                    )
                    FilterChip(
                        selected = activeFilter == PantryFilter.EXPIRING_SOON,
                        onClick = { activeFilter = PantryFilter.EXPIRING_SOON },
                        label = { Text("Expiring Soon ($expiringCount)") }
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Kitchen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Track Your Freezer & Pantry",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Keep a quick count of bulk meat packs, coffee, tinned food, and pet supplies so you stop buying doubles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (groupedByArea.isEmpty()) {
            item {
                Text(
                    text = "No matching items in this filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            groupedByArea.forEach { (area, groupItems) ->
                val isCollapsed = collapsedAreas[area] == true
                item(key = "hdr_$area") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { collapsedAreas[area] = !isCollapsed }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$area (${groupItems.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (!isCollapsed) {
                    items(groupItems, key = { it.id }) { item ->
                        PantryItemRow(
                            item = item,
                            today = today,
                            hasShoppingLists = lists.isNotEmpty(),
                            onEdit = { onEditItem(item) },
                            onDecrement = { onAdjustQuantity(item, -1.0) },
                            onIncrement = { onAdjustQuantity(item, 1.0) },
                            onAddToShoppingList = { onAddToShoppingList(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PantryItemRow(
    item: PantryItemEntity,
    today: LocalDate,
    hasShoppingLists: Boolean,
    onEdit: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onAddToShoppingList: () -> Unit
) {
    val isLow = item.isLowOrEmpty()
    val daysLeft = item.daysUntilExpiry(today)
    val expiryBadge = when {
        daysLeft == null -> null
        daysLeft < 0L -> "Expired" to true
        daysLeft == 0L -> "Expires today" to true
        daysLeft <= 7L -> "Expires in ${daysLeft}d" to true
        else -> null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (item.isShared) Icons.Rounded.People else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item.quantity <= 0.0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "Out of stock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else if (isLow) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "Running low",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        expiryBadge?.let { (label, _) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Crisp - qty + stepper
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrement,
                        enabled = item.quantity > 0.0,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = ZarMoney.formatQty(item.quantity, item.unit),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FilledTonalIconButton(
                        onClick = onIncrement,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if ((isLow || expiryBadge != null) && hasShoppingLists) {
                AssistChip(
                    onClick = onAddToShoppingList,
                    label = { Text("Add to Shopping List") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditPantryItemSheet(
    initialItem: PantryItemEntity?,
    prefilledName: String = "",
    prefilledBarcode: String? = null,
    lists: List<ShoppingListEntity>,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit,
    onDelete: ((PantryItemEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initialItem?.id, prefilledName) {
        mutableStateOf(initialItem?.name ?: prefilledName)
    }
    var storageArea by remember(initialItem?.id) {
        mutableStateOf(initialItem?.storageArea ?: "Freezer")
    }
    var quantityText by remember(initialItem?.id) {
        mutableStateOf(
            initialItem?.let { ZarMoney.formatQty(it.quantity) } ?: "1"
        )
    }
    var unit by remember(initialItem?.id) {
        mutableStateOf(initialItem?.unit ?: "packs")
    }
    var thresholdText by remember(initialItem?.id) {
        mutableStateOf(initialItem?.lowStockThreshold?.let { ZarMoney.formatQty(it) }.orEmpty())
    }
    var expiryDate by remember(initialItem?.id) { mutableStateOf(initialItem?.expiryDate) }
    var showExpiryPicker by remember { mutableStateOf(false) }
    var barcode by remember(initialItem?.id, prefilledBarcode) {
        mutableStateOf(initialItem?.barcode ?: prefilledBarcode.orEmpty())
    }
    var defaultListId by remember(initialItem?.id) {
        mutableStateOf(
            initialItem?.defaultListId
                ?: lists.firstOrNull { it.isShared }?.id
                ?: lists.firstOrNull()?.id
        )
    }
    var notes by remember(initialItem?.id) { mutableStateOf(initialItem?.notes.orEmpty()) }
    var isShared by remember(initialItem?.id) { mutableStateOf(initialItem?.isShared ?: true) }
    var confirmDelete by remember { mutableStateOf(false) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (initialItem == null) "Add Pantry / Freezer Item" else "Edit Stock Item",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (initialItem != null && onDelete != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete item",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Item name *") },
                placeholder = { Text("e.g. Chicken Breasts, Jacobs Coffee") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Storage Area", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pantryStorageAreas.forEach { area ->
                        FilterChip(
                            selected = storageArea == area,
                            onClick = { storageArea = area },
                            label = { Text(area) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Low alert at") },
                    placeholder = { Text("e.g. 1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Unit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pantryUnits.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = if (unit == u) "" else u },
                            label = { Text(u) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Best-Before / Expiry Date", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = expiryDate?.let {
                            runCatching { LocalDate.parse(it).format(dateFormatter) }.getOrDefault(it)
                        } ?: "None set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (expiryDate != null) {
                        TextButton(onClick = { expiryDate = null }) { Text("Clear") }
                    }
                    OutlinedButton(onClick = { showExpiryPicker = true }) {
                        Text(if (expiryDate == null) "Pick Date" else "Change")
                    }
                }
            }

            if (lists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Reorder Shopping List", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        lists.forEach { list ->
                            FilterChip(
                                selected = defaultListId == list.id,
                                onClick = { defaultListId = list.id },
                                label = { Text(list.name) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Share with Household", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (isShared) "Both Henry & Jolene see this stock" else "Private to your account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isShared, onCheckedChange = { isShared = it })
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Barcode") },
                supportingText = if (barcode.isNotBlank()) {
                    { Text("Linked barcode: $barcode") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val qty = quantityText.trim().replace(",", ".").toDoubleOrNull() ?: 1.0
                        val threshold = thresholdText.trim().replace(",", ".").toDoubleOrNull()
                        onSave(
                            name.trim(),
                            storageArea,
                            ZarMoney.roundQty(qty),
                            unit.trim().ifBlank { null },
                            threshold?.let { ZarMoney.roundQty(it) },
                            expiryDate,
                            barcode.trim().ifBlank { null },
                            defaultListId,
                            notes.trim().ifBlank { null },
                            isShared
                        )
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Stock")
                }
            }
        }
    }

    if (showExpiryPicker) {
        val initialMillis = remember(expiryDate) {
            expiryDate?.let {
                runCatching {
                    LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }.getOrNull()
            } ?: System.currentTimeMillis()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showExpiryPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            expiryDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        showExpiryPicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExpiryPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (confirmDelete && initialItem != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove ${initialItem.name}?") },
            text = { Text("Remove this item from Freezer & Pantry?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(initialItem)
                    }
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
