package com.cartvr.app.ui.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.domain.IngredientSource
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.MealSlot
import com.cartvr.app.domain.ParsedItemInput
import com.cartvr.app.domain.QUICK_MEAL_SUGGESTIONS
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class MealPlanInputMode(val label: String) {
    RECIPE("Saved Recipe"),
    QUICK("Quick Entry")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealPlanSlotSheet(
    initialEntry: MealPlanEntryEntity?,
    initialDate: LocalDate,
    initialSlot: MealSlot,
    preselectedRecipeId: String?,
    preselectedServings: Int?,
    recipes: List<RecipeEntity>,
    onDismiss: () -> Unit,
    onSave: (
        planDate: String,
        mealSlot: String,
        recipeId: String?,
        customTitle: String?,
        servingsOverride: Int?,
        notes: String?,
        isShared: Boolean
    ) -> Unit,
    onDelete: ((MealPlanEntryEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDate by remember(initialEntry?.id, initialDate) {
        mutableStateOf(
            initialEntry?.planDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: initialDate
        )
    }
    var weekAnchor by remember(selectedDate) {
        mutableStateOf(selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
    }
    var selectedSlot by remember(initialEntry?.id, initialSlot) {
        mutableStateOf(
            initialEntry?.mealSlot?.let { MealSlot.fromKey(it) } ?: initialSlot
        )
    }
    var inputMode by remember(initialEntry?.id, preselectedRecipeId) {
        val defaultToRecipe = when {
            preselectedRecipeId != null -> true
            initialEntry != null -> initialEntry.recipeId != null
            else -> recipes.isNotEmpty()
        }
        mutableStateOf(if (defaultToRecipe) MealPlanInputMode.RECIPE else MealPlanInputMode.QUICK)
    }

    var selectedRecipeId by remember(initialEntry?.id, preselectedRecipeId) {
        mutableStateOf(preselectedRecipeId ?: initialEntry?.recipeId)
    }
    var recipeSearch by remember { mutableStateOf("") }
    var customTitle by remember(initialEntry?.id) { mutableStateOf(initialEntry?.customTitle.orEmpty()) }
    var servingsOverrideText by remember(initialEntry?.id, preselectedServings) {
        mutableStateOf((preselectedServings ?: initialEntry?.servingsOverride)?.toString().orEmpty())
    }
    var notes by remember(initialEntry?.id) { mutableStateOf(initialEntry?.notes.orEmpty()) }
    var isShared by remember(initialEntry?.id) { mutableStateOf(initialEntry?.isShared ?: true) }

    val weekDays = remember(weekAnchor) { (0..6).map { weekAnchor.plusDays(it.toLong()) } }
    val dayChipFormatter = remember { DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()) }
    val filteredRecipes = remember(recipes, recipeSearch) {
        val q = recipeSearch.trim().lowercase()
        recipes.filter {
            q.isEmpty() || it.title.lowercase().contains(q) || it.category.lowercase().contains(q)
        }.sortedBy { it.title.lowercase() }
    }

    val canSave = when (inputMode) {
        MealPlanInputMode.RECIPE -> selectedRecipeId != null
        MealPlanInputMode.QUICK -> customTitle.isNotBlank()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialEntry == null) "Plan Meal" else "Edit Planned Meal",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (initialEntry != null && onDelete != null) {
                    IconButton(onClick = { onDelete(initialEntry) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove meal",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Day selector strip with week navigation
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            weekAnchor = weekAnchor.minusWeeks(1)
                            selectedDate = selectedDate.minusWeeks(1)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week")
                    }
                    Text(
                        text = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault())),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(
                        onClick = {
                            weekAnchor = weekAnchor.plusWeeks(1)
                            selectedDate = selectedDate.plusWeeks(1)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next week")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekDays.forEach { d ->
                        FilterChip(
                            selected = selectedDate == d,
                            onClick = { selectedDate = d },
                            label = { Text(d.format(dayChipFormatter), maxLines = 1) }
                        )
                    }
                }
            }

            // Meal Slot Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MealSlot.entries.forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        label = { Text(slot.label, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Recipe vs Quick Entry Toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MealPlanInputMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = inputMode == mode,
                        onClick = { inputMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = MealPlanInputMode.entries.size
                        )
                    ) {
                        Text(mode.label, maxLines = 1)
                    }
                }
            }

            when (inputMode) {
                MealPlanInputMode.RECIPE -> {
                    if (recipes.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You haven't saved any recipes yet. Switch to Quick Entry (like \"Braai\" or \"Leftovers\") or create a recipe in Meals → Recipes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = recipeSearch,
                            onValueChange = { recipeSearch = it },
                            placeholder = { Text("Search saved recipes...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 210.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredRecipes.forEach { recipe ->
                                val isSelected = selectedRecipeId == recipe.id
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedRecipeId = recipe.id }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = recipe.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${recipe.category} • ${recipe.servings} serv • ${recipe.prepMinutes + recipe.cookMinutes}m",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = servingsOverrideText,
                            onValueChange = { servingsOverrideText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Servings override (optional)") },
                            placeholder = { Text("Leave blank to use recipe default") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                MealPlanInputMode.QUICK -> {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Meal name") },
                        placeholder = { Text("e.g. Braai, Leftovers, Takeaways") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_MEAL_SUGGESTIONS.forEach { preset ->
                            FilterChip(
                                selected = customTitle.equals(preset, ignoreCase = true),
                                onClick = { customTitle = preset },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("e.g. Defrost chicken in the morning") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Share with household",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Switch(checked = isShared, onCheckedChange = { isShared = it })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            selectedDate.toString(),
                            selectedSlot.key,
                            if (inputMode == MealPlanInputMode.RECIPE) selectedRecipeId else null,
                            if (inputMode == MealPlanInputMode.QUICK) customTitle.trim() else null,
                            if (inputMode == MealPlanInputMode.RECIPE) servingsOverrideText.toIntOrNull() else null,
                            notes.trim().ifBlank { null },
                            isShared
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Meal")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendIngredientsSheet(
    singleRecipe: RecipeEntity?,
    singleRecipeServings: Int?,
    weekStart: LocalDate?,
    recipes: List<RecipeEntity>,
    recipeIngredients: List<RecipeIngredientEntity>,
    mealPlanEntries: List<MealPlanEntryEntity>,
    pantryItems: List<PantryItemEntity>,
    lists: List<ShoppingListEntity>,
    categories: List<CategoryEntity>,
    itemHistory: List<ItemHistoryEntity>,
    onDismiss: () -> Unit,
    onConfirmSend: (listId: String, items: List<ParsedItemInput>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val recipeMap = remember(recipes) { recipes.associateBy { it.id } }
    val ingredientsByRecipe = remember(recipeIngredients) { recipeIngredients.groupBy { it.recipeId } }

    val weekDays = remember(weekStart) {
        if (weekStart != null) (0..6).map { weekStart.plusDays(it.toLong()) } else emptyList()
    }
    val selectedDayIsos = remember(weekStart, mealPlanEntries) {
        mutableStateMapOf<String, Boolean>().apply {
            if (weekStart != null) {
                val plannedRecipeDates = mealPlanEntries
                    .filter { it.recipeId != null }
                    .map { it.planDate }
                    .toSet()
                weekDays.forEach { d ->
                    val iso = d.toString()
                    put(iso, iso in plannedRecipeDates)
                }
                if (values.none { it }) {
                    weekDays.forEach { put(it.toString(), true) }
                }
            }
        }
    }

    val dayLabelFmt = remember { DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()) }

    val ingredientSources = remember(
        singleRecipe,
        singleRecipeServings,
        weekStart,
        selectedDayIsos.toMap(),
        mealPlanEntries,
        recipes,
        recipeIngredients
    ) {
        if (singleRecipe != null) {
            val baseServings = singleRecipe.servings.coerceAtLeast(1).toDouble()
            val targetServings = (singleRecipeServings ?: singleRecipe.servings).coerceAtLeast(1).toDouble()
            val scale = targetServings / baseServings
            ingredientsByRecipe[singleRecipe.id].orEmpty().map { ing ->
                IngredientSource(
                    ingredient = ing,
                    recipeTitle = singleRecipe.title,
                    scaleFactor = scale
                )
            }
        } else if (weekStart != null) {
            val activeDaySet = selectedDayIsos.filterValues { it }.keys
            mealPlanEntries
                .filter { it.planDate in activeDaySet && it.recipeId != null }
                .flatMap { entry ->
                    val r = recipeMap[entry.recipeId] ?: return@flatMap emptyList()
                    val baseServings = r.servings.coerceAtLeast(1).toDouble()
                    val targetServings = (entry.servingsOverride ?: r.servings).coerceAtLeast(1).toDouble()
                    val scale = targetServings / baseServings
                    ingredientsByRecipe[r.id].orEmpty().map { ing ->
                        IngredientSource(
                            ingredient = ing,
                            recipeTitle = r.title,
                            scaleFactor = scale
                        )
                    }
                }
        } else {
            emptyList()
        }
    }

    val previewItems = remember(ingredientSources, pantryItems, categories, itemHistory) {
        MealPlannerEngine.buildShoppingPreview(
            sources = ingredientSources,
            pantryItems = pantryItems,
            categories = categories,
            itemHistory = itemHistory
        )
    }

    val selectionOverrides = remember(singleRecipe?.id, weekStart) {
        mutableStateMapOf<String, Boolean>()
    }

    fun isItemSelected(item: com.cartvr.app.domain.ConsolidatedIngredient): Boolean {
        return selectionOverrides[item.key] ?: item.defaultSelected
    }

    var targetListId by remember(lists) {
        mutableStateOf(
            lists.firstOrNull { it.isShared }?.id ?: lists.firstOrNull()?.id.orEmpty()
        )
    }

    val selectedItems = previewItems.filter { isItemSelected(it) }
    val missingCount = previewItems.count { it.defaultSelected }
    val stockedCount = previewItems.size - missingCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (singleRecipe != null) {
                    "Shop Ingredients • ${singleRecipe.title}"
                } else {
                    "Shop Week's Missing Ingredients"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Day picker in Week Mode
            if (weekStart != null && weekDays.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Include days",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { weekDays.forEach { selectedDayIsos[it.toString()] = true } },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("All", style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(
                                onClick = { weekDays.forEach { selectedDayIsos[it.toString()] = false } },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Clear", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekDays.forEach { day ->
                            val iso = day.toString()
                            val checked = selectedDayIsos[iso] == true
                            FilterChip(
                                selected = checked,
                                onClick = { selectedDayIsos[iso] = !checked },
                                label = { Text(day.format(dayLabelFmt), maxLines = 1) }
                            )
                        }
                    }
                }
            }

            // Target shopping list selector
            if (lists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Add to list",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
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
            }

            if (previewItems.isNotEmpty()) {
                Text(
                    text = "$missingCount needed • $stockedCount already at home",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (previewItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (weekStart != null) {
                            "No recipe-linked meals found on the selected days. Only meals linked to saved recipes have ingredient lists."
                        } else {
                            "This recipe has no ingredients listed yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(previewItems, key = { it.key }) { item ->
                        val checked = isItemSelected(item)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (checked) 0.55f else 0.28f
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectionOverrides[item.key] = !checked }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 12.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectionOverrides[item.key] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (!item.combinedQuantityText.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = item.combinedQuantityText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (item.sourceRecipes.size > 1 || weekStart != null) {
                                        Text(
                                            text = item.sourceRecipes.joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (item.pantryMatch != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                    ) {
                                        Text(
                                            text = item.pantryMatch.badgeText(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            val targetListName = lists.firstOrNull { it.id == targetListId }?.name ?: "List"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.42f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val payload = selectedItems.map { item ->
                            ParsedItemInput(
                                name = item.displayName,
                                quantity = item.combinedQuantityText,
                                note = null,
                                suggestedCategoryId = item.suggestedCategoryId
                            )
                        }
                        onConfirmSend(targetListId, payload)
                    },
                    enabled = targetListId.isNotBlank() && selectedItems.isNotEmpty(),
                    modifier = Modifier.weight(0.58f)
                ) {
                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add ${selectedItems.size} to $targetListName",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
