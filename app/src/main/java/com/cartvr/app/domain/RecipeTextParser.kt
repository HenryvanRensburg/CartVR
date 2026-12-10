package com.cartvr.app.domain

import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity

data class ParsedRecipeDraft(
    val title: String,
    val category: String,
    val servings: Int = 4,
    val prepMinutes: Int = 15,
    val cookMinutes: Int = 30,
    val ingredients: List<RecipeIngredientDraft> = emptyList(),
    val steps: List<String> = emptyList(),
    val notes: String? = null,
    val sourceUrl: String? = null
)

/**
 * 100% offline bilingual (Afrikaans & English) recipe parser.
 * Turns pasted WhatsApp messages, notes, or web recipes (with or without section headings)
 * into structured CartVR recipes with parsed quantities, units, aisles, and steps.
 */
object RecipeTextParser {

    private enum class Section {
        NONE,
        INGREDIENTS,
        METHOD,
        NOTES
    }

    private val whatsAppHeaderRegex = Regex(
        """^\[?\d{1,2}[/\-.]\d{1,2}(?:[/\-.]\d{2,4})?,?\s+\d{1,2}:\d{2}(?:\s*[APap][Mm])?\]?\s*(?:[-–—]\s*)?[^:]{1,40}:\s*"""
    )
    private val leadingCheckboxRegex = Regex("""^(?:\[[xX\s]\]|[☐☑✅✓✔])\s*""")
    private val leadingBulletRegex = Regex("""^[•▪◦‣●○\-*–—]+\s*""")
    private val stepPrefixRegex = Regex("""^(?:(?:step|stap)\s*\d+\s*[:.)\-]?|\(?\d{1,2}[.)])\s+""", RegexOption.IGNORE_CASE)
    private val urlRegex = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("""<[^>]+>""")

    private val ingredientHeaders = setOf(
        "bestanddele", "ingredients", "jy benodig", "wat jy nodig het",
        "benodigdhede", "you will need", "what you need"
    )
    private val ingredientSubHeaders = setOf(
        "sous", "sauce", "kors", "crust", "deeg", "dough", "beslag", "batter",
        "bolaag", "topping", "vulsel", "filling", "marinade", "vir die sous",
        "vir die kors", "vir die bolaag", "for the sauce", "for the topping", "for the filling"
    )
    private val methodHeaders = setOf(
        "metode", "method", "aanwysings", "directions", "instruksies",
        "instructions", "bereiding", "voorbereiding", "maak so", "stappe", "steps"
    )
    private val notesHeaders = setOf(
        "notas", "notes", "wenke", "tips", "opmerking", "opmerkings"
    )

    private val chatFluffPrefixes = listOf(
        "hier is die resep", "here is the recipe", "here's the recipe",
        "probeer die", "try this", "enjoy", "geniet dit", "lekker eet"
    )

    // Ordered longest-first inside alternation so "tablespoons" matches before "tablespoon", etc.
    private const val UNIT_PATTERN =
        """kilograms|kilogram|kgs|kg|grams|gram|g|millilitres|milliliters|millilitre|milliliter|mls|ml|litres|liters|litre|liter|l|tablespoons|tablespoon|tbsps|tbsp|eetlepels|eetlepel|el|teaspoons|teaspoon|tsps|tsp|teelepels|teelepel|tl|koppies|koppie|cups|cup|blikkies|blikkie|pakkies|pakkie|packets|packet|packs|pack|houers|houer|bottels|bottel|bottles|bottle|huisies|huisie|cloves|clove|skyfies|skyfie|slices|slice|velle|vel|sheets|sheet|stukke|stuk|pieces|piece|tins|tin|cans|can|tubs|tub|punnet|punnets|handful|handvol|pinch|knippie|x"""

