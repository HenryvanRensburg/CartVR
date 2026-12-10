package com.cartvr.app.ui.household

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.ReusableChecklistEntity
import com.cartvr.app.data.local.entity.ReusableChecklistItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.domain.CHECKLIST_CATEGORIES
import com.cartvr.app.ui.components.CompletedSectionHeader
import com.cartvr.app.domain.CHECKLIST_SUGGESTED_SECTIONS

@Composable
fun ChecklistsTabContent(
    checklists: List<ReusableChecklistEntity>,
    checklistItems: List<ReusableChecklistItemEntity>,
    onOpenChecklist: (ReusableChecklistEntity) -> Unit,
    onEditChecklist: (ReusableChecklistEntity) -> Unit,
    onDeleteChecklist: (ReusableChecklistEntity) -> Unit
) {
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var confirmDelete by remember { mutableStateOf<ReusableChecklistEntity?>(null) }

    val itemsByChecklist = remember(checklistItems) { checklistItems.groupBy { it.checklistId } }
    val filtered = remember(checklists, selectedCategory) {
        if (selectedCategory == "All") checklists
        else checklists.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (listOf("All") + CHECKLIST_CATEGORIES).forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, maxLines = 1) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (checklists.isEmpty()) "No reusable checklists yet" else "No checklists in this category",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Create master packing lists for holidays, camping, braais, or hosting guests and reset them with one tap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { checklist ->
                    val items = itemsByChecklist[checklist.id].orEmpty()
                    val checkedCount = items.count { it.isChecked }
                    val totalCount = items.size
                    var menuOpen by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenChecklist(checklist) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = checklist.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Icon(
                                            imageVector = if (checklist.isShared) Icons.Rounded.People else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        ) {
                                            Text(
                                                text = checklist.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = if (totalCount == 0) "Empty" else "$checkedCount / $totalCount ready",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Checklist options")
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Edit details") },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onEditChecklist(checklist)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete checklist", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                confirmDelete = checklist
                                            }
                                        )
                                    }
                                }
                            }

                            if (totalCount > 0) {
                                LinearProgressIndicator(
                                    progress = { checkedCount.toFloat() / totalCount.toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete \"${target.title}\"?") },
            text = { Text("This will remove this reusable checklist and all its items.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteChecklist(target)
                        confirmDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChecklistDetailScreen(
    checklist: ReusableChecklistEntity,
    items: List<ReusableChecklistItemEntity>,
    lists: List<ShoppingListEntity>,
    onBack: () -> Unit,
    onEditChecklist: (title: String, category: String, notes: String?, isShared: Boolean) -> Unit,
    onDeleteChecklist: () -> Unit,
    onAddItem: (sectionName: String?, title: String, quantity: String?) -> Unit,
    onToggleItem: (ReusableChecklistItemEntity) -> Unit,
    onDeleteItem: (ReusableChecklistItemEntity) -> Unit,
    onResetChecklist: () -> Unit,
    onPushToShoppingList: (listId: String, selectedItems: List<ReusableChecklistItemEntity>) -> Unit
) {
    var showEditSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPushSheet by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    var newItemTitle by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("") }
    var newItemSection by rememberSaveable(checklist.id) { mutableStateOf("General") }
    var completedExpanded by remember(checklist.id) { mutableStateOf(false) }

    val uncheckedItems = remember(items) { items.filter { !it.isChecked } }
    val checkedItems = remember(items) { items.filter { it.isChecked }.sortedBy { it.sortOrder } }

    val groupedUncheckedBySection = remember(uncheckedItems) {
        val grouped = uncheckedItems.groupBy { it.sectionName?.trim()?.ifBlank { null } ?: "General" }
        val orderedKeys = grouped.keys.sortedWith(
            compareBy<String> { if (it == "General") 1 else 0 }.thenBy { it.lowercase() }
        )
        orderedKeys.map { sec -> sec to grouped[sec].orEmpty().sortedBy { it.sortOrder } }
    }

    val checkedCount = checkedItems.size

    fun submitQuickItem() {
        val clean = newItemTitle.trim()
        if (clean.isEmpty()) return
        onAddItem(
            newItemSection.takeIf { it != "General" },
            clean,
            newItemQty.trim().ifBlank { null }
        )
        newItemTitle = ""
        newItemQty = ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = checklist.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${checklist.category} • $checkedCount/${items.size} ready",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (items.isNotEmpty()) {
                        IconButton(onClick = { showPushSheet = true }) {
                            Icon(Icons.Rounded.ShoppingCart, contentDescription = "Send to shopping list")
                        }
                        if (checkedCount > 0) {
                            IconButton(onClick = { showResetConfirm = true }) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset checklist")
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Reset all checkboxes") },
                                leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showResetConfirm = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Send items to Shopping List") },
                                leadingIcon = { Icon(Icons.Rounded.ShoppingCart, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showPushSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit checklist") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showEditSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete checklist", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            if (items.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { checkedCount.toFloat() / items.size.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!checklist.notes.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = checklist.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (items.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add packing or prep items below. Pick a section (like Clothes or Food & Cooler) to keep things organized.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    groupedUncheckedBySection.forEach { (section, secItems) ->
                        item(key = "sec_$section") {
                            Text(
                                text = section,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(secItems, key = { it.id }) { item ->
                            ChecklistDetailItemRow(
                                item = item,
                                onToggle = { onToggleItem(item) },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }

                    if (checkedItems.isNotEmpty()) {
                        item(key = "checklist_completed_header") {
                            Spacer(modifier = Modifier.height(4.dp))
                            CompletedSectionHeader(
                                count = checkedItems.size,
                                expanded = completedExpanded,
                                onToggle = { completedExpanded = !completedExpanded }
                            )
                        }

                        if (completedExpanded) {
                            items(checkedItems, key = { "done_${it.id}" }) { item ->
                                ChecklistDetailItemRow(
                                    item = item,
                                    onToggle = { onToggleItem(item) },
                                    onDelete = { onDeleteItem(item) }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Quick-Add Bar
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CHECKLIST_SUGGESTED_SECTIONS.forEach { sec ->
                            FilterChip(
                                selected = newItemSection == sec,
                                onClick = { newItemSection = sec },
                                label = { Text(sec, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newItemQty,
                            onValueChange = { newItemQty = it },
                            placeholder = { Text("Qty") },
                            singleLine = true,
                            modifier = Modifier.width(74.dp)
                        )
                        OutlinedTextField(
                            value = newItemTitle,
                            onValueChange = { newItemTitle = it },
                            placeholder = { Text("Add to $newItemSection...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitQuickItem() }),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = { submitQuickItem() },
                            enabled = newItemTitle.isNotBlank()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add checklist item")
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Checklist?") },
            text = { Text("Untick all items on \"${checklist.title}\" so it is ready for next time?") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetChecklist()
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Checklist?") },
            text = { Text("Remove \"${checklist.title}\" and all its items?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteChecklist()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showEditSheet) {
        ChecklistEditorSheet(
            initialChecklist = checklist,
            onDismiss = { showEditSheet = false },
            onSave = { title, category, notes, isShared ->
                onEditChecklist(title, category, notes, isShared)
                showEditSheet = false
            }
        )
    }

    if (showPushSheet) {
        PushChecklistToListSheet(
            checklistTitle = checklist.title,
            items = items,
            lists = lists,
            onDismiss = { showPushSheet = false },
            onConfirm = { targetListId, chosen ->
                onPushToShoppingList(targetListId, chosen)
                showPushSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChecklistEditorSheet(
    initialChecklist: ReusableChecklistEntity?,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, notes: String?, isShared: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialChecklist?.id) { mutableStateOf(initialChecklist?.title.orEmpty()) }
    var category by remember(initialChecklist?.id) {
        mutableStateOf(initialChecklist?.category?.takeIf { it.isNotBlank() } ?: CHECKLIST_CATEGORIES.first())
    }
    var notes by remember(initialChecklist?.id) { mutableStateOf(initialChecklist?.notes.orEmpty()) }
    var isShared by remember(initialChecklist?.id) { mutableStateOf(initialChecklist?.isShared ?: true) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialChecklist == null) "New Reusable Checklist" else "Edit Checklist",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Checklist name") },
                placeholder = { Text("e.g. Kruger Weekend, Beach Holiday") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CHECKLIST_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Share with household", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (isShared) "Everyone in the family can use & reset it" else "Private checklist just for you",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isShared, onCheckedChange = { isShared = it })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(title.trim(), category, notes.trim().ifBlank { null }, isShared)
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PushChecklistToListSheet(
    checklistTitle: String,
    items: List<ReusableChecklistItemEntity>,
    lists: List<ShoppingListEntity>,
    onDismiss: () -> Unit,
    onConfirm: (listId: String, selectedItems: List<ReusableChecklistItemEntity>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember(items) {
        mutableStateMapOf<String, Boolean>().apply {
            items.forEach { put(it.id, !it.isChecked) }
        }
    }
    var targetListId by remember(lists) {
        mutableStateOf(lists.firstOrNull { it.isShared }?.id ?: lists.firstOrNull()?.id.orEmpty())
    }
    val chosenItems = items.filter { selectedIds[it.id] == true }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Send from \"$checklistTitle\"",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (lists.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    lists.forEach { list ->
                        FilterChip(
                            selected = targetListId == list.id,
                            onClick = { targetListId = list.id },
                            label = { Text(list.name, maxLines = 1) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    val checked = selectedIds[item.id] == true
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedIds[item.id] = !checked }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { selectedIds[item.id] = it }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.bodyLarge)
                                val meta = listOfNotNull(
                                    item.quantity?.takeIf { it.isNotBlank() },
                                    item.sectionName?.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(0.4f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onConfirm(targetListId, chosenItems) },
                    enabled = targetListId.isNotBlank() && chosenItems.isNotEmpty(),
                    modifier = Modifier.weight(0.6f)
                ) {
                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add ${chosenItems.size} Items")
                }
            }
        }
    }
}

@Composable
private fun ChecklistDetailItemRow(
    item: ReusableChecklistItemEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (item.isChecked) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (item.isChecked) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggle() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                item.quantity?.takeIf { it.isNotBlank() }?.let { qty ->
                    Text(
                        text = qty,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove item",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
