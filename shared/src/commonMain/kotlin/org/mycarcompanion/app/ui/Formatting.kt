package org.mycarcompanion.app.ui

import kotlin.math.abs
import kotlin.math.round

/** Formats a monetary value to two decimal places (no thousands separator, no currency symbol). */
fun formatMoney(value: Double): String {
    // whole cents first, so -10.50 doesn't become "-10.-49" and 9.999 doesn't become "9.100"
    val cents = round(abs(value) * 100).toLong()
    val sign = if (value < 0 && cents != 0L) "-" else ""
    return "$sign${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}

/** Dollar amount with the minus in front of the symbol: -$10.00, not $-10.00. */
fun formatUsd(value: Double): String {
    val amount = formatMoney(value)
    return if (amount.startsWith("-")) "-$${amount.drop(1)}" else "$$amount"
}

/** 48210 -> "48,210". */
fun formatThousands(value: Long): String {
    val digits = abs(value).toString().reversed().chunked(3).joinToString(",").reversed()
    return if (value < 0) "-$digits" else digits
}

fun formatOdometer(miles: Int): String = "${formatThousands(miles.toLong())} mi"

private val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** ISO date or timestamp ("2026-12-04" or "2026-12-04T10:00:00Z") -> "Dec 4, 2026"; anything else is returned as-is. */
fun formatDate(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    val parts = iso.take(10).split("-")
    val year = parts.getOrNull(0)?.toIntOrNull()
    val month = parts.getOrNull(1)?.toIntOrNull()
    val day = parts.getOrNull(2)?.toIntOrNull()
    if (year == null || month == null || day == null || month !in 1..12) return iso
    return "${monthNames[month - 1]} $day, $year"
}