    private val numericUnitIngRegex = Regex(
        """^(\d+\s+\d+/\d+|\d+/\d+|\d+(?:[.,]\d+)?(?:\s*[-–]\s*\d+(?:[.,]\d+)?)?|[½¼¾⅓⅔])\s*($UNIT_PATTERN)?(?:\s+(?:of|van)\b)?\s+(.+)$""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val attachedMetricRegex = Regex(
        """^(\d+(?:[.,]\d+)?)\s*(kg|g|ml|l)\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val informalQtyPrefixRegex = Regex(
        """^(?:'n\s+)?(knippie|pinch|handvol|handful|skootjie|splash|bietjie|dash|knypie)(?:\s+(?:of|van))?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val articleUnitRegex = Regex(
        """^('n\s+halwe|halwe|half|'n|een|a|one)\s+($UNIT_PATTERN)\s+(?:(?:of|van)\s+)?(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val bareUnitCountRegex = Regex(
        """^(\d+)\s+([a-zA-ZÀ-ÿ][^.,;:!?]{1,45})$"""
    )

    private val cookingVerbs = setOf(
        // Afrikaans
        "bak", "droog", "meng", "klits", "roer", "verhit", "voorverhit", "sif",
        "smelt", "voeg", "gooi", "kook", "braai", "prut", "skep", "plaas",
        "sny", "kap", "rasper", "bedien", "sit", "laat", "vorm", "druk",
        "rol", "smeer", "sprinkel", "stoom", "rooster", "laat afkoel", "haal",
        "werk", "vou", "kneed", "geur", "marineer", "dreineer", "klop",
        // English
        "bake", "dry", "mix", "whisk", "stir", "heat", "preheat", "sift",
        "melt", "add", "pour", "boil", "fry", "simmer", "spoon", "place",
        "cut", "chop", "slice", "grate", "serve", "let", "leave", "shape",
        "press", "roll", "spread", "sprinkle", "steam", "roast", "grill",
        "combine", "fold", "knead", "season", "marinate", "drain", "beat",
        "cool", "grease", "line", "bring", "cover", "cook", "simmer", "top"
    )

    private val servingsRegex = Regex(
        """^(?:serves|servings|makes|yield|lewer|genoeg\s+vir|porsies)\s*:?\s*(\d{1,2})\b.*$""",
        RegexOption.IGNORE_CASE
    )
    private val prepMetaRegex = Regex(
        """^(?:prep(?:\s+time)?|voorbereiding(?:styd)?)\s*:?\s*(\d{1,3})\s*(?:min|minute|minutes|m)?\b.*$""",
        RegexOption.IGNORE_CASE
    )
    private val cookMetaRegex = Regex(
        """^(?:cook(?:\s+time)?|bake(?:\s+time)?|baktyd|gaarmaaktyd|kooktyd)\s*:?\s*(\d{1,3})\s*(?:min|minute|minutes|m)?\b.*$""",
        RegexOption.IGNORE_CASE
    )

    private val durationMinutesRegex = Regex(
        """(\d{1,3})(?:\s*[-–]\s*(\d{1,3}))?\s*(?:minute|minutes|mins|min)\b""",
        RegexOption.IGNORE_CASE
    )
    private val durationHoursRegex = Regex(
        """(\d{1,2})\s*(?:ure|uur|hours|hour|hrs|hr)\b""",
        RegexOption.IGNORE_CASE
    )
    private val ovenTempRegex = Regex(
        """(?:teen\s*|at\s*|@|tot\s*)?(\d{3})\s*(?:°\s*[cCfF]?|grade|degrees)?\b"""
    )

    fun looksLikeRecipe(rawText: String): Boolean {
        val lines = cleanLines(rawText)
        if (lines.size < 3) return false

        var hasExplicitHeader = false
        var hasCulinarySpoonOrCup = false
        var culinaryMeasuredCount = 0
        var methodStepCount = 0

        for (line in lines) {
            val headerKey = normalizeHeaderKey(line)
            if (headerKey in ingredientHeaders || headerKey in methodHeaders) {
                hasExplicitHeader = true
            }
            val parsedIng = parseIngredientLine(line, emptyList(), emptyList(), allowBareNumberItem = false)
            if (parsedIng != null) {
                culinaryMeasuredCount++
                val unitLower = parsedIng.unit?.lowercase().orEmpty()
                val qtyLower = parsedIng.quantityText?.lowercase().orEmpty()
                if (unitLower in setOf("el", "eetlepel", "eetlepels", "tl", "teelepel", "teelepels", "tbsp", "tsp", "koppie", "koppies", "cup", "cups") ||
                    qtyLower in setOf("knippie", "pinch", "handvol", "handful")
                ) {
                    hasCulinarySpoonOrCup = true
                }
            } else if (isLikelyMethodLine(line)) {
                methodStepCount++
            }
        }

        if (hasExplicitHeader && (culinaryMeasuredCount >= 2 || methodStepCount >= 1)) {
            return true
        }
        if (culinaryMeasuredCount >= 3 && methodStepCount >= 1) {
            return true
        }
        val firstEndsWithColon = lines.firstOrNull()?.endsWith(":") == true
        return culinaryMeasuredCount >= 5 && (hasCulinarySpoonOrCup && firstEndsWithColon)
    }

    fun parse(
        rawText: String,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity> = emptyList()
    ): ParsedRecipeDraft {
        val lines = cleanLines(rawText)
        if (lines.isEmpty()) {
            return ParsedRecipeDraft(
                title = "",
                category = RECIPE_CATEGORIES.first(),
                servings = 4,
                prepMinutes = 15,
                cookMinutes = 30
            )
        }

        var title: String? = null
        var servings: Int? = null
        var prepMinutes: Int? = null
        var cookMinutes: Int? = null
        var currentSection = Section.NONE

        val ingredients = mutableListOf<RecipeIngredientDraft>()
        val steps = mutableListOf<String>()
        val explicitNotes = mutableListOf<String>()

        for ((index, rawLine) in lines.withIndex()) {
            val strippedLine = stripListDecorators(rawLine)
            if (strippedLine.isBlank()) continue
            if (urlRegex.matches(strippedLine)) continue

            // Check metadata lines
            val servingsMatch = servingsRegex.matchEntire(strippedLine)
            if (servingsMatch != null) {
                servings = servingsMatch.groupValues[1].toIntOrNull()?.coerceIn(1, 50) ?: servings
                continue
            }
            val prepMatch = prepMetaRegex.matchEntire(strippedLine)
            if (prepMatch != null) {
                prepMinutes = prepMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 600) ?: prepMinutes
                continue
            }
            val cookMatch = cookMetaRegex.matchEntire(strippedLine)
            if (cookMatch != null) {
                cookMinutes = cookMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 600) ?: cookMinutes
                continue
            }

            // Check explicit section headings
            val headerKey = normalizeHeaderKey(strippedLine)
            if (headerKey in ingredientHeaders) {
                currentSection = Section.INGREDIENTS
                continue
            }
            if (headerKey in ingredientSubHeaders) {
                currentSection = Section.INGREDIENTS
                continue
            }
            if (headerKey in methodHeaders) {
                currentSection = Section.METHOD
                continue
            }
            if (headerKey in notesHeaders) {
                currentSection = Section.NOTES
                continue
            }

            // Skip chat fluff openers like "Hier is die resep:"
            val lowerStripped = strippedLine.lowercase().trimEnd(':', '!', '.')
            if (chatFluffPrefixes.any { lowerStripped.startsWith(it) } && strippedLine.split(Regex("\\s+")).size <= 7) {
                continue
            }

            if (currentSection == Section.NOTES) {
                explicitNotes += strippedLine
                continue
            }

            if (currentSection == Section.METHOD) {
                val cleanedStep = cleanStepLine(strippedLine)
                if (cleanedStep.isNotEmpty()) steps += cleanedStep
                continue
            }

            if (currentSection == Section.INGREDIENTS) {
                val candidate = stripNumberPrefixIfIngredient(strippedLine)
                val parsedIng = parseIngredientLine(
                    line = candidate,
                    categories = categories,
                    history = history,
                    allowBareNumberItem = true
                )
                if (parsedIng != null) {
                    ingredients += parsedIng
                } else if (isLikelyMethodLine(strippedLine)) {
                    // Author omitted "Method:" heading after ingredients list
                    currentSection = Section.METHOD
                    steps += cleanStepLine(strippedLine)
                } else if (candidate.split(Regex("\\s+")).size <= 6) {
                    ingredients += buildPlainIngredient(candidate, categories, history)
                } else {
                    currentSection = Section.METHOD
                    steps += cleanStepLine(strippedLine)
                }
                continue
            }

            // Heading-less / Section.NONE handling
            val looksMeasured = parseIngredientLine(
                line = stripNumberPrefixIfIngredient(strippedLine),
                categories = categories,
                history = history,
                allowBareNumberItem = true
            )
            val looksMethod = isLikelyMethodLine(strippedLine)

            if (title == null &&
                index <= 2 &&
                looksMeasured == null &&
                !looksMethod &&
                strippedLine.length <= 80 &&
                strippedLine.split(Regex("\\s+")).size <= 12
            ) {
                title = strippedLine.trimEnd(':').trim()
                continue
            }

            if (looksMeasured != null && steps.isEmpty()) {
                ingredients += looksMeasured
                continue
            }

            if (looksMethod) {
                currentSection = Section.METHOD
                steps += cleanStepLine(strippedLine)
                continue
            }

            // Short unmeasured phrase sandwiched right in ingredients (e.g. "Sout en peper", "1/2 onion" fallback)
            if (steps.isEmpty() && ingredients.isNotEmpty() && strippedLine.split(Regex("\\s+")).size <= 5) {
                ingredients += buildPlainIngredient(strippedLine, categories, history)
            } else {
                steps += cleanStepLine(strippedLine)
            }
        }

        val resolvedTitle = title
            ?.takeIf { it.isNotBlank() }
            ?: "Imported Recipe"

        val inferredCategory = inferCategory(
            title = resolvedTitle,
            ingredients = ingredients,
            steps = steps
        )

        val inferredCookMin = cookMinutes ?: inferActiveCookMinutes(steps)
        val inferredPrepMin = prepMinutes ?: if (ingredients.size >= 8) 20 else 15
        val resolvedNotes = if (explicitNotes.isNotEmpty()) {
            explicitNotes.joinToString("\n")
        } else {
            inferHelpfulOvenOrDryingNotes(steps)
        }

        return ParsedRecipeDraft(
            title = resolvedTitle,
            category = inferredCategory,
            servings = servings ?: 4,
            prepMinutes = inferredPrepMin,
            cookMinutes = inferredCookMin,
            ingredients = ingredients,
            steps = steps,
            notes = resolvedNotes
        )
    }

    private fun cleanLines(rawText: String): List<String> {
        val cleanedText = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace('‘', '\'')
            .replace('’', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&deg;", "°")
            .replace(htmlTagRegex, " ")

        return cleanedText.split('\n')
            .map { raw ->
                var line = whatsAppHeaderRegex.replace(raw.trim(), "").trim()
                // Unwrap whole-line WhatsApp *bold* or _italic_ formatting
                if ((line.startsWith("*") && line.endsWith("*") && line.length > 2) ||
                    (line.startsWith("_") && line.endsWith("_") && line.length > 2)
                ) {
                    line = line.substring(1, line.length - 1).trim()
                }
                line
            }
            .filter { line ->
                line.isNotBlank() && line.any { it.isLetterOrDigit() }
            }
    }

    private fun stripListDecorators(line: String): String {
        var cleaned = line.trim()
        repeat(2) {
            cleaned = leadingCheckboxRegex.replace(cleaned, "").trim()
            cleaned = leadingBulletRegex.replace(cleaned, "").trim()
        }
        return cleaned
    }

    private fun stripNumberPrefixIfIngredient(line: String): String {
        val m = Regex("""^(?:\(?\d{1,2}[.)]\s+)(.+)$""").matchEntire(line) ?: return line
        val rest = m.groupValues[1].trim()
        val startsWithMeasure = rest.firstOrNull()?.isDigit() == true ||
            informalQtyPrefixRegex.containsMatchIn(rest) ||
            articleUnitRegex.containsMatchIn(rest)
        return if (startsWithMeasure) rest else line
    }

    private fun normalizeHeaderKey(line: String): String {
        return line.trim()
            .trimEnd(':', '-', '—')
            .trim()
            .lowercase()
    }

    private fun cleanStepLine(line: String): String {
        return stepPrefixRegex.replace(line.trim(), "").trim()
    }

    private fun isLikelyMethodLine(line: String): Boolean {
        val withoutNumber = stepPrefixRegex.replace(line.trim(), "").trim()
        val lower = withoutNumber.lowercase()
        val words = lower.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return false

        val firstWord = words.first().trim(',', '.', ':', ';', '!', '?')
        val twoWordOpener = if (words.size >= 2) "${words[0]} ${words[1]}" else ""
        if (firstWord in cookingVerbs || twoWordOpener in cookingVerbs) {
            return true
        }

        if (stepPrefixRegex.containsMatchIn(line) && words.size >= 4) {
            return true
        }

        if (words.size >= 6 &&
            (durationMinutesRegex.containsMatchIn(lower) ||
                durationHoursRegex.containsMatchIn(lower) ||
                lower.contains("oond") ||
                lower.contains("oven") ||
                lower.contains("°c") ||
                lower.contains("teen 1") ||
                lower.contains("teen 2"))
        ) {
            return true
        }

        return false
    }

    private fun parseIngredientLine(
        line: String,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>,
        allowBareNumberItem: Boolean
    ): RecipeIngredientDraft? {
        val cleaned = stripListDecorators(line)
        if (cleaned.isEmpty()) return null

        // 1. Informal prefix: "Knippie sout", "Pinch of salt", "Handvol neute"
        informalQtyPrefixRegex.matchEntire(cleaned)?.let { m ->
            val wordQty = m.groupValues[1].replaceFirstChar {
                if (it.isLowerCase()) it.titlecase() else it.toString()
            }
            val itemName = m.groupValues[2].trim()
            return buildDraft(
                rawName = itemName,
                quantity = null,
                unit = null,
                quantityText = wordQty,
                categories = categories,
                history = history
            )
        }

        // 2. Article + unit: "'n koppie melk", "'n halwe koppie suiker"
        articleUnitRegex.matchEntire(cleaned)?.let { m ->
            val article = m.groupValues[1].lowercase()
            val qty = if (article.contains("hal")) 0.5 else 1.0
            val rawUnit = formatUnitDisplay(m.groupValues[2])
            val itemName = m.groupValues[3].trim()
            return buildDraft(
                rawName = itemName,
                quantity = qty,
                unit = rawUnit,
                quantityText = MealPlannerEngine.formatQuantity(qty, rawUnit, null),
                categories = categories,
                history = history
            )
        }

        // 3. Attached metric: "40g Klapper", "500g Botter (gesmelt)", "600ml Buttermilk"
        attachedMetricRegex.matchEntire(cleaned)?.let { m ->
            val qty = parseQuantityToken(m.groupValues[1]) ?: return@let
            val unit = formatUnitDisplay(m.groupValues[2])
            val itemName = m.groupValues[3].trim()
            return buildDraft(
                rawName = itemName,
                quantity = qty,
                unit = unit,
                quantityText = MealPlannerEngine.formatQuantity(qty, unit, null),
                categories = categories,
                history = history
            )
        }

        // 4. Number/fraction + optional kitchen unit + name: "1 Kg Self-raising meel", "1 EL Bakpoeier", "1 Koppie bruinsuiker"
        numericUnitIngRegex.matchEntire(cleaned)?.let { m ->
            val qtyToken = m.groupValues[1]
            val unitToken = m.groupValues[2].trim().ifBlank { null }
            val itemName = m.groupValues[3].trim()
            if (itemName.isBlank()) return null
            // Avoid misclassifying long instruction sentences starting with a number like "180 degrees bake..."
            if (unitToken == null && (!allowBareNumberItem || isLikelyMethodLine(itemName) || itemName.split(Regex("\\s+")).size > 7)) {
                return null
            }
            val qty = parseQuantityToken(qtyToken)
            val displayUnit = unitToken?.let { formatUnitDisplay(it) }
            val qtyText = if (qty != null) {
                MealPlannerEngine.formatQuantity(qty, displayUnit, null)
            } else {
                listOfNotNull(qtyToken, displayUnit).joinToString(" ")
            }
            return buildDraft(
                rawName = itemName,
                quantity = qty,
                unit = displayUnit,
                quantityText = qtyText,
                categories = categories,
                history = history
            )
        }

        // 5. Bare count + ingredient name: "3 eiers", "2 onions"
        if (allowBareNumberItem) {
            bareUnitCountRegex.matchEntire(cleaned)?.let { m ->
                val qty = m.groupValues[1].toDoubleOrNull() ?: return null
                val itemName = m.groupValues[2].trim()
                if (!isLikelyMethodLine(itemName) && itemName.split(Regex("\\s+")).size <= 6) {
                    return buildDraft(
                        rawName = itemName,
                        quantity = qty,
                        unit = null,
                        quantityText = ZarMoney.formatQty(qty),
                        categories = categories,
                        history = history
                    )
                }
            }
        }

        // 6. "... na smaak" / "... to taste"
        val lower = cleaned.lowercase()
        if ((lower.endsWith("na smaak") || lower.endsWith("to taste")) && cleaned.split(Regex("\\s+")).size <= 6) {
            val base = cleaned
                .replace(Regex("""\s+(?:na smaak|to taste)$""", RegexOption.IGNORE_CASE), "")
                .trim()
            val qLabel = if (lower.endsWith("na smaak")) "Na smaak" else "To taste"
            return buildDraft(
                rawName = base.ifBlank { cleaned },
                quantity = null,
                unit = null,
                quantityText = qLabel,
                categories = categories,
                history = history
            )
        }

        return null
    }

    private fun buildPlainIngredient(
        rawName: String,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>
    ): RecipeIngredientDraft = buildDraft(
        rawName = rawName,
        quantity = null,
        unit = null,
        quantityText = null,
        categories = categories,
        history = history
    )

    private fun buildDraft(
        rawName: String,
        quantity: Double?,
        unit: String?,
        quantityText: String?,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>
    ): RecipeIngredientDraft {
        val cleanDisplayName = rawName.trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

        // Strip parenthetical prep notes like "(fyn)" or "(gesmelt)" only for aisle guessing
        val baseForCategory = cleanDisplayName
            .replace(Regex("""\s*\([^)]*\)"""), "")
            .trim()
            .ifBlank { cleanDisplayName }

        val aisleId = SmartItemParser.parse(baseForCategory, categories, history).suggestedCategoryId
        val aisleName = aisleId?.let { id -> categories.firstOrNull { it.id == id }?.name }

        return RecipeIngredientDraft(
            id = null,
            name = cleanDisplayName,
            quantity = quantity,
            unit = unit,
            quantityText = quantityText,
            categoryName = aisleName
        )
    }

    private fun parseQuantityToken(raw: String): Double? {
        val clean = raw.trim().replace(",", ".")
        when (clean) {
            "½" -> return 0.5
            "¼" -> return 0.25
            "¾" -> return 0.75
            "⅓" -> return 0.33
            "⅔" -> return 0.67
        }
        // Range like "1-2" or "1–2": pick upper bound for shopping coverage
        if (clean.contains('-') || clean.contains('–')) {
            val parts = clean.split(Regex("""[-–]""")).mapNotNull { it.trim().toDoubleOrNull() }
            if (parts.isNotEmpty()) return parts.max()
        }
        // Mixed fraction "1 1/2"
        val mixed = Regex("""^(\d+)\s+(\d+)/(\d+)$""").matchEntire(clean)
        if (mixed != null) {
            val whole = mixed.groupValues[1].toDoubleOrNull() ?: return null
            val num = mixed.groupValues[2].toDoubleOrNull() ?: return null
            val den = mixed.groupValues[3].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            return ZarMoney.roundQty(whole + num / den)
        }
        // Simple fraction "1/2"
        val frac = Regex("""^(\d+)/(\d+)$""").matchEntire(clean)
        if (frac != null) {
            val num = frac.groupValues[1].toDoubleOrNull() ?: return null
            val den = frac.groupValues[2].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            return ZarMoney.roundQty(num / den)
        }
        return clean.toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    private fun formatUnitDisplay(rawUnit: String): String {
        val trimmed = rawUnit.trim()
        return when (trimmed.lowercase()) {
            "kg", "kilogram", "kilograms", "kgs" -> "kg"
            "g", "gram", "grams" -> "g"
            "ml", "mls", "millilitre", "millilitres", "milliliter", "milliliters" -> "ml"
            "l", "liter", "liters", "litre", "litres" -> "L"
            "el" -> "EL"
            "tl" -> "tl"
            else -> trimmed
        }
    }

    private fun inferCategory(
        title: String,
        ingredients: List<RecipeIngredientDraft>,
        steps: List<String>
    ): String {
        val blob = buildString {
            append(title).append(' ')
            ingredients.forEach { append(it.name).append(' ') }
            steps.forEach { append(it).append(' ') }
        }.lowercase()

        return when {
            listOf(
                "beskuit", "rusk", "koek", "cake", "tert", "tart", "melktert",
                "muffin", "scone", "skon", "biscuit", "brownie", "poeding", "pudding",
                "bakpoeier", "self-raising", "bruismeel", "koekies", "fudge"
            ).any { it in blob } -> "Baking & Treats"

            listOf(
                "braai", "potjie", "potbrood", "roosterkoek", "sosatie",
                "boerewors", "marinade", "tjops", "kole", "coals", "skilpaadjies"
            ).any { it in blob } -> "Braai"

            listOf(
                "ontbyt", "breakfast", "omelet", "omelette", "plaatkoekies",
                "pancake", "flapjack", "hawermout", "oats", "granola", "french toast"
            ).any { it in blob } -> "Breakfast"

            listOf(
                "slaai", "salad", "byslaai", "aartappelslaai", "coleslaw", "slaw",
                "roast veg", "bykos"
            ).any { it in blob } -> "Salad & Sides"

            listOf(
                "bobotie", "bredie", "kerrie", "curry", "pastei", "pie", "lasagne",
                "lasagna", "sop", "soup", "stew", "mac and cheese", "samp", "vetkoek",
                "shepherd", "casserole"
            ).any { it in blob } -> "Comfort Food"

            else -> "Quick Weeknight"
        }
    }

    private fun inferActiveCookMinutes(steps: List<String>): Int {
        var totalActive = 0
        for (step in steps) {
            val minMatches = durationMinutesRegex.findAll(step)
            for (m in minMatches) {
                val upper = (m.groupValues[2].ifBlank { m.groupValues[1] }).toIntOrNull() ?: continue
                if (upper in 1..240) {
                    totalActive += upper
                }
            }
        }
        return if (totalActive in 1..300) totalActive else 30
    }

    private fun inferHelpfulOvenOrDryingNotes(steps: List<String>): String? {
        if (steps.isEmpty()) return null
        val temps = mutableListOf<String>()
        val extras = mutableListOf<String>()

        for (step in steps) {
            ovenTempRegex.findAll(step).forEach { m ->
                val tempNum = m.groupValues[1].toIntOrNull()
                if (tempNum != null && tempNum in 60..260) {
                    val formatted = "${tempNum}°C"
                    if (formatted !in temps) temps += formatted
                }
            }
            val lower = step.lowercase()
            if (lower.contains("droog") || lower.contains("dry") || lower.contains("rus") || lower.contains("chill")) {
                durationHoursRegex.find(step)?.let { hm ->
                    val hrs = hm.groupValues[1]
                    val prefix = if (lower.contains("droog") || lower.contains("dry")) "Droog" else "Rest"
                    extras += "$prefix: ~${hrs}h"
                }
            }
        }

        val parts = buildList {
            if (temps.isNotEmpty()) add("Oven: ${temps.joinToString(" / ")}")
            addAll(extras.distinct())
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }
}
