package com.example.xpensesplitter.domain

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/** Rules shared by the app and mirrored in firestore.rules. */
object Validation {
    const val NAME_MAX = 60
    const val TITLE_MAX = 80
    const val NOTE_MAX = 500

    // Same pattern as validUpi() in firestore.rules.
    private val upiPattern = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9.-]{1,63}$")
    private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun isValidUpi(value: String) = upiPattern.matches(value.trim())

    fun isPlausibleEmail(value: String) = emailPattern.matches(value.trim())

    fun cleanName(value: String) = value.trim().replace(Regex("\\s+"), " ")

    /**
     * Whether a stored expense can be counted: a positive amount within range, every
     * payment and share positive, and payers and shares each adding up to the amount.
     * firestore.rules cannot sum a map, so an expense written by a faulty client is
     * checked here; counting one that fails would leave balances not adding up to zero.
     */
    fun isConsistentExpense(amountPaise: Long, paidBy: Map<String, Long>, shares: Map<String, Long>): Boolean {
        if (amountPaise <= 0 || amountPaise > Money.MAX_PAISE) return false
        if (paidBy.isEmpty() || shares.isEmpty()) return false
        if (paidBy.values.any { it <= 0 || it > amountPaise } || shares.values.any { it <= 0 || it > amountPaise }) return false
        return paidBy.values.sum() == amountPaise && shares.values.sum() == amountPaise
    }
}

/**
 * Invite codes: 8 characters from an alphabet without 0/O, 1/I/L, so they survive
 * being read aloud or typed from a screenshot. 31^8 ≈ 8.5 × 10^11 combinations.
 */
object InviteCodes {
    const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val LENGTH = 8

    private val secure = SecureRandom().asKotlinRandom()

    fun generate(random: Random = secure): String =
        buildString(LENGTH) { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }

    /**
     * Turns what someone typed or scanned into a code: takes the part after the last
     * '/' or '=' (so a share link works), upper-cases it and drops spaces and dashes.
     * Returns null if the result can't be a code.
     */
    fun normalize(input: String): String? {
        val tail = input.trim().substringAfterLast('/').substringAfterLast('=')
        val cleaned = tail.uppercase().filter { !it.isWhitespace() && it != '-' }
        return cleaned.takeIf { it.length == LENGTH && it.all { c -> c in ALPHABET } }
    }

    /** "ABCD2345" -> "ABCD-2345" for display. */
    fun pretty(code: String) = if (code.length == LENGTH) code.take(4) + "-" + code.drop(4) else code
}
