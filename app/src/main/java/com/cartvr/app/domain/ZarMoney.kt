package com.cartvr.app.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

object ZarMoney {

    private val symbols = DecimalFormatSymbols(Locale.US)
    private val wholeFormat = DecimalFormat("#,##0", symbols)
    private val centsFormat = DecimalFormat("#,##0.00", symbols)
    private val editFormat = DecimalFormat("0.00", symbols)

    fun roundZar(value: Double): Double {
        if (!value.isFinite()) return 0.0
        val cents = (value.coerceAtLeast(0.0) * 100.0).roundToLong()
        return cents / 100.0
    }

    fun sumZar(values: Iterable<Double?>): Double {
        var totalCents = 0L
        for (value in values) {
            if (value != null && value.isFinite() && value > 0.0) {
                totalCents += (value * 100.0).roundToLong()
            }
        }
        return totalCents / 100.0
    }

    fun formatZar(amount: Double, alwaysShowCents: Boolean = false): String {
        val cents = (roundZar(amount) * 100.0).roundToLong()
        val rounded = cents / 100.0
        return if (!alwaysShowCents && cents % 100L == 0L) {
            "R${wholeFormat.format(rounded)}"
        } else {
            "R${centsFormat.format(rounded)}"
        }
    }

    fun formatInput(amount: Double?): String {
        if (amount == null || !amount.isFinite() || amount <= 0.0) return ""
        val cents = (roundZar(amount) * 100.0).roundToLong()
        return if (cents % 100L == 0L) {
            (cents / 100L).toString()
        } else {
            editFormat.format(cents / 100.0)
        }
    }

    fun parseZarInput(raw: String): Double? {
        val cleaned = raw.trim()
            .removePrefix("R")
            .removePrefix("r")
            .replace(" ", "")
            .replace(",", ".")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (!parsed.isFinite() || parsed < 0.0) return null
        val rounded = roundZar(parsed)
        return if (rounded == 0.0) null else rounded
    }

    fun roundQty(value: Double): Double {
        if (!value.isFinite()) return 0.0
        val scaled = (value.coerceAtLeast(0.0) * 100.0).roundToLong()
        return scaled / 100.0
    }

    fun formatQty(value: Double, unit: String? = null): String {
        val rounded = roundQty(value)
        val scaled = (rounded * 100.0).roundToLong()
        val numStr = when {
            scaled % 100L == 0L -> (scaled / 100L).toString()
            scaled % 10L == 0L -> String.format(Locale.US, "%.1f", rounded)
            else -> String.format(Locale.US, "%.2f", rounded)
        }
        val cleanUnit = unit?.trim()?.ifBlank { null }
        return if (cleanUnit != null) "$numStr $cleanUnit" else numStr
    }
}
