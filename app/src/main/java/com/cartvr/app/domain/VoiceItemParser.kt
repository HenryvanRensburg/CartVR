package com.cartvr.app.domain

import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import java.util.UUID

data class VoiceParsedItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: String? = null,
    val note: String? = null,
    val categoryId: String? = null
)

/**
 * Splits spoken natural-language shopping phrases into multiple items using commas and
 * English/Afrikaans connectors ("and", "en", "plus", "ook", "dan", "also", "then", "as well as")
 * while protecting compound grocery phrases like "mac and cheese" or "sout en peper".
 */
object VoiceItemParser {

    private val protectedCompoundPhrases = listOf(
        "mac and cheese",
        "macaroni and cheese",
        "salt and pepper",
        "sout en peper",
        "salt and vinegar",
        "fish and chips",
        "bread and butter",
        "brood en botter",
        "sweet and sour",
        "head and shoulders",
        "ham and cheese",
        "peanut butter and jam",
        "gin and tonic",
        "rum and coke",
        "black and white",
        "bacon and eggs",
        "spek en eiers",
        "cheese and onion",
        "strawberries and cream"
    )

    private val leadingStarterRegex = Regex(
        pattern = """^(?:please\s+add|please\s+buy|please\s+get|add|buy|get|we\s+need|i\s+need|put|koop\s+asseblief|koop\s+asb|koop|sit\s+by|voeg\s+by|kry\s+asb|kry|ons\s+kort)\s+""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val connectorSplitRegex = Regex(
        pattern = """(?:\s*[,;\n]+\s*|\s+\b(?:and|en|plus|also|ook|then|dan|as\s+well\s+as)\b\s+)""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    fun parseSpokenText(
        rawUtterance: String,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>
    ): List<VoiceParsedItem> {
        var working = rawUtterance.trim()
        if (working.isEmpty()) return emptyList()

        // Strip spoken starter commands ("Add 2L milk and eggs" -> "2L milk and eggs")
        working = leadingStarterRegex.replace(working, "").trim()
        if (working.isEmpty()) return emptyList()

        // Mask known compound phrases before splitting on "and" / "en"
        val placeholderMap = mutableMapOf<String, String>()
        protectedCompoundPhrases.forEachIndexed { index, phrase ->
            val pattern = Regex("""\b${Regex.escape(phrase)}\b""", RegexOption.IGNORE_CASE)
            val match = pattern.find(working)
            if (match != null) {
                val token = "__CARTVR_PHRASE_${index}__"
                placeholderMap[token] = match.value
                working = working.replace(pattern, token)
            }
        }

        val rawSegments = working.split(connectorSplitRegex)
        return rawSegments.mapNotNull { segment ->
            var restored = segment
            placeholderMap.forEach { (token, original) ->
                restored = restored.replace(token, original)
            }
            val cleaned = restored
                .trim()
                .trim(',', '.', ';', ':', '!', '?')
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.isEmpty() || !cleaned.any { it.isLetterOrDigit() }) {
                null
            } else {
                val parsed = SmartItemParser.parse(cleaned, categories, history)
                VoiceParsedItem(
                    name = parsed.name,
                    quantity = parsed.quantity,
                    note = parsed.note,
                    categoryId = parsed.suggestedCategoryId
                )
            }
        }
    }
}
