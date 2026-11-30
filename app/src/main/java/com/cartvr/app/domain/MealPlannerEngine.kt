package com.cartvr.app.domain

import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.data.local.entity.MealPlanEntryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.RecipeEntity
import com.cartvr.app.data.local.entity.RecipeIngredientEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val RECIPE_CATEGORIES = listOf(
    "Quick Weeknight",
    "Braai",
    "Comfort Food",
    "Salad & Sides",
    "Breakfast",
    "Baking & Treats"
)

enum class MealSlot(val key: String, val label: String) {
    BREAKFAST("breakfast", "Breakfast"),
    LUNCH("lunch", "Lunch"),
    DINNER("dinner", "Dinner");

    companion object {
        fun fromKey(key: String?): MealSlot =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: DINNER
    }
}

val QUICK_MEAL_SUGGESTIONS = listOf(
    "Braai",
    "Leftovers",
    "Takeaways",
    "Eating Out",
    "Soup & Bread",
    "Pasta Night"
)

data class RecipeIngredientDraft(
    val id: String? = null,
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val quantityText: String? = null,
    val categoryName: String? = null
)

data class PantryMatchInfo(
    val pantryItemId: String,
    val pantryName: String,
    val storageArea: String,
    val quantity: Double,
    val unit: String?
) {
    fun badgeText(): String {
        val qtyPart = ZarMoney.formatQty(quantity, unit)
        return "In $storageArea: $qtyPart"
    }
}

data class ConsolidatedIngredient(
    val key: String,
    val displayName: String,
    val combinedQuantityText: String?,
    val suggestedCategoryId: String?,
    val sourceRecipes: List<String>,
    val pantryMatch: PantryMatchInfo?,
    val defaultSelected: Boolean
)

data class IngredientSource(
    val ingredient: RecipeIngredientEntity,
    val recipeTitle: String,
    val scaleFactor: Double = 1.0
)

object MealPlannerEngine {

    private val json = Json { ignoreUnknownKeys = true }
    private val compactMetricUnits = setOf("g", "kg", "ml", "l")

    fun encodeStepsJson(steps: List<String>): String {
        val cleaned = steps.map { it.trim() }.filter { it.isNotEmpty() }
        return json.encodeToString(cleaned)
    }

    fun decodeStepsJson(stepsJson: String): List<String> {
        if (stepsJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<String>>(stepsJson)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }.getOrElse { emptyList() }
    }

    fun formatQuantity(
        quantity: Double?,
        unit: String?,
        quantityText: String?,
        scaleFactor: Double = 1.0
    ): String? {
        if (quantity != null && quantity.isFinite() && quantity > 0.0) {
            val scaled = ZarMoney.roundQty(quantity * scaleFactor.coerceAtLeast(0.1))
            val numStr = ZarMoney.formatQty(scaled)
            val cleanUnit = unit?.trim()?.ifBlank { null } ?: return numStr
            return if (cleanUnit.lowercase() in compactMetricUnits) {
                "$numStr$cleanUnit"
            } else {
                "$numStr $cleanUnit"
            }
        }
        return quantityText?.trim()?.ifBlank { null }
    }

    fun normalizeIngredientKey(rawName: String): String {
        val collapsed = rawName.trim()
            .lowercase()
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (collapsed.isEmpty()) return ""
        val words = collapsed.split(" ").toMutableList()
        val last = words.last()
        words[words.lastIndex] = singularizeWord(last)
        return words.joinToString(" ")
    }

    private fun singularizeWord(word: String): String {
        return when {
            word.length > 4 && word.endsWith("ies") -> word.dropLast(3) + "y"
            word.length > 4 && word.endsWith("oes") -> word.dropLast(2)
            word.length > 3 && word.endsWith("s") &&
                !word.endsWith("ss") &&
                !word.endsWith("us") &&
                !word.endsWith("is") -> word.dropLast(1)
            else -> word
        }
    }

