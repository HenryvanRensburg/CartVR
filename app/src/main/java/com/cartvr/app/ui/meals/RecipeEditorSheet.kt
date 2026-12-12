package com.cartvr.app.ui.meals

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.RECIPE_CATEGORIES
import com.cartvr.app.domain.RecipeIngredientDraft
import com.cartvr.app.domain.RecipeSourceLink
import com.cartvr.app.domain.RecipeTextParser
import com.cartvr.app.domain.SmartItemParser
import com.cartvr.app.ui.capture.readClipboardText

private val quickIngredientUnits = listOf("g", "kg", "ml", "L", "cups", "tbsp", "tsp", "tins", "packs")
private val leadingNumUnitRegex = Regex("""^(\d+(?:[.,]\d+)?)\s*([a-zA-Z]*)$""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeEditorSheet(
    initialRecipe: RecipeEntity?,
    initialIngredients: List<RecipeIngredientEntity>,
    categories: List<CategoryEntity>,
    prefilledDraft: ParsedRecipeDraft? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: String,
        tagsCsv: String,
        servings: Int,
        prepMinutes: Int,
        cookMinutes: Int,
        steps: List<String>,
        notes: String?,
        isShared: Boolean,
        ingredients: List<RecipeIngredientDraft>
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf(initialRecipe?.title ?: prefilledDraft?.title.orEmpty())
    }
    var category by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf(
            initialRecipe?.category?.takeIf { it.isNotBlank() }
                ?: prefilledDraft?.category?.takeIf { it.isNotBlank() }
                ?: RECIPE_CATEGORIES.first()
        )
    }
    var servingsText by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf((initialRecipe?.servings ?: prefilledDraft?.servings ?: 4).toString())
    }
    var prepText by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf((initialRecipe?.prepMinutes ?: prefilledDraft?.prepMinutes ?: 15).toString())
    }
    var cookText by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf((initialRecipe?.cookMinutes ?: prefilledDraft?.cookMinutes ?: 30).toString())
    }
    var notesText by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf(
            RecipeSourceLink.stripSourceLine(initialRecipe?.notes ?: prefilledDraft?.notes)
        )
    }
    var sourceUrlText by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf(
            RecipeSourceLink.extractUrl(initialRecipe?.notes)
                ?: prefilledDraft?.sourceUrl.orEmpty()
        )
    }
    var isShared by remember(initialRecipe?.id, prefilledDraft) {
        mutableStateOf(initialRecipe?.isShared ?: true)
    }

    val ingredientsList = remember(initialRecipe?.id, prefilledDraft) {
        mutableStateListOf<RecipeIngredientDraft>().apply {
            if (initialRecipe != null) {
                initialIngredients.sortedBy { it.sortOrder }.forEach { ing ->
                    add(
                        RecipeIngredientDraft(
                            id = ing.id,
                            name = ing.name,
                            quantity = ing.quantity,
                            unit = ing.unit,
                            quantityText = ing.quantityText,
                            categoryName = ing.categoryName
                        )
                    )
                }
            } else if (prefilledDraft != null) {
                addAll(prefilledDraft.ingredients)
            }
        }
    }

    val stepsList = remember(initialRecipe?.id, prefilledDraft) {
        mutableStateListOf<String>().apply {
            if (initialRecipe != null) {
                addAll(MealPlannerEngine.decodeStepsJson(initialRecipe.stepsJson))
            } else if (prefilledDraft != null) {
                addAll(prefilledDraft.steps)
            }
        }
    }

    var showInlineTextImport by remember { mutableStateOf(false) }
    var inlineImportText by remember { mutableStateOf("") }

    fun applyParsedDraft(draft: ParsedRecipeDraft) {
        if (draft.title.isNotBlank()) title = draft.title
        category = draft.category
        servingsText = draft.servings.toString()
        prepText = draft.prepMinutes.toString()
        cookText = draft.cookMinutes.toString()
        notesText = draft.notes.orEmpty()
        ingredientsList.clear()
        ingredientsList.addAll(draft.ingredients)
        stepsList.clear()
        stepsList.addAll(draft.steps)
        showInlineTextImport = false
        inlineImportText = ""
    }

    // Inline ingredient composer state
    var ingQtyText by remember { mutableStateOf("") }
    var ingUnitText by remember { mutableStateOf("") }
    var ingNameText by remember { mutableStateOf("") }
    var ingCategoryName by remember { mutableStateOf<String?>(null) }

    // Inline step composer state
    var newStepText by remember { mutableStateOf("") }

    fun addDraftIngredient() {
        val rawName = ingNameText.trim()
        if (rawName.isEmpty()) return

        var parsedQty = ingQtyText.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 }
        var parsedUnit = ingUnitText.trim().ifBlank { null }
        var cleanName = rawName
        var resolvedCategoryName = ingCategoryName

        if (parsedQty == null && parsedUnit == null) {
            val smart = SmartItemParser.parse(rawName, categories)
            if (smart.name.isNotBlank()) {
                cleanName = smart.name
                smart.quantity?.let { qStr ->
                    val m = leadingNumUnitRegex.matchEntire(qStr.trim())
                    if (m != null) {
                        parsedQty = m.groupValues[1].replace(",", ".").toDoubleOrNull()
                        parsedUnit = m.groupValues[2].trim().ifBlank { null }
                    }
                }
                if (resolvedCategoryName == null && smart.suggestedCategoryId != null) {
                    resolvedCategoryName = categories.firstOrNull { it.id == smart.suggestedCategoryId }?.name
                }
            }
        } else if (resolvedCategoryName == null) {
            val smart = SmartItemParser.parse(cleanName, categories)
            if (smart.suggestedCategoryId != null) {
                resolvedCategoryName = categories.firstOrNull { it.id == smart.suggestedCategoryId }?.name
            }
        }

        val formattedQtyText = MealPlannerEngine.formatQuantity(parsedQty, parsedUnit, null)
        ingredientsList.add(
            RecipeIngredientDraft(
                id = null,
                name = cleanName,
                quantity = parsedQty,
                unit = parsedUnit,
                quantityText = formattedQtyText,
                categoryName = resolvedCategoryName
            )
        )
        ingQtyText = ""
        ingUnitText = ""
        ingNameText = ""
        ingCategoryName = null
    }

    fun addStepFromInput() {
        val cleaned = newStepText
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        stepsList.addAll(cleaned)
        newStepText = ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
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
                    text = if (initialRecipe == null) "New Family Recipe" else "Edit Recipe",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (initialRecipe == null) {
                    FilledTonalButton(
                        onClick = { showInlineTextImport = !showInlineTextImport },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showInlineTextImport) "Hide Import" else "Import Text", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (showInlineTextImport && initialRecipe == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Paste recipe text (Afrikaans or English)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedButton(
                                onClick = {
                                    readClipboardText(context)?.let { inlineImportText = it }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Paste", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        OutlinedTextField(
                            value = inlineImportText,
                            onValueChange = { inlineImportText = it },
                            placeholder = { Text("Paste WhatsApp or web recipe here...") },
                            minLines = 3,
                            maxLines = 7,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val parsed = RecipeTextParser.parse(inlineImportText, categories)
                                applyParsedDraft(parsed)
                            },
                            enabled = inlineImportText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fill Form from Text")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Recipe title") },
                placeholder = { Text("e.g. Classic Beef Bobotie") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RECIPE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }
            }

            // Servings / Prep / Cook row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = servingsText,
                    onValueChange = { servingsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Servings") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = prepText,
                    onValueChange = { prepText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Prep (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = cookText,
                    onValueChange = { cookText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Cook (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            // Household Share toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share with household",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isShared) "Visible to everyone in the family" else "Private recipe just for you",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isShared,
                    onCheckedChange = { isShared = it }
                )
            }

            HorizontalDivider()

            // Ingredients Section
            Text(
                text = "Ingredients (${ingredientsList.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ingQtyText,
                    onValueChange = { ingQtyText = it },
                    label = { Text("Qty") },
                    placeholder = { Text("500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.32f)
                )
                OutlinedTextField(
                    value = ingUnitText,
                    onValueChange = { ingUnitText = it },
                    label = { Text("Unit") },
                    placeholder = { Text("g") },
                    singleLine = true,
                    modifier = Modifier.weight(0.34f)
                )
                OutlinedTextField(
                    value = ingNameText,
                    onValueChange = { ingNameText = it },
                    label = { Text("Ingredient") },
                    placeholder = { Text("e.g. mince") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.weight(0.64f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickIngredientUnits.forEach { u ->
                    FilterChip(
                        selected = ingUnitText.equals(u, ignoreCase = true),
                        onClick = { ingUnitText = if (ingUnitText.equals(u, ignoreCase = true)) "" else u },
                        label = { Text(u, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = ingCategoryName == cat.name,
                            onClick = {
                                ingCategoryName = if (ingCategoryName == cat.name) null else cat.name
                            },
                            label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { addDraftIngredient() },
                    enabled = ingNameText.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            ingredientsList.forEachIndexed { idx, ing ->
                val qtyDisplay = MealPlannerEngine.formatQuantity(
                    quantity = ing.quantity,
                    unit = ing.unit,
                    quantityText = ing.quantityText
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listOfNotNull(qtyDisplay, ing.name).joinToString(" "),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            ing.categoryName?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { ingredientsList.removeAt(idx) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove ingredient", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            HorizontalDivider()

            // Method / Steps Section
            Text(
                text = "Method Steps (${stepsList.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newStepText,
                    onValueChange = { newStepText = it },
                    label = { Text("Add cooking step") },
                    placeholder = { Text("Brown onions in butter until soft...") },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { addStepFromInput() },
                    enabled = newStepText.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Step")
                }
            }

            stepsList.forEachIndexed { idx, step ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (idx > 0) {
                            IconButton(
                                onClick = {
                                    val moved = stepsList.removeAt(idx)
                                    stepsList.add(idx - 1, moved)
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                            }
                        }
                        if (idx < stepsList.lastIndex) {
                            IconButton(
                                onClick = {
                                    val moved = stepsList.removeAt(idx)
                                    stepsList.add(idx + 1, moved)
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                            }
                        }
                        IconButton(
                            onClick = { stepsList.removeAt(idx) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove step", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = sourceUrlText,
                onValueChange = { sourceUrlText = it },
                label = { Text("Source / Video Link (optional)") },
                placeholder = { Text("https://www.facebook.com/reel/...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("Oven temp, serving tips, marinade notes...") },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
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
                        // Auto-commit any pending typed ingredient or step so nothing is lost
                        if (ingNameText.isNotBlank()) addDraftIngredient()
                        if (newStepText.isNotBlank()) addStepFromInput()

                        val srv = servingsText.toIntOrNull()?.coerceIn(1, 50) ?: 4
                        val prep = prepText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        val cook = cookText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        onSave(
                            title.trim(),
                            category,
                            "",
                            srv,
                            prep,
                            cook,
                            stepsList.toList(),
                            RecipeSourceLink.mergeNotes(notesText, sourceUrlText),
                            isShared,
                            ingredientsList.toList()
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (initialRecipe == null) "Save Recipe" else "Save Changes")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
