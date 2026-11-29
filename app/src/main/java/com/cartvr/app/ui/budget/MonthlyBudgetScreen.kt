package com.cartvr.app.ui.budget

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.GroceryTripEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.domain.ZarMoney
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyBudgetScreen(
    trips: List<GroceryTripEntity>,
    lists: List<ShoppingListEntity>,
    monthlyBudget: Double?,
    onBack: () -> Unit,
    onSetMonthlyBudget: (Double?) -> Unit,
    onSaveTrip: (
        existingId: String?,
        listId: String?,
        storeName: String,
        totalAmount: Double,
        itemCount: Int,
        tripDate: String,
        notes: String?,
        isShared: Boolean
    ) -> Unit,
    onDeleteTrip: (GroceryTripEntity) -> Unit
) {
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<GroceryTripEntity?>(null) }
    var showTripSheet by remember { mutableStateOf(false) }
    var pendingDeleteTrip by remember { mutableStateOf<GroceryTripEntity?>(null) }

    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val tripDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()) }

    val monthPrefix = selectedMonth.toString()
    val monthTrips = remember(trips, monthPrefix) {
        trips.filter { it.tripDate.startsWith(monthPrefix) }
            .sortedWith(compareByDescending<GroceryTripEntity> { it.tripDate }.thenByDescending { it.createdAt })
    }
    val totalSpent = remember(monthTrips) { ZarMoney.sumZar(monthTrips.map { it.totalAmount }) }
    val storeBreakdown = remember(monthTrips) {
        monthTrips.groupBy { it.storeName.trim().ifBlank { "Groceries" } }
            .mapValues { (_, group) -> ZarMoney.sumZar(group.map { it.totalAmount }) to group.size }
            .toList()
            .sortedByDescending { it.second.first }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Monthly Spend & Budget") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTrip = null
                    showTripSheet = true
                }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Log Grocery Trip")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { selectedMonth = selectedMonth.minusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = selectedMonth.format(monthFormatter),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { selectedMonth = selectedMonth.plusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Spent This Month",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = ZarMoney.formatZar(totalSpent, alwaysShowCents = true),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(onClick = { showBudgetDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (monthlyBudget == null) "Set Budget" else "Edit Budget")
                            }
                        }

                        if (monthlyBudget != null && monthlyBudget > 0.0) {
                            val ratio = (totalSpent / monthlyBudget).toFloat().coerceIn(0f, 1f)
                            val isOver = totalSpent > monthlyBudget
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            val delta = ZarMoney.roundZar(kotlin.math.abs(monthlyBudget - totalSpent))
                            Text(
                                text = if (isOver) {
                                    "Target: ${ZarMoney.formatZar(monthlyBudget)} • Over by ${ZarMoney.formatZar(delta, alwaysShowCents = true)}"
                                } else {
                                    "Target: ${ZarMoney.formatZar(monthlyBudget)} • ${ZarMoney.formatZar(delta, alwaysShowCents = true)} left"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "${monthTrips.size} shop trip${if (monthTrips.size == 1) "" else "s"} logged this month",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (storeBreakdown.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "By Store / List",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            storeBreakdown.forEachIndexed { idx, (store, pair) ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$store (${pair.second} trip${if (pair.second == 1) "" else "s"})",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = ZarMoney.formatZar(pair.first, alwaysShowCents = true),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Trip History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (monthTrips.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No trips saved for ${selectedMonth.format(monthFormatter)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Tap Clear Completed after a shop or press + to log a till slip.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(monthTrips, key = { it.id }) { trip ->
                    val dateLabel = runCatching {
                        LocalDate.parse(trip.tripDate).format(tripDateFormatter)
                    }.getOrDefault(trip.tripDate)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = trip.storeName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = if (trip.isShared) Icons.Rounded.People else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                val sub = buildList {
                                    add(dateLabel)
                                    if (trip.itemCount > 0) add("${trip.itemCount} items")
                                    trip.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
                                }.joinToString(" • ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = ZarMoney.formatZar(trip.totalAmount, alwaysShowCents = true),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = {
                                    editingTrip = trip
                                    showTripSheet = true
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit trip")
                            }
                            IconButton(onClick = { pendingDeleteTrip = trip }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete trip",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        SetMonthlyBudgetDialog(
            currentBudget = monthlyBudget,
            onDismiss = { showBudgetDialog = false },
            onSave = { newBudget ->
                onSetMonthlyBudget(newBudget)
                showBudgetDialog = false
            }
        )
    }

    if (showTripSheet) {
        AddEditGroceryTripSheet(
            initialTrip = editingTrip,
            lists = lists,
            onDismiss = {
                showTripSheet = false
                editingTrip = null
            },
            onSave = { listId, storeName, total, itemCount, date, notes, isShared ->
                onSaveTrip(editingTrip?.id, listId, storeName, total, itemCount, date, notes, isShared)
                showTripSheet = false
                editingTrip = null
            }
        )
    }

    pendingDeleteTrip?.let { trip ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTrip = null },
            title = { Text("Remove ${trip.storeName} trip?") },
            text = { Text("This removes ${ZarMoney.formatZar(trip.totalAmount, alwaysShowCents = true)} from your monthly total.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTrip(trip)
                        pendingDeleteTrip = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTrip = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SetMonthlyBudgetDialog(
    currentBudget: Double?,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit
) {
    var budgetText by remember(currentBudget) { mutableStateOf(ZarMoney.formatInput(currentBudget)) }
    val parsed = ZarMoney.parseZarInput(budgetText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shared Monthly Grocery Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Set an optional household target in Rand so you can track monthly grocery spend together.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Monthly target (R)") },
                    prefix = { Text("R ") },
                    placeholder = { Text("e.g. 6000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsed) },
                enabled = parsed != null && parsed > 0.0
            ) {
                Text("Save Target")
            }
        },
        dismissButton = {
            Row {
                if (currentBudget != null) {
                    TextButton(onClick = { onSave(null) }) {
                        Text("Clear Target")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditGroceryTripSheet(
    initialTrip: GroceryTripEntity?,
    lists: List<ShoppingListEntity>,
    onDismiss: () -> Unit,
    onSave: (
        listId: String?,
        storeName: String,
        totalAmount: Double,
        itemCount: Int,
        tripDate: String,
        notes: String?,
        isShared: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var storeName by remember(initialTrip?.id) {
        mutableStateOf(
            initialTrip?.storeName
                ?: lists.firstOrNull { it.isShared }?.name
                ?: "Groceries"
        )
    }
    var amountText by remember(initialTrip?.id) {
        mutableStateOf(ZarMoney.formatInput(initialTrip?.totalAmount))
    }
    var itemCountText by remember(initialTrip?.id) {
        mutableStateOf(initialTrip?.itemCount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var tripDate by remember(initialTrip?.id) {
        mutableStateOf(initialTrip?.tripDate ?: LocalDate.now().toString())
    }
    var selectedListId by remember(initialTrip?.id) { mutableStateOf(initialTrip?.listId) }
    var notes by remember(initialTrip?.id) { mutableStateOf(initialTrip?.notes.orEmpty()) }
    var isShared by remember(initialTrip?.id) { mutableStateOf(initialTrip?.isShared ?: true) }

    val parsedAmount = ZarMoney.parseZarInput(amountText)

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
            Text(
                text = if (initialTrip == null) "Log Grocery Trip" else "Edit Grocery Trip",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = { Text("Store or list name *") },
                placeholder = { Text("e.g. Checkers, Woolworths") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Till Total (R) *") },
                    prefix = { Text("R ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = itemCountText,
                    onValueChange = { itemCountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Items") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.6f)
                )
            }

            if (lists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Shopping list (optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedListId == null,
                            onClick = { selectedListId = null },
                            label = { Text("Other") }
                        )
                        lists.forEach { list ->
                            FilterChip(
                                selected = selectedListId == list.id,
                                onClick = {
                                    selectedListId = list.id
                                    if (initialTrip == null) {
                                        storeName = list.name
                                        isShared = list.isShared
                                    }
                                },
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
                        text = if (isShared) "Counts toward household spend" else "Private spend only on your account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isShared, onCheckedChange = { isShared = it })
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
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
                        if (parsedAmount != null) {
                            onSave(
                                selectedListId,
                                storeName.trim(),
                                parsedAmount,
                                itemCountText.toIntOrNull() ?: 0,
                                tripDate,
                                notes.trim().ifBlank { null },
                                isShared
                            )
                        }
                    },
                    enabled = storeName.isNotBlank() && parsedAmount != null,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Trip")
                }
            }
        }
    }
}

@Composable
fun ClearCompletedCheckoutDialog(
    listName: String,
    itemCount: Int,
    estimatedCheckedTotal: Double,
    listIsShared: Boolean,
    onDismiss: () -> Unit,
    onClearWithoutSaving: () -> Unit,
    onClearAndSaveTrip: (storeName: String, finalAmount: Double, notes: String?) -> Unit
) {
    var storeName by remember(listName) { mutableStateOf(listName) }
    var tillTotalText by remember(estimatedCheckedTotal) {
        mutableStateOf(ZarMoney.formatInput(estimatedCheckedTotal.takeIf { it > 0.0 }))
    }
    var notes by remember { mutableStateOf("") }
    val parsedAmount = ZarMoney.parseZarInput(tillTotalText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear $itemCount completed item${if (itemCount == 1) "" else "s"}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (estimatedCheckedTotal > 0.0) {
                        "Checked items total ${ZarMoney.formatZar(estimatedCheckedTotal, alwaysShowCents = true)}. Save this shop to your monthly spend or adjust to match your till slip."
                    } else {
                        "Optionally enter your till slip total below to track this shop in Monthly Spend."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Store / shop name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tillTotalText,
                    onValueChange = { tillTotalText = it },
                    label = { Text("Till slip total (R)") },
                    prefix = { Text("R ") },
                    placeholder = { Text("Optional") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!listIsShared) {
                    Text(
                        text = "Private list — trip spend stays private to your phone.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = parsedAmount ?: 0.0
                    onClearAndSaveTrip(
                        storeName.trim().ifBlank { listName },
                        amount,
                        notes.trim().ifBlank { null }
                    )
                },
                enabled = parsedAmount != null && parsedAmount > 0.0
            ) {
                Text("Save Trip & Clear")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onClearWithoutSaving) {
                    Text("Clear Only")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
