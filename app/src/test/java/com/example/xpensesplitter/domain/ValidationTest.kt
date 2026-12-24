package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ValidationTest {

    @Test
    fun `invite codes use only the safe alphabet`() {
        val rnd = Random(1)
        repeat(1_000) {
            val code = InviteCodes.generate(rnd)
            assertEquals(8, code.length)
            assertTrue(code, code.all { it in InviteCodes.ALPHABET })
        }
        listOf('0', 'O', '1', 'I', 'L').forEach { assertFalse(it in InviteCodes.ALPHABET) }
    }

    @Test
    fun `codes are normalised from typed or scanned input`() {
        assertEquals("ABCD2345", InviteCodes.normalize(" abcd-2345 "))
        assertEquals("ABCD2345", InviteCodes.normalize("abcd 2345"))
        assertEquals("ABCD2345", InviteCodes.normalize("https://xpensesplitter.app/join/ABCD2345"))
        assertEquals("ABCD2345", InviteCodes.normalize("xpensesplitter://join?code=ABCD2345"))
        assertNull(InviteCodes.normalize("ABCD234"))
        assertNull(InviteCodes.normalize("ABCD0O1I"))
        assertNull(InviteCodes.normalize(""))
        assertEquals("ABCD-2345", InviteCodes.pretty("ABCD2345"))
    }

    @Test
    fun `upi ids`() {
        assertTrue(Validation.isValidUpi("priya@okaxis"))
        assertTrue(Validation.isValidUpi("9876543210@ybl"))
        assertTrue(Validation.isValidUpi("first.last-1@oksbi"))
        assertFalse(Validation.isValidUpi("priya"))
        assertFalse(Validation.isValidUpi("@okaxis"))
        assertFalse(Validation.isValidUpi("priya@"))
        assertFalse(Validation.isValidUpi("pri ya@okaxis"))
    }

    @Test
    fun `names are tidied`() {
        assertEquals("Priya Shah", Validation.cleanName("  Priya   Shah "))
    }

    @Test fun consistent_expense_needs_payers_and_shares_to_add_up() {
        val ok = Validation.isConsistentExpense(300, mapOf("a" to 300L), mapOf("a" to 100L, "b" to 200L))
        assertTrue(ok)
        // Shares short of the amount: counting it would leave balances off by 50 paise.
        assertFalse(Validation.isConsistentExpense(300, mapOf("a" to 300L), mapOf("a" to 100L, "b" to 150L)))
        assertFalse(Validation.isConsistentExpense(300, mapOf("a" to 200L), mapOf("a" to 300L)))
        // A negative share balanced by a larger one still adds up but is not a real split.
        assertFalse(Validation.isConsistentExpense(300, mapOf("a" to 300L), mapOf("a" to 400L, "b" to -100L)))
        assertFalse(Validation.isConsistentExpense(0, emptyMap(), emptyMap()))
        assertFalse(Validation.isConsistentExpense(300, mapOf("a" to 300L), emptyMap()))
    }
}
