package com.example.xpensesplitter.domain

/**
 * Money is always whole paise in a [Long]. This object parses what people type and
 * formats amounts in rupees with Indian digit grouping (₹1,25,000.50).
 */
object Money {
    /** ₹100 crore. Far above any shared bill and far below Long overflow in split maths. */
    const val MAX_PAISE: Long = 100_000_000_000L

    private const val MINUS = '\u2212'

    fun format(paise: Long, alwaysShowPaise: Boolean = false, absolute: Boolean = false): String {
        val negative = paise < 0 && !absolute
        val abs = if (paise == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(paise)
        val rupees = abs / 100
        val rem = (abs % 100).toInt()
        val body = buildString {
            append('₹')
            append(groupIndian(rupees))
            if (rem != 0 || alwaysShowPaise) {
                append('.')
                append(rem.toString().padStart(2, '0'))
            }
        }
        return if (negative) "$MINUS$body" else body
    }

    /** The form shown in an amount field: no symbol, no grouping, no trailing zeros. */
    fun toInput(paise: Long): String {
        if (paise <= 0) return ""
        val rupees = paise / 100
        val rem = (paise % 100).toInt()
        return when {
            rem == 0 -> rupees.toString()
            rem % 10 == 0 -> "$rupees.${rem / 10}"
            else -> "$rupees.${rem.toString().padStart(2, '0')}"
        }
    }

    fun groupIndian(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groups = ArrayList<String>()
        var end = rest.length
        while (end > 0) {
            val start = maxOf(0, end - 2)
            groups.add(rest.substring(start, end))
            end = start
        }
        return groups.asReversed().joinToString(",") + "," + last3
    }

    /**
     * Parses "900", "900.5", "1,25,000.50" or "₹ 1,25,000.50" into paise.
     * Returns null for anything that is not a non-negative amount with at most two
     * decimals and at most [MAX_PAISE]. Zero is returned as 0 so callers can explain it.
     */
    fun parse(input: String): Long? {
        val cleaned = input.trim().removePrefix("₹").replace(",", "").replace(" ", "")
        if (cleaned.isEmpty() || cleaned == ".") return null
        if (!cleaned.all { it.isDigit() || it == '.' }) return null
        val parts = cleaned.split('.')
        if (parts.size > 2) return null
        val whole = parts[0].ifEmpty { "0" }
        val fraction = parts.getOrElse(1) { "" }
        if (fraction.length > 2) return null
        if (whole.length > 12) return null
        val rupees = whole.toLong()
        val paise = fraction.padEnd(2, '0').ifEmpty { "00" }.toLong()
        val total = rupees * 100 + paise
        return if (total > MAX_PAISE) null else total
    }

    /** "33.33" -> 3333 basis points. Null if not between 0 and 100 with at most two decimals. */
    fun parsePercent(input: String): Int? {
        val cleaned = input.trim().removeSuffix("%").trim()
        if (cleaned.isEmpty() || cleaned == ".") return null
        if (!cleaned.all { it.isDigit() || it == '.' }) return null
        val parts = cleaned.split('.')
        if (parts.size > 2 || parts.getOrElse(1) { "" }.length > 2 || parts[0].length > 3) return null
        val bp = parts[0].ifEmpty { "0" }.toInt() * 100 + parts.getOrElse(1) { "" }.padEnd(2, '0').toInt()
        return if (bp > 10_000) null else bp
    }

    fun formatPercent(basisPoints: Int): String {
        val whole = basisPoints / 100
        val rem = basisPoints % 100
        return when {
            rem == 0 -> whole.toString()
            rem % 10 == 0 -> "$whole.${rem / 10}"
            else -> "$whole.${rem.toString().padStart(2, '0')}"
        }
    }
}
