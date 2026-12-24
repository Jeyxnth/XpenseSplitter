package com.example.xpensesplitter.ui.expense

import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenseFormLogicTest {
    private val people = listOf("a", "b", "c")
    private val day = LocalDate.of(2026, 12, 20)
    private fun form(vararg pairs: Pair<String, String>) =
        ExpenseFormLogic.new("a", people, day).copy(amountText = "100", title = "Cab").let { f ->
            if (pairs.isEmpty()) f else f.copy(values = pairs.toMap())
        }

    private fun ok(f: ExpenseForm) = (ExpenseFormLogic.toDraft(f, people) as ExpenseFormLogic.Result.Ok).draft

    @Test fun `a new expense is paid by me and split equally, leftover paise in order`() {
        val d = ok(form())
        assertEquals(mapOf("a" to 10_000L), d.paidBy)
        assertEquals(mapOf("a" to 3_334L, "b" to 3_333L, "c" to 3_333L), d.shares)
        assertEquals(10_000L, d.shares.values.sum())
    }

    @Test fun `missing amount and title are reported before anything else`() {
        assertEquals(FormProblem.AMOUNT_MISSING, (ExpenseFormLogic.toDraft(form().copy(amountText = ""), people) as ExpenseFormLogic.Result.Problem).problem)
        assertEquals(FormProblem.TITLE_MISSING, (ExpenseFormLogic.toDraft(form().copy(title = "  "), people) as ExpenseFormLogic.Result.Problem).problem)
    }

    @Test fun `nobody ticked is a problem`() {
        val p = ExpenseFormLogic.toDraft(form().copy(included = emptySet()), people) as ExpenseFormLogic.Result.Problem
        assertEquals(FormProblem.NOBODY_SHARES, p.problem)
    }

    @Test fun `exact amounts show what is left and must add up`() {
        val f = form("a" to "50", "b" to "20").copy(splitType = SplitType.EXACT)
        assertEquals(SplitStatus.RupeesLeft(3_000), ExpenseFormLogic.status(f, people))
        assertEquals(FormProblem.SPLIT_OFF, (ExpenseFormLogic.toDraft(f, people) as ExpenseFormLogic.Result.Problem).problem)
        assertEquals(SplitStatus.Ok, ExpenseFormLogic.status(f.copy(values = f.values + ("c" to "30")), people))
    }

    @Test fun `several payers must add up to the amount`() {
        val f = form().copy(payerAmounts = mapOf("a" to "60", "b" to "30"))
        assertEquals(FormProblem.PAYERS_OFF, (ExpenseFormLogic.toDraft(f, people) as ExpenseFormLogic.Result.Problem).problem)
        assertEquals(mapOf("a" to 6_000L, "b" to 4_000L), ok(f.copy(payerAmounts = mapOf("a" to "60", "b" to "40"))).paidBy)
    }

    @Test fun `editing recovers weights and percentages from stored paise`() {
        val shares = mapOf("a" to 50_000L, "b" to 25_000L, "c" to 25_000L)
        val e = Expense("e", "Villa", 1_00_000, mapOf("a" to 1_00_000L), shares, SplitType.SHARES, Category.STAY, null, day, "a", null, null)
        val f = ExpenseFormLogic.fromExpense(e)
        assertEquals(SplitType.SHARES, f.splitType)
        assertEquals(mapOf("a" to "2", "b" to "1", "c" to "1"), f.values)
        assertTrue(ExpenseFormLogic.sameAs(ok(f.copy()), e))

        val p = ExpenseFormLogic.fromExpense(e.copy(splitType = SplitType.PERCENT))
        assertEquals(mapOf("a" to "50", "b" to "25", "c" to "25"), p.values)
    }

    @Test fun `weights that can't be recovered open as exact amounts with the same paise`() {
        val shares = mapOf("a" to 3_334L, "b" to 3_333L, "c" to 3_333L)
        val e = Expense("e", "Cab", 10_000, mapOf("a" to 10_000L), shares, SplitType.SHARES, Category.TRAVEL, null, day, "a", null, null)
        val f = ExpenseFormLogic.fromExpense(e)
        assertEquals(SplitType.EXACT, f.splitType)
        assertEquals(shares, ok(f).shares)
    }

    @Test fun `percentages worked back always add up to 100`() {
        val bp = ExpenseFormLogic.percentBack(mapOf("a" to 3_334L, "b" to 3_333L, "c" to 3_333L), 10_000)
        assertEquals(10_000, bp.values.sum())
    }

    @Test fun preview_matches_what_is_saved_including_leftover_paise() {
        val f = ExpenseFormLogic.new("a", listOf("a", "b", "c"), LocalDate.of(2026, 12, 24)).copy(amountText = "100")
        val p = ExpenseFormLogic.preview(f, listOf("a", "b", "c"))!!
        assertEquals(10_000L, p.values.sum())
        assertEquals(listOf(3334L, 3333L, 3333L), listOf(p["a"], p["b"], p["c"]))
        val shares = f.copy(amountText = "3000", splitType = SplitType.SHARES, values = mapOf("a" to "2", "b" to "1", "c" to "0"))
        assertEquals(mapOf("a" to 200_000L, "b" to 100_000L), ExpenseFormLogic.preview(shares, listOf("a", "b", "c")))
        assertEquals(null, ExpenseFormLogic.preview(f.copy(amountText = ""), listOf("a", "b", "c")))
    }
}
