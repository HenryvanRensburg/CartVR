package com.cartvr.app.domain

import java.net.URI

/**
 * Zero-migration helper that encodes, extracts, and displays a recipe's source or video link
 * inside the synced [com.cartvr.app.data.local.entity.RecipeEntity.notes] column.
 */
object RecipeSourceLink {

    private const val PREFIX = "[source_url:"
    private const val SUFFIX = "]"
    private val sourceLineRegex = Regex("""(?im)^\[source_url:([^\]]+)\]\s*$""")

    fun extractUrl(notes: String?): String? {
        if (notes.isNullOrBlank()) return null
        val match = sourceLineRegex.find(notes) ?: return null
        return match.groupValues[1].trim().takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
    }

    fun stripSourceLine(notes: String?): String {
        if (notes.isNullOrBlank()) return ""
        return notes.lines()
            .filterNot { sourceLineRegex.matches(it.trim()) }
            .joinToString("\n")
            .trim()
    }

    fun mergeNotes(plainNotes: String?, sourceUrl: String?): String? {
        val cleanedNotes = stripSourceLine(plainNotes)
        val cleanedUrl = normalizeUrl(sourceUrl)
        return when {
            cleanedNotes.isNotEmpty() && cleanedUrl != null -> "$cleanedNotes\n\n$PREFIX$cleanedUrl$SUFFIX"
            cleanedUrl != null -> "$PREFIX$cleanedUrl$SUFFIX"
            cleanedNotes.isNotEmpty() -> cleanedNotes
            else -> null
        }
    }

    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("www.", ignoreCase = true) -> "https://$trimmed"
            else -> trimmed.takeIf { it.contains('.') && !it.contains(' ') }?.let { "https://$it" }
        }
    }

    fun shouldOpenInBrowser(url: String?): Boolean {
        val host = hostOf(url) ?: return false
        return host == "facebook.com" || host.endsWith(".facebook.com") ||
            host == "fb.watch" || host == "fb.com" || host.endsWith(".fb.com") ||
            host == "instagram.com" || host.endsWith(".instagram.com") ||
            host == "tiktok.com" || host.endsWith(".tiktok.com")
    }

    fun isYouTubeUrl(url: String?): Boolean {
        val host = hostOf(url) ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtu.be" || host.endsWith(".youtu.be")
    }

    fun isVideoUrl(url: String?): Boolean {
        val normalized = normalizeUrl(url) ?: return false
        val lower = normalized.lowercase()
        val host = hostOf(normalized) ?: return false
        if (host == "fb.watch" || host == "youtu.be" || host == "tiktok.com" || host.endsWith(".tiktok.com")) {
            return true
        }
        if (host == "youtube.com" || host.endsWith(".youtube.com")) {
            return lower.contains("/watch") || lower.contains("/shorts/") || lower.contains("/live/")
        }
        if (host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.com") {
            return lower.contains("/reel/") ||
                lower.contains("/reels/") ||
                lower.contains("/watch") ||
                lower.contains("/videos/") ||
                lower.contains("/share/r/") ||
                lower.contains("/share/v/")
        }
        if (host == "instagram.com" || host.endsWith(".instagram.com")) {
            return lower.contains("/reel/") || lower.contains("/reels/") || lower.contains("/tv/")
        }
        return false
    }

    fun isGenericLoginUrl(url: String?): Boolean {
        val lower = url?.lowercase().orEmpty()
        if (lower.isBlank()) return true
        return lower.contains("/login") ||
            lower.contains("login.php") ||
            lower.contains("/accounts/login") ||
            lower.contains("/checkpoint") ||
            lower == "about:blank"
    }

    fun sourceLabel(url: String): String {
        val host = hostOf(url).orEmpty()
        return when {
            host == "fb.watch" || host == "fb.com" || host == "facebook.com" || host.endsWith(".facebook.com") ->
                if (isVideoUrl(url)) "Watch on Facebook" else "Open on Facebook"
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                "Watch on YouTube"
            host == "tiktok.com" || host.endsWith(".tiktok.com") ->
                "Watch on TikTok"
            host == "instagram.com" || host.endsWith(".instagram.com") ->
                if (isVideoUrl(url)) "Watch on Instagram" else "Open on Instagram"
            else -> "Open Original Link"
        }
    }

    fun displayHost(url: String?): String {
        return hostOf(url)?.removePrefix("www.")?.removePrefix("m.") ?: "Recipe Browser"
    }

    private fun hostOf(url: String?): String? {
        val normalized = normalizeUrl(url) ?: return null
        return runCatching {
            URI(normalized).host?.lowercase()
        }.getOrNull()
    }
}
