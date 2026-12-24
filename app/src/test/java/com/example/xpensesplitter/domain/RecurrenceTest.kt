package com.example.xpensesplitter.domain

import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.ExpenseDraft
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun rule(next: String, repeat: Repeat, anchor: Int) = RecurringExpense(
        "r1",
        ExpenseDraft("Rent", 1_000_00, mapOf("a" to 1_000_00), mapOf("a" to 500_00, "b" to 500_00), SplitType.EQUAL, Category.GENERAL, null, d(next)),
        repeat, anchor, d(next), "a",
    )

    @Test fun `weekly moves seven days`() {
        assertEquals(d("2026-12-31"), Recurrence.after(d("2026-12-24"), Repeat.WEEKLY, 24))
    }

    @Test fun `monthly keeps the day, using the last day of short months and going back after`() {
        assertEquals(d("2027-02-28"), Recurrence.after(d("2027-01-31"), Repeat.MONTHLY, 31))
        assertEquals(d("2027-03-31"), Recurrence.after(d("2027-02-28"), Repeat.MONTHLY, 31))
        assertEquals(d("2028-02-29"), Recurrence.after(d("2028-01-30"), Repeat.MONTHLY, 30))
        assertEquals(d("2027-01-05"), Recurrence.after(d("2026-12-05"), Repeat.MONTHLY, 5))
    }

    @Test fun `nothing is due before the next date`() {
        val due = Recurrence.due(rule("2027-01-01", Repeat.MONTHLY, 1), today = d("2026-12-31"))
        assertEquals(emptyList<LocalDate>(), due.dates)
        assertEquals(d("2027-01-01"), due.nextDate)
    }

    @Test fun `due on the day itself, and every missed one is caught up`() {
        val today = Recurrence.due(rule("2027-01-01", Repeat.MONTHLY, 1), today = d("2027-01-01"))
        assertEquals(listOf(d("2027-01-01")), today.dates)
        assertEquals(d("2027-02-01"), today.nextDate)

        val missed = Recurrence.due(rule("2026-12-03", Repeat.WEEKLY, 3), today = d("2026-12-24"))
        assertEquals(listOf(d("2026-12-03"), d("2026-12-10"), d("2026-12-17"), d("2026-12-24")), missed.dates)
        assertEquals(d("2026-12-31"), missed.nextDate)
    }

    @Test fun `a long gap is caught up a few at a time`() {
        val due = Recurrence.due(rule("2026-01-01", Repeat.WEEKLY, 1), today = d("2026-12-24"), max = 3)
        assertEquals(3, due.dates.size)
        assertEquals(d("2026-01-22"), due.nextDate)
    }

    @Test fun `copy ids are the same on every phone`() {
        assertEquals("r1_20270101", Recurrence.copyId("r1", d("2027-01-01")))
    }
}
