package com.cartvr.app.domain

import java.time.LocalDate
import java.util.Locale

enum class ServiceIntervalPreset(
    val key: String,
    val chipLabel: String,
    val defaultKm: Int,
    val defaultMonths: Long
) {
    CAR_SERVICE("car_service", "Car Service (15k / 12m)", 15_000, 12L),
    TYRE_ROTATION("tyre_rotation", "Tyres / Align (10k / 12m)", 10_000, 12L),
    CUSTOM("custom", "Custom", 10_000, 6L)
}

data class ParsedServiceInvoice(
    val serviceDate: String?,
    val mileageKm: Int?,
    val totalCost: Double?,
    val provider: String?,
    val invoiceNumber: String?,
    val phone: String?,
    val nextServiceDate: String?,
    val nextServiceKm: Int?,
    val suggestedInterval: ServiceIntervalPreset = ServiceIntervalPreset.CAR_SERVICE,
    val registrationNumber: String? = null,
    val detectedWorkSummary: String? = null
) {
    val hasAnything: Boolean
        get() = listOf(serviceDate, mileageKm, totalCost, provider, invoiceNumber).any { it != null }
}

/**
 * Offline English & Afrikaans heuristic parser for South African vehicle service invoices.
 */
object ServiceInvoiceParser {

    const val SERVICE_INTERVAL_KM = 15_000
    const val SERVICE_INTERVAL_MONTHS = 12L

    private val afrikaansAndEnglishMonths = mapOf(
        "jan" to 1, "january" to 1, "januarie" to 1,
        "feb" to 2, "february" to 2, "februarie" to 2,
        "mar" to 3, "march" to 3, "mrt" to 3, "maart" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5, "mei" to 5,
        "jun" to 6, "june" to 6, "junie" to 6,
        "jul" to 7, "july" to 7, "julie" to 7,
        "aug" to 8, "august" to 8, "augustus" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10, "okt" to 10, "oktober" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12, "des" to 12, "desember" to 12
    )

