package com.cartvr.app.domain

import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import java.util.UUID

data class ParsedImportLine(
    val id: String = UUID.randomUUID().toString(),
    val rawText: String,
    val cleanedText: String,
    val parsedItem: ParsedItemInput,
    val selectedByDefault: Boolean,
    val fluffReason: String? = null
)

/**
 * Cleans pasted or shared text from WhatsApp chats, Notes, and recipe web pages into
 * checkable grocery/task lines while auto-unchecking likely greetings and chat fluff.
 */
object TextImportParser {

    private val whatsAppHeaderRegex = Regex(
        """^\[?\d{1,2}[/\-.]\d{1,2}(?:[/\-.]\d{2,4})?,?\s+\d{1,2}:\d{2}(?:\s*[APap][Mm])?\]?\s*(?:[-–—]\s*)?[^:]{1,40}:\s*"""
    )
    private val leadingCheckboxRegex = Regex("""^(?:\[[xX\s]\]|[☐☑✅✓✔-])\s*""")
    private val leadingNumberingRegex = Regex("""^(?:\(?\d{1,3}[.):]|\([a-zA-Z]\)|[a-zA-Z]\))\s+""")
    private val leadingBulletRegex = Regex("""^[•▪◦‣●○\-*–—]+\s*""")
    private val urlRegex = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)

    private val chatFluffPrefixes = listOf(
        "hi ", "hi,", "hi!", "hey ", "hey,", "hello", "hallo",
        "more ", "môre", "good morning", "goeie more", "goeie môre",
        "please grab", "please get", "please buy", "can you", "could you",
        "pls ", "please ", "asb", "asseblief",
        "kan jy", "kan jy asb", "koop asb", "kry asb", "gaan kry",
        "thanks", "thank you", "thx", "dankie", "baie dankie",
        "love you", "lief vir jou",
        "shopping list", "grocery list", "ingredients", "inkopielys", "boodskap"
    )

    private val exactChatFluff = setOf(
        "hi", "hey", "hello", "hallo", "more", "môre", "please", "pls",
        "asb", "asseblief", "thanks", "thank you", "thx", "dankie",
        "baie dankie", "love you", "lief vir jou", "shopping list",
        "grocery list", "ingredients", "inkopielys", "boodskap"
    )

    fun parseSharedText(
        rawText: String,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>
    ): List<ParsedImportLine> {
        val rawLines = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val expandedLines = if (rawLines.size == 1) {
            val single = rawLines.first()
            if (single.contains(",") || single.contains(";")) {
                val parts = single.split(Regex("[,;]+"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (parts.size > 1 && parts.all { it.split(Regex("\\s+")).size <= 8 }) {
                    parts
                } else {
                    rawLines
                }
            } else {
                rawLines
            }
        } else {
            rawLines
        }

        val results = mutableListOf<ParsedImportLine>()
        for (line in expandedLines) {
            var cleaned = whatsAppHeaderRegex.replace(line, "").trim()
            // Loop briefly in case both a checkbox and bullet/number appear, e.g. "- [ ] 1. Milk"
            repeat(3) {
                cleaned = leadingBulletRegex.replace(cleaned, "").trim()
                cleaned = leadingCheckboxRegex.replace(cleaned, "").trim()
                cleaned = leadingNumberingRegex.replace(cleaned, "").trim()
            }
            if (cleaned.isBlank()) continue

            // Skip lines made purely of emojis/punctuation with no letters or digits
            if (!cleaned.any { it.isLetterOrDigit() }) continue

            val fluffReason = detectChatFluff(cleaned)
            val parsed = SmartItemParser.parse(cleaned, categories, history)
            results += ParsedImportLine(
                rawText = line,
                cleanedText = cleaned,
                parsedItem = parsed,
                selectedByDefault = fluffReason == null,
                fluffReason = fluffReason
            )
        }
        return results
    }

    private fun detectChatFluff(cleaned: String): String? {
        val lower = cleaned.trim().lowercase()
        if (urlRegex.containsMatchIn(lower)) return "Link"
        if (lower.endsWith(":") || lower.endsWith("?")) return "Header / message"
        val strippedPunct = lower.trimEnd('!', '.', ':', ',', '?')
        if (strippedPunct in exactChatFluff) return "Chat greeting"
        if (chatFluffPrefixes.any { prefix ->
                strippedPunct == prefix.trim() || lower.startsWith(prefix)
            } && strippedPunct.split(Regex("\\s+")).size <= 7
        ) {
            return "Chat message"
        }
        return null
    }
}