    private fun normalizeUnit(rawUnit: String?): String {
        val clean = rawUnit?.trim()?.lowercase()?.ifBlank { null } ?: return ""
        return when (clean) {
            "grams", "gram" -> "g"
            "kilogram", "kilograms", "kgs" -> "kg"
            "millilitre", "millilitres", "milliliter", "milliliters", "mls" -> "ml"
            "litre", "litres", "liter", "liters", "lt", "lts" -> "l"
            "teaspoon", "teaspoons", "tsps", "tl", "teelepel", "teelepels" -> "tsp"
            "tablespoon", "tablespoons", "tbsps", "el", "eetlepel", "eetlepels" -> "tbsp"
            "cups", "koppie", "koppies" -> "cup"
            "tins", "blikkie", "blikkies" -> "tin"
            "cans" -> "can"
            "packs", "packets", "packet", "pakkie", "pakkies" -> "pack"
            "bottles", "bottel", "bottels" -> "bottle"
            "cloves", "huisie", "huisies" -> "clove"
            "slices", "skyfie", "skyfies" -> "slice"
            "pieces", "pcs", "stuk", "stukke" -> "piece"
            else -> clean
        }
    }

    private fun formatMergedUnit(normUnit: String, rawUnitSample: String?, amount: Double): String {
        if (normUnit.isEmpty()) return ZarMoney.formatQty(amount)
        val displayUnit = when (normUnit) {
            "l" -> "L"
            "g", "kg", "ml" -> normUnit
            else -> {
                val base = rawUnitSample?.trim()?.ifBlank { normUnit } ?: normUnit
                if (amount > 1.0 && !base.endsWith("s", ignoreCase = true) && base.length > 2 &&
                    normUnit !in setOf("tsp", "tbsp")
                ) {
                    "${base}s"
                } else {
                    base
                }
            }
        }
        return if (displayUnit.lowercase() in compactMetricUnits) {
            "${ZarMoney.formatQty(amount)}$displayUnit"
        } else {
            "${ZarMoney.formatQty(amount)} $displayUnit"
        }
    }

