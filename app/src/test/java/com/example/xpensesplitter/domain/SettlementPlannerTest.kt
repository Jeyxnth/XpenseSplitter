package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementPlannerTest {

    @Test
    fun `900 dinner gives two payments to A`() {
        val plan = SettlementPlanner.suggest(mapOf("a" to 60_000L, "b" to -30_000L, "c" to -30_000L))
        assertEquals(
            listOf(SuggestedPayment("b", "a", 30_000), SuggestedPayment("c", "a", 30_000)),
            plan,
        )
    }

    @Test
    fun `largest debtor pays largest creditor first`() {
        val plan = SettlementPlanner.suggest(
            mapOf("a" to 50_000L, "b" to 20_000L, "c" to -60_000L, "d" to -10_000L),
        )
        assertEquals(SuggestedPayment("c", "a", 50_000), plan.first())
        assertEquals(
            listOf(
                SuggestedPayment("c", "a", 50_000),
                SuggestedPayment("c", "b", 10_000),
                SuggestedPayment("d", "b", 10_000),
            ),
            plan,
        )
    }

    @Test
    fun `ties are broken by uid so the plan is stable`() {
        val balances = mapOf("y" to 100L, "x" to 100L, "q" to -100L, "p" to -100L)
        val plan = SettlementPlanner.suggest(balances)
        assertEquals(listOf(SuggestedPayment("p", "x", 100), SuggestedPayment("q", "y", 100)), plan)
        assertEquals(plan, SettlementPlanner.suggest(balances.entries.reversed().associate { it.toPair() }))
    }

    @Test
    fun `settled group needs no payments`() {
        assertTrue(SettlementPlanner.suggest(mapOf("a" to 0L, "b" to 0L)).isEmpty())
        assertTrue(SettlementPlanner.suggest(emptyMap()).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `balances that do not sum to zero are rejected`() {
        SettlementPlanner.suggest(mapOf("a" to 100L, "b" to -50L))
    }

    @Test
    fun `payments for one person lists only what involves them`() {
        val plan = SettlementPlanner.suggest(mapOf("a" to 60_000L, "b" to -30_000L, "c" to -30_000L))
        assertEquals(listOf(SuggestedPayment("b", "a", 30_000)), plan.filter { it.involves("b") })
        assertEquals(2, plan.count { it.involves("a") })
    }
}
