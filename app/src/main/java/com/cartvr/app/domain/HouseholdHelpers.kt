package com.cartvr.app.domain

val CHECKLIST_CATEGORIES = listOf(
    "Holiday & Travel",
    "Camping & Braai",
    "Hosting Guests",
    "Weekend Getaway",
    "Home & Emergency"
)

val CHECKLIST_SUGGESTED_SECTIONS = listOf(
    "Clothes",
    "Food & Cooler",
    "Car & Gear",
    "Before Leaving Home",
    "Toiletries & Meds",
    "General"
)

enum class LogbookCategory(val key: String, val label: String) {
    HOME("home", "Home & Appliances"),
    VEHICLES("vehicles", "Vehicles"),
    PETS("pets", "Pets"),
    CONTRACTORS("contractors", "Trusted Contractors");

    companion object {
        fun fromKey(key: String?): LogbookCategory =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: HOME
    }
}

val PINBOARD_CATEGORIES = listOf(
    "Wi-Fi & Alarms",
    "Clothing & Shoe Sizes",
    "Favourite Takeaways",
    "Emergency Contacts",
    "General"
)

object HouseholdHelpers {

    fun normalizeDialNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (hasPlus) "+$digits" else digits
    }

    /**
     * Converts South African local mobile/landline numbers (e.g. `082 555 1234`)
     * into clean international WhatsApp URLs (`https://wa.me/27825551234`).
     */
    fun buildWhatsAppUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return null

        val normalized = when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") && digits.length >= 9 -> "27${digits.drop(1)}"
            else -> digits
        }
        return "https://wa.me/$normalized"
    }

    fun formatKm(km: Int): String {
        val raw = km.coerceAtLeast(0).toString()
        if (raw.length <= 3) return "$raw km"
        val sb = StringBuilder()
        var count = 0
        for (i in raw.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(' ')
            sb.append(raw[i])
            count++
        }
        return "${sb.reverse()} km"
    }
}

data class LogbookServiceDetails(
    val serviceMileageKm: Int? = null,
    val serviceCost: Double? = null,
    val serviceProvider: String? = null,
    val invoiceNumber: String? = null,
    val nextServiceKm: Int? = null
)
