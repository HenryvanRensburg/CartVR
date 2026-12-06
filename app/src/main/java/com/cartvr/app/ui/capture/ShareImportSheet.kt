package com.cartvr.app.ui.capture

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.local.entity.TaskEntity
import com.cartvr.app.data.local.entity.TaskListEntity
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.ParsedItemInput
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.RECIPE_CATEGORIES
import com.cartvr.app.domain.RecipeIngredientDraft
import com.cartvr.app.domain.RecipeTextParser
import com.cartvr.app.domain.SmartItemParser
import com.cartvr.app.domain.TextImportParser

private enum class ImportDestination(val label: String) {
    SHOPPING("Shopping"),
    TASKS("Tasks"),
    RECIPE("Recipe")
}

private data class EditableImportRow(
    val id: String,
    val checked: Boolean,
    val text: String,
    val fluffReason: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareImportSheet(
    sharedText: String,
    shoppingLists: List<ShoppingListEntity>,
    initialShoppingListId: String? = null,
    pantryItems: List<PantryItemEntity> = emptyList(),
    categories: List<CategoryEntity>,
    history: List<ItemHistoryEntity>,
    taskLists: List<TaskListEntity>,
    tasks: List<TaskEntity>,
    onDismiss: () -> Unit,
    onImportToShoppingList: (listId: String, items: List<ParsedItemInput>) -> Unit,
    onImportToTasks: (taskListId: String, parentTaskId: String?, titles: List<String>) -> Unit,
    onEnhanceRecipeWithAi: (String) -> Unit = {},
    onSaveImportedRecipeAndList: (
        draft: ParsedRecipeDraft,
        addToShoppingList: Boolean,
        createNewList: Boolean,
        targetListId: String?,
        selectedIngredients: List<RecipeIngredientDraft>
    ) -> Unit = { _, _, _, _, _ -> },
    onReviewRecipeInEditor: (ParsedRecipeDraft) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categoryNameById = remember(categories) { categories.associate { it.id to it.name } }

    val looksLikeRecipe = remember(sharedText) {
        RecipeTextParser.looksLikeRecipe(sharedText)
    }

    var destination by remember(sharedText, initialShoppingListId) {
        mutableStateOf(
            when {
                initialShoppingListId != null -> ImportDestination.SHOPPING
                looksLikeRecipe -> ImportDestination.RECIPE
                shoppingLists.isNotEmpty() -> ImportDestination.SHOPPING
                else -> ImportDestination.TASKS
            }
        )
    }

    val parsedRecipeBase = remember(sharedText, categories, history) {
        RecipeTextParser.parse(sharedText, categories, history)
    }
    var recipeTitle by remember(sharedText) { mutableStateOf(parsedRecipeBase.title) }
    var recipeCategory by remember(sharedText) { mutableStateOf(parsedRecipeBase.category) }
    var recipeAddToList by remember(sharedText) { mutableStateOf(parsedRecipeBase.ingredients.isNotEmpty()) }
    var recipeCreateNewList by remember(sharedText, shoppingLists) { mutableStateOf(shoppingLists.isEmpty()) }
    val recipeIngredientChecked = remember(sharedText, parsedRecipeBase) {
        mutableStateListOf<Boolean>().apply {
            for (ing in parsedRecipeBase.ingredients) {
                add(MealPlannerEngine.findPantryMatch("", ing.name, pantryItems) == null)
            }
        }
    }

    val rows = remember(sharedText) {
        mutableStateListOf<EditableImportRow>().apply {
            TextImportParser.parseSharedText(sharedText, categories, history).forEach { line ->
                add(
                    EditableImportRow(
                        id = line.id,
                        checked = line.selectedByDefault,
                        text = line.cleanedText,
                        fluffReason = line.fluffReason
                    )
                )
            }
        }
    }

    var selectedShoppingListId by remember(sharedText, initialShoppingListId, shoppingLists) {
        mutableStateOf(
            initialShoppingListId?.takeIf { id -> shoppingLists.any { it.id == id } }
                ?: shoppingLists.firstOrNull { it.isShared }?.id
                ?: shoppingLists.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedTaskListId by remember(sharedText, taskLists) {
        mutableStateOf(
            taskLists.firstOrNull { it.isShared }?.id
                ?: taskLists.firstOrNull()?.id.orEmpty()
        )
    }
    var importAsSubtasks by remember(sharedText) { mutableStateOf(false) }

    val availableParentTasks = remember(tasks, selectedTaskListId) {
        tasks.filter { it.taskListId == selectedTaskListId && it.status != "done" }
    }
    var selectedParentTaskId by remember(selectedTaskListId, availableParentTasks) {
        mutableStateOf(availableParentTasks.firstOrNull()?.id)
    }

    val selectedRows = rows.filter { it.checked && it.text.isNotBlank() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Import to CartVR",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ImportDestination.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = destination == mode,
                        onClick = { destination = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ImportDestination.entries.size
                        ),
                        icon = {
                            Icon(
                                imageVector = when (mode) {
                                    ImportDestination.SHOPPING -> Icons.Rounded.ShoppingCart
                                    ImportDestination.TASKS -> Icons.Rounded.TaskAlt
                                    ImportDestination.RECIPE -> Icons.Rounded.MenuBook
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(mode.label, maxLines = 1) }
                    )
                }
            }

            if (destination == ImportDestination.RECIPE) {
                OutlinedTextField(
                    value = recipeTitle,
                    onValueChange = { recipeTitle = it },
                    label = { Text("Recipe title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RECIPE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = recipeCategory == cat,
                            onClick = { recipeCategory = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${parsedRecipeBase.ingredients.size} ingredients • ${parsedRecipeBase.steps.size} steps • ${parsedRecipeBase.cookMinutes}m cook",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = { onEnhanceRecipeWithAi(sharedText) }
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Use AI")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (parsedRecipeBase.ingredients.isNotEmpty()) {
                        item {
                            Text(
                                text = "Ingredients",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(parsedRecipeBase.ingredients.size) { idx ->
                            val ing = parsedRecipeBase.ingredients[idx]
                            val qtyLabel = MealPlannerEngine.formatQuantity(ing.quantity, ing.unit, ing.quantityText)
                            val pantryMatch = remember(ing.name, pantryItems) {
                                MealPlannerEngine.findPantryMatch("", ing.name, pantryItems)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = recipeIngredientChecked.getOrElse(idx) { true },
                                        onCheckedChange = { isChecked ->
                                            if (idx < recipeIngredientChecked.size) {
                                                recipeIngredientChecked[idx] = isChecked
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = listOfNotNull(qtyLabel, ing.name).joinToString(" "),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        val sub = listOfNotNull(ing.categoryName, pantryMatch?.badgeText()).joinToString(" • ")
                                        if (sub.isNotEmpty()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (pantryMatch != null) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (parsedRecipeBase.steps.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Method Steps",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(parsedRecipeBase.steps.size) { idx ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${idx + 1}. ${parsedRecipeBase.steps[idx]}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (parsedRecipeBase.ingredients.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Also add to Shopping List",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = recipeAddToList,
                            onCheckedChange = { recipeAddToList = it }
                        )
                    }
                    if (recipeAddToList) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val newListLabel = recipeTitle.trim().ifBlank { "Recipe List" }
                            FilterChip(
                                selected = recipeCreateNewList,
                                onClick = { recipeCreateNewList = true },
                                label = { Text("+ New: \"$newListLabel\"", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            shoppingLists.forEach { list ->
                                FilterChip(
                                    selected = !recipeCreateNewList && selectedShoppingListId == list.id,
                                    onClick = {
                                        recipeCreateNewList = false
                                        selectedShoppingListId = list.id
                                    },
                                    label = { Text(list.name, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                val finalDraft = parsedRecipeBase.copy(
                    title = recipeTitle.trim().ifBlank { "Imported Recipe" },
                    category = recipeCategory
                )
                val chosenRecipeIngredients = parsedRecipeBase.ingredients.filterIndexed { idx, _ ->
                    recipeIngredientChecked.getOrElse(idx) { true }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onReviewRecipeInEditor(finalDraft)
                            onDismiss()
                        },
                        enabled = recipeTitle.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Edit Details")
                    }
                    Button(
                        onClick = {
                            onSaveImportedRecipeAndList(
                                finalDraft,
                                recipeAddToList && chosenRecipeIngredients.isNotEmpty(),
                                recipeCreateNewList || shoppingLists.isEmpty(),
                                selectedShoppingListId.ifBlank { null },
                                chosenRecipeIngredients
                            )
                            onDismiss()
                        },
                        enabled = recipeTitle.isNotBlank(),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text(
                            if (recipeAddToList && chosenRecipeIngredients.isNotEmpty()) "Save & Add to List" else "Save Recipe",
                            maxLines = 1
                        )
                    }
                }
            } else {
            if (destination == ImportDestination.SHOPPING) {
                if (shoppingLists.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        shoppingLists.forEach { list ->
                            FilterChip(
                                selected = selectedShoppingListId == list.id,
                                onClick = { selectedShoppingListId = list.id },
                                label = { Text(list.name) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "No shopping lists found yet. Switch to Tasks or create a list first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                if (taskLists.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        taskLists.forEach { folder ->
                            FilterChip(
                                selected = selectedTaskListId == folder.id,
                                onClick = { selectedTaskListId = folder.id },
                                label = { Text(folder.name) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !importAsSubtasks,
                            onClick = { importAsSubtasks = false },
                            label = { Text("Separate Tasks") }
                        )
                        if (availableParentTasks.isNotEmpty()) {
                            FilterChip(
                                selected = importAsSubtasks,
                                onClick = { importAsSubtasks = true },
                                label = { Text("Subtasks of Task") }
                            )
                        }
                    }

                    if (importAsSubtasks && availableParentTasks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableParentTasks.forEach { parent ->
                                FilterChip(
                                    selected = selectedParentTaskId == parent.id,
                                    onClick = { selectedParentTaskId = parent.id },
                                    label = {
                                        Text(
                                            text = parent.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No task folders found yet. Create a task folder first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${selectedRows.size} of ${rows.size} selected",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    TextButton(
                        onClick = {
                            for (i in rows.indices) {
                                rows[i] = rows[i].copy(checked = true)
                            }
                        }
                    ) {
                        Text("Select All")
                    }
                    TextButton(
                        onClick = {
                            for (i in rows.indices) {
                                rows[i] = rows[i].copy(checked = false)
                            }
                        }
                    ) {
                        Text("Clear All")
                    }
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "No usable lines found in shared text.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(rows, key = { _, item -> item.id }) { index, row ->
                        val previewParsed = remember(row.text, categories, history) {
                            SmartItemParser.parse(row.text, categories, history)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = row.checked,
                                    onCheckedChange = { isChecked ->
                                        rows[index] = row.copy(checked = isChecked)
                                    }
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = row.text,
                                        onValueChange = { updated ->
                                            rows[index] = row.copy(text = updated)
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    val subInfo = buildList {
                                        if (destination == ImportDestination.SHOPPING) {
                                            previewParsed.quantity?.let { add("Qty: $it") }
                                            previewParsed.suggestedCategoryId?.let { cid ->
                                                categoryNameById[cid]?.let { add(it) }
                                            }
                                        }
                                        row.fluffReason?.let { add("Skipped by default ($it)") }
                                    }.joinToString(" • ")
                                    if (subInfo.isNotEmpty()) {
                                        Text(
                                            text = subInfo,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (row.fluffReason != null && !row.checked) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val canImport = selectedRows.isNotEmpty() && when (destination) {
                ImportDestination.SHOPPING -> selectedShoppingListId.isNotBlank()
                ImportDestination.TASKS -> selectedTaskListId.isNotBlank() &&
                    (!importAsSubtasks || !selectedParentTaskId.isNullOrBlank())
                ImportDestination.RECIPE -> false
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        when (destination) {
                            ImportDestination.SHOPPING -> {
                                val parsedItems = selectedRows.map { row ->
                                    SmartItemParser.parse(row.text, categories, history)
                                }
                                onImportToShoppingList(selectedShoppingListId, parsedItems)
                            }
                            ImportDestination.TASKS -> {
                                onImportToTasks(
                                    selectedTaskListId,
                                    if (importAsSubtasks) selectedParentTaskId else null,
                                    selectedRows.map { it.text.trim() }
                                )
                            }
                            ImportDestination.RECIPE -> Unit
                        }
                        onDismiss()
                    },
                    enabled = canImport,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import (${selectedRows.size})")
                }
            }
            }
        }
    }
}

fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0)
        .coerceToText(context)
        ?.toString()
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

@Composable
fun PasteImportFallbackDialog(
    onDismiss: () -> Unit,
    onContinue: (String) -> Unit
) {
    var pastedText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste List or Message") },
        text = {
            OutlinedTextField(
                value = pastedText,
                onValueChange = { pastedText = it },
                label = { Text("Paste a WhatsApp message or list here") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onContinue(pastedText.trim()) },
                enabled = pastedText.isNotBlank()
            ) {
                Text("Preview Items")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
