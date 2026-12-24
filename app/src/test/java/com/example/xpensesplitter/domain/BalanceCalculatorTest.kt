package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceCalculatorTest {

    private fun expense(paidBy: Map<String, Long>, shares: Map<String, Long>) =
        LedgerExpense(paidBy = paidBy, shares = shares)

    private fun equalExpense(payer: String, total: Long, participants: List<String>): LedgerExpense {
        val shares = (SplitCalculator.split(total, SplitSpec.Equal(participants)) as SplitOutcome.Ok).shares
        return expense(mapOf(payer to total), shares)
    }

    @Test
    fun `A pays 900 for A B and C, so A is owed 600`() {
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", 90_000, listOf("a", "b", "c"))),
            settlements = emptyList(),
        )
        assertEquals(60_000L, balances["a"])
        assertEquals(-30_000L, balances["b"])
        assertEquals(-30_000L, balances["c"])
        assertEquals(0L, balances.values.sum())
    }

    @Test
    fun `payer who is not in the split is owed the full amount`() {
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", 60_000, listOf("b", "c"))),
            settlements = emptyList(),
        )
        assertEquals(mapOf("a" to 60_000L, "b" to -30_000L, "c" to -30_000L), balances)
    }

    @Test
    fun `several payers are each credited what they paid`() {
        // a paid 600, b paid 300 for a 900 dinner shared by a, b, c.
        val balances = BalanceCalculator.balances(
            expenses = listOf(
                expense(
                    paidBy = mapOf("a" to 60_000L, "b" to 30_000L),
                    shares = mapOf("a" to 30_000L, "b" to 30_000L, "c" to 30_000L),
                ),
            ),
            settlements = emptyList(),
        )
        assertEquals(mapOf("a" to 30_000L, "b" to 0L, "c" to -30_000L), balances)
    }

    @Test
    fun `partial settlement reduces what is owed`() {
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", 90_000, listOf("a", "b", "c"))),
            settlements = listOf(LedgerSettlement(fromUid = "b", toUid = "a", amountPaise = 10_000)),
        )
        assertEquals(50_000L, balances["a"])
        assertEquals(-20_000L, balances["b"])
        assertEquals(-30_000L, balances["c"])
        assertEquals(0L, balances.values.sum())
    }

    @Test
    fun `full settlement brings everyone to zero`() {
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", 90_000, listOf("a", "b", "c"))),
            settlements = listOf(
                LedgerSettlement("b", "a", 30_000),
                LedgerSettlement("c", "a", 30_000),
            ),
        )
        assertTrue(balances.values.all { it == 0L })
    }

    @Test
    fun `someone who left keeps their balance in the ledger`() {
        // d took part in an old expense and has since left the group.
        val balances = BalanceCalculator.balances(
            expenses = listOf(
                equalExpense("d", 40_000, listOf("a", "d")),
                equalExpense("a", 30_000, listOf("a", "b", "c")),
            ),
            settlements = listOf(LedgerSettlement("a", "d", 20_000)),
        )
        assertEquals(0L, balances["d"])
        assertEquals(0L, balances.values.sum())
        assertEquals(setOf("a", "b", "c", "d"), balances.keys)
    }

    @Test
    fun `members with no activity show as zero`() {
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", 1_000, listOf("a", "b"))),
            settlements = emptyList(),
            members = setOf("a", "b", "z"),
        )
        assertEquals(0L, balances["z"])
    }

    @Test
    fun `one-member group always balances to zero`() {
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", 12_345, listOf("a")), equalExpense("a", 99, listOf("a"))),
            settlements = emptyList(),
        )
        assertEquals(mapOf("a" to 0L), balances)
        assertTrue(SettlementPlanner.suggest(balances).isEmpty())
    }

    @Test
    fun `large amounts stay exact`() {
        val big = Money.MAX_PAISE
        val balances = BalanceCalculator.balances(
            expenses = listOf(equalExpense("a", big, listOf("a", "b", "c")), equalExpense("b", big, listOf("a", "b", "c"))),
            settlements = emptyList(),
        )
        assertEquals(0L, balances.values.sum())
    }

    @Test
    fun `balance of my own uid with no records is zero`() {
        assertEquals(0L, BalanceCalculator.balances(emptyList(), emptyList(), setOf("me"))["me"])
    }
}
