package com.example.xpensesplitter.domain

import com.example.xpensesplitter.domain.model.ExpenseSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenseChangesTest {

    private val before = ExpenseSnapshot(
        title = "Dinner", amountPaise = 120_000, paidBy = mapOf("r" to 120_000L),
        shares = mapOf("r" to 60_000L, "p" to 60_000L), splitType = "EQUAL",
        category = "food", note = null, date = LocalDate.of(2026, 12, 20),
    )

    @Test
    fun `no changes when nothing changed`() {
        assertTrue(ExpenseChanges.between(before, before).isEmpty())
    }

    @Test
    fun `money changes come first`() {
        val after = before.copy(
            title = "Dinner at Toit", amountPaise = 150_000, paidBy = mapOf("r" to 150_000L),
            shares = mapOf("r" to 75_000L, "p" to 75_000L),
        )
        val changes = ExpenseChanges.between(before, after)
        assertEquals(
            listOf(
                ExpenseChange.Amount(120_000, 150_000),
                ExpenseChange.Payers(before.paidBy, after.paidBy),
                ExpenseChange.Shares(before.shares, after.shares),
                ExpenseChange.Title("Dinner", "Dinner at Toit"),
            ),
            changes,
        )
    }

    @Test
    fun `date, category and note changes are listed`() {
        val after = before.copy(date = LocalDate.of(2026, 12, 21), category = "fun", note = "with dessert")
        assertEquals(3, ExpenseChanges.between(before, after).size)
    }

    @Test
    fun `effect shows how an edit moved one person's position`() {
        // p's share went from 600 to 750: p now owes 150 more.
        val after = before.copy(amountPaise = 150_000, paidBy = mapOf("r" to 150_000L), shares = mapOf("r" to 75_000L, "p" to 75_000L))
        assertEquals(-15_000L, ExpenseChanges.effectOn("p", before, after))
        assertEquals(15_000L, ExpenseChanges.effectOn("r", before, after))
        assertEquals(0L, ExpenseChanges.effectOn("someone-else", before, after))
    }
}