    private fun combineQuantities(sources: List<IngredientSource>): String? {
        val numericEntries = mutableListOf<Triple<Double, String, String?>>()
        val textFallbacks = linkedSetOf<String>()

        for (src in sources) {
            val q = src.ingredient.quantity
            if (q != null && q.isFinite() && q > 0.0) {
                val scaled = ZarMoney.roundQty(q * src.scaleFactor.coerceAtLeast(0.1))
                val normUnit = normalizeUnit(src.ingredient.unit)
                numericEntries += Triple(scaled, normUnit, src.ingredient.unit)
            } else {
                formatQuantity(null, src.ingredient.unit, src.ingredient.quantityText, src.scaleFactor)
                    ?.let { textFallbacks += it }
            }
        }

        val combinedParts = mutableListOf<String>()
        if (numericEntries.isNotEmpty()) {
            // Convert g+kg and ml+l into a shared base unit when mixed
            val unitsPresent = numericEntries.map { it.second }.toSet()
            val normalizedForSum = numericEntries.map { (amt, normUnit, rawUnit) ->
                when {
                    "g" in unitsPresent && "kg" in unitsPresent && normUnit == "kg" ->
                        Triple(amt * 1000.0, "g", "g")
                    "ml" in unitsPresent && "l" in unitsPresent && normUnit == "l" ->
                        Triple(amt * 1000.0, "ml", "ml")
                    else -> Triple(amt, normUnit, rawUnit)
                }
            }

            val groupedByUnit = normalizedForSum.groupBy { it.second }
            groupedByUnit.forEach { (normUnit, entries) ->
                val sum = entries.sumOf { it.first }
                val sampleRaw = entries.firstNotNullOfOrNull { it.third }
                when {
                    normUnit == "g" && sum >= 1000.0 -> {
                        combinedParts += formatMergedUnit("kg", "kg", ZarMoney.roundQty(sum / 1000.0))
                    }
                    normUnit == "ml" && sum >= 1000.0 -> {
                        combinedParts += formatMergedUnit("l", "L", ZarMoney.roundQty(sum / 1000.0))
                    }
                    else -> {
                        combinedParts += formatMergedUnit(normUnit, sampleRaw, ZarMoney.roundQty(sum))
                    }
                }
            }
        }

        combinedParts.addAll(textFallbacks)
        return combinedParts
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" + ")
    }

    fun findPantryMatch(
        normalizedKey: String,
        displayName: String,
        pantryItems: List<PantryItemEntity>
    ): PantryMatchInfo? {
        val targetKey = normalizedKey.ifBlank { normalizeIngredientKey(displayName) }
        if (targetKey.isEmpty()) return null

        val stocked = pantryItems.filter { it.deletedAt == null && it.quantity > 0.0 }
        if (stocked.isEmpty()) return null

        val exact = stocked.firstOrNull { normalizeIngredientKey(it.name) == targetKey }
        if (exact != null) {
            return PantryMatchInfo(
                pantryItemId = exact.id,
                pantryName = exact.name,
                storageArea = exact.storageArea,
                quantity = exact.quantity,
                unit = exact.unit
            )
        }

        val partial = stocked.firstOrNull { item ->
            val pantryKey = normalizeIngredientKey(item.name)
            if (pantryKey.isEmpty()) return@firstOrNull false
            val shorterLen = minOf(pantryKey.length, targetKey.length)
            if (shorterLen < 4) return@firstOrNull false
            Regex("""\b${Regex.escape(pantryKey)}\b""").containsMatchIn(targetKey) ||
                Regex("""\b${Regex.escape(targetKey)}\b""").containsMatchIn(pantryKey)
        }
        return partial?.let {
            PantryMatchInfo(
                pantryItemId = it.id,
                pantryName = it.name,
                storageArea = it.storageArea,
                quantity = it.quantity,
                unit = it.unit
            )
        }
    }

    fun buildShoppingPreview(
        sources: List<IngredientSource>,
        pantryItems: List<PantryItemEntity>,
        categories: List<CategoryEntity>,
        itemHistory: List<ItemHistoryEntity>
    ): List<ConsolidatedIngredient> {
        if (sources.isEmpty()) return emptyList()

        val grouped = sources
            .filter { it.ingredient.deletedAt == null && it.ingredient.name.isNotBlank() }
            .groupBy { normalizeIngredientKey(it.ingredient.name).ifBlank { it.ingredient.name.trim().lowercase() } }

        val consolidated = grouped.map { (key, groupSources) ->
            val firstIng = groupSources.first().ingredient
            val displayName = firstIng.name.trim()
            val combinedQty = combineQuantities(groupSources)
            val explicitCategoryName = groupSources.firstNotNullOfOrNull {
                it.ingredient.categoryName?.trim()?.ifBlank { null }
            }
            val matchedCategoryId = explicitCategoryName?.let { catName ->
                categories.firstOrNull { it.name.equals(catName, ignoreCase = true) }?.id
            } ?: SmartItemParser.parse(displayName, categories, itemHistory).suggestedCategoryId

            val pantryMatch = findPantryMatch(key, displayName, pantryItems)
            val recipeNames = groupSources.map { it.recipeTitle.trim() }.filter { it.isNotEmpty() }.distinct()

            ConsolidatedIngredient(
                key = key,
                displayName = displayName,
                combinedQuantityText = combinedQty,
                suggestedCategoryId = matchedCategoryId,
                sourceRecipes = recipeNames,
                pantryMatch = pantryMatch,
                defaultSelected = pantryMatch == null
            )
        }

        return consolidated.sortedWith(
            compareByDescending<ConsolidatedIngredient> { it.defaultSelected }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun resolveMealTitle(
        entry: MealPlanEntryEntity,
        recipeMap: Map<String, RecipeEntity>
    ): String {
        return entry.recipeId?.let { recipeMap[it]?.title }
            ?: entry.customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Planned Meal"
    }
}