    private val dmyNumericDateRegex = Regex("""\b(\d{1,2})[/.-](\d{1,2})[/.-](\d{2,4})\b""")
    private val ymdNumericDateRegex = Regex("""\b(\d{4})[/.-](\d{1,2})[/.-](\d{1,2})\b""")
    private val textMonthDateRegex = Regex(
        """\b(\d{1,2})\s+([A-Za-z]{3,12})[,\s]+(\d{2,4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val dateLabelRegex = Regex(
        """\b(invoice\s*date|inv\s*date|service\s*date|faktuur\s*datum|faktuurdatum|date|datum)\b""",
        RegexOption.IGNORE_CASE
    )

    private val numberGroupRegex = Regex("""\b(\d{1,3}(?:[ ,.]\d{3})+|\d{3,7})\b""")
    private val kmAttachedRegex = Regex("""\b(\d{1,3}(?:[ ,.]\d{3})+|\d{3,7})\s*(?:km|kms)\b""", RegexOption.IGNORE_CASE)
    private val mileageLabelRegex = Regex(
        """\b(odometer|odo|mileage|kilometerstand|kilometres?|kilometers?|speedo|reading|km|kms)\b""",
        RegexOption.IGNORE_CASE
    )
    private val strongMileageLabelRegex = Regex(
        """\b(odometer|odo|mileage|kilometerstand|speedo|reading)\b""",
        RegexOption.IGNORE_CASE
    )

    private val moneyRegex = Regex("""R?\s?(\d{1,3}(?:[ ,]\d{3})*(?:[.,]\d{2})|\d+[.,]\d{2})""")
    private val strictAmountDueRegex = Regex(
        """\b(amount\s*due|total\s*due|balance\s*due|grand\s*total|invoice\s*total|total\s*incl|total\s*\(incl|totaal\s*verskuldig|bedrag\s*verskuldig)\b""",
        RegexOption.IGNORE_CASE
    )
    private val primaryTotalRegex = Regex(
        """\b(totaal|total)\b""",
        RegexOption.IGNORE_CASE
    )
    private val excludedTotalRegex = Regex(
        """\b(sub\s*total|subtotal|vat|btw|excl|exclusive|total\s*goods|goods\s*total)\b""",
        RegexOption.IGNORE_CASE
    )

    private val invoiceNoRegex = Regex(
        """\b(?:tax\s*invoice|invoice|inv|document|doc|belastingfaktuur|faktuur)\s*(?:no|nr|number|num|#)?\.?\s*[:#-]?\s*([A-Z]{0,4}[-/]?\d[\w/-]{2,})\b""",
        RegexOption.IGNORE_CASE
    )
    private val invoiceLabelOnlyRegex = Regex(
        """\b(?:tax\s*invoice|invoice|inv|document|doc|belastingfaktuur|faktuur)\s*(?:no|nr|number|num|#)\b""",
        RegexOption.IGNORE_CASE
    )
    private val jobNoRegex = Regex(
        """\bjob\s*(?:no|nr|card)?\.?\s*[:#-]?\s*(\w*\d\w*)\b""",
        RegexOption.IGNORE_CASE
    )
    private val alnumTokenWithDigitsRegex = Regex("""\b([A-Z]{0,4}[-/]?\d[\w/-]{2,})\b""", RegexOption.IGNORE_CASE)

    private val saPhoneRegex = Regex("""(\+27|0)[\s-]?\d{2}[\s-]?\d{3}[\s-]?\d{4}""")

    private val providerSkipRegex = Regex(
        """\b(invoice|tax|date|page|vat|btw|reg|tel|fax|cell|e-mail|email|www|http|p\.o|box|street|road|str|weg|customer|account|job)\b""",
        RegexOption.IGNORE_CASE
    )
    private val providerBonusRegex = Regex(
        """\b(motors|motor|auto|garage|service|workshop|tyremart|tyres|tires|autowiel|mercedes|toyota|vw|ford|bmw|pty|ltd|cc|engineering|diesel)\b""",
        RegexOption.IGNORE_CASE
    )
    private val tyreInvoiceRegex = Regex(
        """\b(tyremart|autowiel|wheel\s*alignment|wheel\s*balanc|rotation|copperslip|tyre|tyres|bande|wielsporing)\b""",
        RegexOption.IGNORE_CASE
    )
    private val saPlateRegex = Regex(
        """\b([A-Z]{2}\s?\d{2}\s?[A-Z]{2}\s?(?:GP|WC|ZN|EC|FS|MP|NW|LP|NC))\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(text: String, today: LocalDate = LocalDate.now()): ParsedServiceInvoice {
        val lines = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val serviceDate = extractServiceDate(lines, today)
        val mileageKm = extractMileage(lines)
        val totalCost = extractTotalCost(lines)
        val invoiceNumber = extractInvoiceNumber(lines, mileageKm)
        val phone = extractPhone(lines)
        val provider = extractProvider(lines)
        val registrationNumber = extractRegistrationNumber(lines)
        val isTyreInvoice = lines.any { tyreInvoiceRegex.containsMatchIn(it) }
        val suggestedInterval = if (isTyreInvoice) {
            ServiceIntervalPreset.TYRE_ROTATION
        } else {
            ServiceIntervalPreset.CAR_SERVICE
        }
        val detectedWorkSummary = if (isTyreInvoice) {
            buildTyreWorkSummary(lines)
        } else {
            null
        }

        return ParsedServiceInvoice(
            serviceDate = serviceDate,
            mileageKm = mileageKm,
            totalCost = totalCost,
            provider = provider,
            invoiceNumber = invoiceNumber,
            phone = phone,
            nextServiceDate = nextServiceDate(serviceDate, suggestedInterval.defaultMonths),
            nextServiceKm = nextServiceKm(mileageKm, suggestedInterval.defaultKm),
            suggestedInterval = suggestedInterval,
            registrationNumber = registrationNumber,
            detectedWorkSummary = detectedWorkSummary
        )
    }

    fun nextServiceDate(
        serviceIso: String?,
        intervalMonths: Long = SERVICE_INTERVAL_MONTHS
    ): String? {
        val clean = serviceIso?.trim()?.ifBlank { null } ?: return null
        val months = intervalMonths.coerceIn(1L, 60L)
        return runCatching {
            LocalDate.parse(clean).plusMonths(months).toString()
        }.getOrNull()
    }

    fun nextServiceKm(
        mileage: Int?,
        intervalKm: Int = SERVICE_INTERVAL_KM
    ): Int? {
        val km = mileage ?: return null
        if (km < 0 || intervalKm <= 0) return null
        return km + intervalKm
    }

    private fun extractServiceDate(lines: List<String>, today: LocalDate): String? {
        // Priority 1: labelled date line (same line or next line)
        for (i in lines.indices) {
            if (dateLabelRegex.containsMatchIn(lines[i])) {
                val sameLine = findFirstValidDateInLine(lines[i], today)
                if (sameLine != null) return sameLine.toString()
                if (i + 1 < lines.size) {
                    val nextLine = findFirstValidDateInLine(lines[i + 1], today)
                    if (nextLine != null) return nextLine.toString()
                }
            }
        }
        // Fallback: first valid date in document
        for (line in lines) {
            val found = findFirstValidDateInLine(line, today)
            if (found != null) return found.toString()
        }
        return null
    }

    private fun findFirstValidDateInLine(line: String, today: LocalDate): LocalDate? {
        val minDate = today.minusYears(15)
        val maxDate = today.plusDays(1)

        // yyyy-mm-dd / yyyy/mm/dd
        for (m in ymdNumericDateRegex.findAll(line)) {
            val y = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val d = m.groupValues[3].toIntOrNull()
            val candidate = buildValidDate(y, mo, d, minDate, maxDate)
            if (candidate != null) return candidate
        }
        // d MMM yyyy / d MMMM yyyy
        for (m in textMonthDateRegex.findAll(line)) {
            val d = m.groupValues[1].toIntOrNull()
            val mo = afrikaansAndEnglishMonths[m.groupValues[2].lowercase(Locale.US)]
            val y = normalizeYear(m.groupValues[3].toIntOrNull())
            val candidate = buildValidDate(y, mo, d, minDate, maxDate)
            if (candidate != null) return candidate
        }
        // dd/mm/yyyy / dd-mm-yyyy / dd.mm.yyyy (South African day-first)
        for (m in dmyNumericDateRegex.findAll(line)) {
            val d = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val y = normalizeYear(m.groupValues[3].toIntOrNull())
            val candidate = buildValidDate(y, mo, d, minDate, maxDate)
            if (candidate != null) return candidate
        }
        return null
    }

    private fun normalizeYear(rawYear: Int?): Int? {
        val y = rawYear ?: return null
        return if (y in 0..99) 2000 + y else y
    }

    private fun buildValidDate(
        year: Int?,
        month: Int?,
        day: Int?,
        minDate: LocalDate,
        maxDate: LocalDate
    ): LocalDate? {
        if (year == null || month == null || day == null) return null
        val parsed = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        return if (!parsed.isBefore(minDate) && !parsed.isAfter(maxDate)) parsed else null
    }

    private fun extractMileage(lines: List<String>): Int? {
        val strongCandidates = mutableListOf<Int>()
        val weakCandidates = mutableListOf<Int>()

        for (i in lines.indices) {
            val line = lines[i]
            val isStrong = strongMileageLabelRegex.containsMatchIn(line)
            val isWeak = !isStrong && mileageLabelRegex.containsMatchIn(line)

            if (isStrong || isWeak) {
                var foundOnLine = false
                for (num in extractMileageNumbersFromLine(line)) {
                    foundOnLine = true
                    if (isStrong) strongCandidates.add(num) else weakCandidates.add(num)
                }
                if (!foundOnLine && i + 1 < lines.size) {
                    for (num in extractMileageNumbersFromLine(lines[i + 1])) {
                        if (isStrong) strongCandidates.add(num) else weakCandidates.add(num)
                    }
                }
            }

            for (m in kmAttachedRegex.findAll(line)) {
                val parsed = parseIntMileageCandidate(m.groupValues[1], line, m.range)
                if (parsed != null) weakCandidates.add(parsed)
            }
        }

        if (strongCandidates.isNotEmpty()) return strongCandidates.maxOrNull()
        if (weakCandidates.isNotEmpty()) return weakCandidates.maxOrNull()
        return null
    }

    private fun extractMileageNumbersFromLine(line: String): List<Int> {
        val results = mutableListOf<Int>()
        for (m in numberGroupRegex.findAll(line)) {
            val parsed = parseIntMileageCandidate(m.groupValues[1], line, m.range)
            if (parsed != null) results.add(parsed)
        }
        return results
    }

    private fun parseIntMileageCandidate(raw: String, line: String, range: IntRange): Int? {
        // Exclude decimal money amounts such as 2288.00 or 2,288.00
        if (range.last + 1 < line.length) {
            val nextChar = line[range.last + 1]
            if (nextChar == '.' || nextChar == ',') {
                val rest = line.substring(range.last + 2)
                if (rest.length >= 2 && rest[0].isDigit() && rest[1].isDigit()) return null
            }
        }
        if (range.first > 0) {
            val prevChar = line[range.first - 1]
            if (prevChar == '/' || prevChar == '-' || prevChar == '.') return null
        }
        val digits = raw.filter { it.isDigit() }
        val value = digits.toIntOrNull() ?: return null
        return if (value in 500..2_000_000) value else null
    }

    private fun extractTotalCost(lines: List<String>): Double? {
        // Pass 1: strict Amount Due / Total Due / Grand Total / Total Incl
        for (i in lines.indices) {
            val line = lines[i]
            val twoLineAmountDue = line.equals("AMOUNT", ignoreCase = true) &&
                i + 1 < lines.size &&
                lines[i + 1].startsWith("DUE", ignoreCase = true)

            if ((strictAmountDueRegex.containsMatchIn(line) || twoLineAmountDue) &&
                !excludedTotalRegex.containsMatchIn(line)
            ) {
                val amounts = extractMoneyAmountsFromLine(line)
                if (amounts.isNotEmpty()) return amounts.last()
                if (i + 1 < lines.size) {
                    val nextAmounts = extractMoneyAmountsFromLine(lines[i + 1])
                    if (nextAmounts.isNotEmpty()) return nextAmounts.first()
                }
                if (twoLineAmountDue && i + 2 < lines.size) {
                    val next2Amounts = extractMoneyAmountsFromLine(lines[i + 2])
                    if (next2Amounts.isNotEmpty()) return next2Amounts.first()
                }
            }
        }

        // Pass 2: generic total labels without subtotal/vat/excl/total goods
        for (i in lines.indices) {
            val line = lines[i]
            if (primaryTotalRegex.containsMatchIn(line) && !excludedTotalRegex.containsMatchIn(line)) {
                val amounts = extractMoneyAmountsFromLine(line)
                if (amounts.isNotEmpty()) return amounts.last()
                if (i + 1 < lines.size) {
                    val nextAmounts = extractMoneyAmountsFromLine(lines[i + 1])
                    if (nextAmounts.isNotEmpty()) return nextAmounts.first()
                }
            }
        }

        // Pass 3: primary total labels even if excl/vat appears on same header line
        for (i in lines.indices) {
            val line = lines[i]
            if ((strictAmountDueRegex.containsMatchIn(line) || primaryTotalRegex.containsMatchIn(line)) &&
                !excludedTotalRegex.containsMatchIn(line)
            ) {
                val amounts = extractMoneyAmountsFromLine(line)
                if (amounts.isNotEmpty()) return amounts.last()
                if (i + 1 < lines.size) {
                    val nextAmounts = extractMoneyAmountsFromLine(lines[i + 1])
                    if (nextAmounts.isNotEmpty()) return nextAmounts.first()
                }
            }
        }

        // Fallback: largest plausible money amount in document
        val allAmounts = mutableListOf<Double>()
        for (line in lines) {
            allAmounts.addAll(extractMoneyAmountsFromLine(line))
        }
        return allAmounts.maxOrNull()
    }

    private fun extractMoneyAmountsFromLine(line: String): List<Double> {
        val amounts = mutableListOf<Double>()
        for (m in moneyRegex.findAll(line)) {
            val parsed = parseMoneyToken(m.groupValues[1])
            if (parsed != null && parsed >= 1.0 && parsed <= 1_000_000.0) {
                amounts.add(ZarMoney.roundZar(parsed))
            }
        }
        return amounts
    }

    private fun parseMoneyToken(raw: String): Double? {
        val compact = raw.replace(" ", "").trim()
        if (compact.isEmpty()) return null
        val lastComma = compact.lastIndexOf(',')
        val lastDot = compact.lastIndexOf('.')

        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    compact.replace(".", "").replace(',', '.')
                } else {
                    compact.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val afterComma = compact.length - lastComma - 1
                if (afterComma == 2) {
                    compact.replace(',', '.')
                } else {
                    compact.replace(",", "")
                }
            }
            else -> compact
        }
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun extractInvoiceNumber(lines: List<String>, mileageKm: Int?): String? {
        val mileageStr = mileageKm?.toString()

        for (i in lines.indices) {
            val line = lines[i]
            val direct = invoiceNoRegex.find(line)
            if (direct != null) {
                val candidate = direct.groupValues[1].trim()
                if (isValidRefCandidate(candidate, mileageStr)) return candidate
            }
            if (invoiceLabelOnlyRegex.containsMatchIn(line) && i + 1 < lines.size) {
                val nextMatch = alnumTokenWithDigitsRegex.find(lines[i + 1])
                if (nextMatch != null) {
                    val candidate = nextMatch.groupValues[1].trim()
                    if (isValidRefCandidate(candidate, mileageStr)) return candidate
                }
            }
        }

        // Fallback: Job No / Job Card
        for (line in lines) {
            val jobMatch = jobNoRegex.find(line)
            if (jobMatch != null) {
                val candidate = jobMatch.groupValues[1].trim()
                if (isValidRefCandidate(candidate, mileageStr)) return candidate
            }
        }
        return null
    }

    private fun isValidRefCandidate(candidate: String, mileageStr: String?): Boolean {
        if (candidate.length < 3 || candidate.length > 24) return false
        if (mileageStr != null && candidate.filter { it.isDigit() } == mileageStr) return false
        if (dmyNumericDateRegex.matches(candidate) || ymdNumericDateRegex.matches(candidate)) return false
        return candidate.any { it.isDigit() }
    }

    private fun extractPhone(lines: List<String>): String? {
        for (line in lines) {
            val m = saPhoneRegex.find(line)
            if (m != null) {
                val normalized = m.value.trim()
                if (normalized.isNotEmpty()) return normalized
            }
        }
        return null
    }

    private fun extractProvider(lines: List<String>): String? {
        val topLines = lines.take(8)
        var bestLine: String? = null
        var bestScore = Int.MIN_VALUE

        for (i in topLines.indices) {
            val line = topLines[i]
            if (line.length < 3 || line.length > 45) continue
            if ('@' in line) continue

            val digitCount = line.count { it.isDigit() }
            if (digitCount.toDouble() / line.length.toDouble() >= 0.30) continue
            if (providerSkipRegex.containsMatchIn(line)) continue

            var score = 0
            if (providerBonusRegex.containsMatchIn(line)) score += 3
            if (i < 3) score += 2

            val letters = line.filter { it.isLetter() }
            if (letters.isEmpty()) continue
            val upperCount = letters.count { it.isUpperCase() }
            if (upperCount.toDouble() / letters.length.toDouble() >= 0.70) score += 1

            if (score > bestScore && score > 0) {
                bestScore = score
                bestLine = line
            }
        }

        val chosen = bestLine ?: return null
        val letters = chosen.filter { it.isLetter() }
        val isAllCaps = letters.isNotEmpty() && letters.all { it.isUpperCase() }
        return if (isAllCaps) {
            chosen.lowercase(Locale.getDefault()).split(Regex("\\s+")).joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
        } else {
            chosen
        }
    }

    private fun extractRegistrationNumber(lines: List<String>): String? {
        for (line in lines) {
            val m = saPlateRegex.find(line)
            if (m != null) {
                return m.groupValues[1].uppercase(Locale.US).replace(Regex("\\s+"), " ").trim()
            }
        }
        return null
    }

    private fun buildTyreWorkSummary(lines: List<String>): String {
        val blob = lines.joinToString(" ").lowercase(Locale.US)
        val parts = buildList {
            if (blob.contains("alignment") || blob.contains("wielsporing")) add("Wheel Alignment")
            if (blob.contains("balanc")) add("Wheel Balancing")
            if (blob.contains("rotation")) add("Tyre Rotation")
        }
        return if (parts.isNotEmpty()) {
            parts.joinToString(", ")
        } else {
            "Tyre Rotation & Alignment"
        }
    }
}
