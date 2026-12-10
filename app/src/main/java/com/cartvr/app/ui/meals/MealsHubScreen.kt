package com.cartvr.app.ui.meals

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.MealSlot
import com.cartvr.app.domain.RECIPE_CATEGORIES
import com.cartvr.app.domain.RecipeSourceLink
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class MealsSubSection(val label: String) {
    WEEK_PLAN("Week Plan"),
    RECIPES("Recipes")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsHubScreen(
    recipes: List<RecipeEntity>,
    recipeIngredients: List<RecipeIngredientEntity>,
    mealPlanEntries: List<MealPlanEntryEntity>,
    onOpenRecipe: (RecipeEntity) -> Unit,
    onCreateRecipe: () -> Unit,
    onImportRecipe: () -> Unit = {},
    onPlanRecipe: (RecipeEntity) -> Unit,
    onAddMealSlot: (LocalDate, MealSlot) -> Unit,
    onEditMealSlot: (MealPlanEntryEntity) -> Unit,
    onShopWeek: (LocalDate) -> Unit
) {
    var activeSection by rememberSaveable { mutableStateOf(MealsSubSection.WEEK_PLAN) }
    val currentMonday = remember {
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    var weekStartIso by rememberSaveable { mutableStateOf(currentMonday.toString()) }
    val weekStart = remember(weekStartIso) {
        runCatching { LocalDate.parse(weekStartIso) }.getOrElse { currentMonday }
    }
    var showBreakfastLunch by rememberSaveable { mutableStateOf(false) }

    var recipeSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val recipeMap = remember(recipes) { recipes.associateBy { it.id } }
    val ingredientCountByRecipe = remember(recipeIngredients) {
        recipeIngredients.groupingBy { it.recipeId }.eachCount()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Week Plan | Recipes Switcher
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            MealsSubSection.entries.forEachIndexed { index, section ->
                SegmentedButton(
                    selected = activeSection == section,
                    onClick = { activeSection = section },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = MealsSubSection.entries.size
                    )
                ) {
                    Text(section.label, maxLines = 1)
                }
            }
        }

        when (activeSection) {
            MealsSubSection.WEEK_PLAN -> {
                val today = remember { LocalDate.now() }
                val weekDays = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
                val weekEnd = weekStart.plusDays(6)
                val rangeFormatter = remember {
                    DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
                }
                val weekLabel = remember(weekStart, weekEnd) {
                    "${weekStart.format(rangeFormatter)} – ${weekEnd.format(rangeFormatter)}"
                }
                val isCurrentWeek = weekStart == currentMonday
                val visibleSlots = remember(showBreakfastLunch) {
                    if (showBreakfastLunch) {
                        listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER)
                    } else {
                        listOf(MealSlot.DINNER)
                    }
                }
                val entriesByDateSlot = remember(mealPlanEntries) {
                    mealPlanEntries.groupBy { it.planDate to MealSlot.fromKey(it.mealSlot) }
                }

                // Week Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { weekStartIso = weekStart.minusWeeks(1).toString() }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = weekLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!isCurrentWeek) {
                            TextButton(
                                onClick = { weekStartIso = currentMonday.toString() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("This week", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    IconButton(onClick = { weekStartIso = weekStart.plusWeeks(1).toString() }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next week")
                    }
                }

                // Breakfast/Lunch Toggle + Shop Week Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showBreakfastLunch,
                        onClick = { showBreakfastLunch = !showBreakfastLunch },
                        label = { Text("Breakfast & Lunch", maxLines = 1) }
                    )

                    FilledTonalButton(
                        onClick = { onShopWeek(weekStart) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shop Week", maxLines = 1)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(weekDays, key = { it.toString() }) { day ->
                        WeekDayMealCard(
                            date = day,
                            isToday = day == today,
                            visibleSlots = visibleSlots,
                            entriesBySlot = visibleSlots.associateWith { slot ->
                                entriesByDateSlot[day.toString() to slot].orEmpty()
                            },
                            recipeMap = recipeMap,
                            onAddSlot = { slot -> onAddMealSlot(day, slot) },
                            onEditEntry = onEditMealSlot,
                            onOpenRecipe = onOpenRecipe
                        )
                    }
                }
            }

            MealsSubSection.RECIPES -> {
                val filteredRecipes = remember(recipes, recipeSearchQuery, selectedCategory) {
                    val q = recipeSearchQuery.trim().lowercase()
                    recipes.filter { recipe ->
                        val sourceUrl = RecipeSourceLink.extractUrl(recipe.notes)
                        val catMatches = when (selectedCategory) {
                            "All" -> true
                            "Video" -> RecipeSourceLink.isVideoUrl(sourceUrl)
                            else -> recipe.category.equals(selectedCategory, ignoreCase = true)
                        }
                        val queryMatches = q.isEmpty() ||
                            recipe.title.lowercase().contains(q) ||
                            recipe.category.lowercase().contains(q) ||
                            recipe.tagsCsv.lowercase().contains(q)
                        catMatches && queryMatches
                    }.sortedBy { it.title.lowercase() }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = recipeSearchQuery,
                        onValueChange = { recipeSearchQuery = it },
                        placeholder = { Text("Search recipes...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (recipeSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { recipeSearchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )

                    FilledTonalButton(
                        onClick = onImportRecipe,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import", maxLines = 1)
                    }

                    Button(
                        onClick = onCreateRecipe,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New", maxLines = 1)
                    }
                }

                // Category Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allCategories = remember { listOf("All", "Video") + RECIPE_CATEGORIES }
                    allCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }

                if (filteredRecipes.isEmpty()) {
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
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = if (recipes.isEmpty()) "Your Family Recipe Vault is empty" else "No recipes match your filter",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (recipes.isEmpty()) {
                                        "Save family favourites, braai marinades, and quick weeknight dinners here."
                                    } else {
                                        "Try clearing your search or choosing another category."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (recipes.isEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = onImportRecipe) {
                                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Import Text")
                                        }
                                        Button(onClick = onCreateRecipe) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add Recipe")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredRecipes, key = { it.id }) { recipe ->
                            RecipeSummaryCard(
                                recipe = recipe,
                                ingredientCount = ingredientCountByRecipe[recipe.id] ?: 0,
                                onClick = { onOpenRecipe(recipe) },
                                onPlan = { onPlanRecipe(recipe) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekDayMealCard(
    date: LocalDate,
    isToday: Boolean,
    visibleSlots: List<MealSlot>,
    entriesBySlot: Map<MealSlot, List<MealPlanEntryEntity>>,
    recipeMap: Map<String, RecipeEntity>,
    onAddSlot: (MealSlot) -> Unit,
    onEditEntry: (MealPlanEntryEntity) -> Unit,
    onOpenRecipe: (RecipeEntity) -> Unit
) {
    val dayTitleFormatter = remember { DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()) }
    val dayDateFormatter = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isToday) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = date.format(dayTitleFormatter),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = date.format(dayDateFormatter),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isToday) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            visibleSlots.forEachIndexed { idx, slot ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
                val entries = entriesBySlot[slot].orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slot.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (entries.isNotEmpty()) {
                            IconButton(
                                onClick = { onAddSlot(slot) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add ${slot.label.lowercase()}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (entries.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAddSlot(slot) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Plan ${slot.label.lowercase()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        entries.forEach { entry ->
                            val linkedRecipe = entry.recipeId?.let { recipeMap[it] }
                            val title = MealPlannerEngine.resolveMealTitle(entry, recipeMap)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (linkedRecipe != null) onOpenRecipe(linkedRecipe)
                                        else onEditEntry(entry)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (linkedRecipe != null) {
                                                Icons.Rounded.MenuBook
                                            } else {
                                                Icons.Rounded.Restaurant
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = title,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (!entry.isShared) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = "Private",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                            val metaParts = buildList {
                                                if (linkedRecipe != null) {
                                                    add(linkedRecipe.category)
                                                    val srv = entry.servingsOverride ?: linkedRecipe.servings
                                                    add("$srv servings")
                                                }
                                                entry.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
                                            }
                                            if (metaParts.isNotEmpty()) {
                                                Text(
                                                    text = metaParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { onEditEntry(entry) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit planned meal",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeSummaryCard(
    recipe: RecipeEntity,
    ingredientCount: Int,
    onClick: () -> Unit,
    onPlan: () -> Unit
) {
    val totalMinutes = recipe.prepMinutes + recipe.cookMinutes
    val isVideoRecipe = remember(recipe.notes) {
        RecipeSourceLink.isVideoUrl(RecipeSourceLink.extractUrl(recipe.notes))
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = if (recipe.isShared) Icons.Rounded.People else Icons.Rounded.Lock,
                        contentDescription = if (recipe.isShared) "Shared" else "Private",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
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
                            text = recipe.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (isVideoRecipe) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${totalMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${recipe.servings} serv • $ingredientCount ingr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onPlan,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Plan", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
