package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Property-style tests: generate many random groups and check the rules that must
 * always hold. The seed is fixed so a failure is reproducible; the failing seed is
 * in the assertion message.
 */
class LedgerPropertyTest {

    private val runs = 2_000

    private fun randomSpec(rnd: Random, people: List<String>, total: Long): SplitSpec {
        val subset = people.shuffled(rnd).take(rnd.nextInt(1, people.size + 1))
        if (rnd.nextBoolean() || total < subset.size) return SplitSpec.Equal(subset)
        // Exact amounts: random cuts of the total, at least one paisa each.
        val cuts = (List(subset.size - 1) { rnd.nextLong(1, total) } + 0L + total).sorted()
        val amounts = LinkedHashMap<String, Long>()
        subset.forEachIndexed { i, p -> amounts[p] = cuts[i + 1] - cuts[i] }
        return SplitSpec.Exact(amounts)
    }

    private fun randomPayers(rnd: Random, people: List<String>, total: Long): Map<String, Long> {
        val payers = people.shuffled(rnd).take(rnd.nextInt(1, minOf(3, people.size) + 1))
        if (payers.size == 1 || total < payers.size) return mapOf(payers.first() to total)
        val first = rnd.nextLong(1, total - payers.size + 2)
        var left = total - first
        val out = linkedMapOf(payers[0] to first)
        payers.drop(1).forEachIndexed { i, p ->
            val amount = if (i == payers.size - 2) left else rnd.nextLong(0, left + 1)
            if (amount > 0) out[p] = (out[p] ?: 0) + amount
            left -= amount
        }
        if (left > 0) out[payers[0]] = out.getValue(payers[0]) + left
        return out.filterValues { it > 0 }
    }

    @Test
    fun `shares always add up to the exact total`() {
        val rnd = Random(42)
        repeat(runs) { run ->
            val people = (1..rnd.nextInt(1, 9)).map { "u$it" }
            val total = rnd.nextLong(1, if (rnd.nextBoolean()) 10_000 else Money.MAX_PAISE)
            val spec = randomSpec(rnd, people, total)
            val outcome = SplitCalculator.split(total, spec)
            assertTrue("run $run: $spec -> $outcome", outcome is SplitOutcome.Ok)
            val shares = (outcome as SplitOutcome.Ok).shares
            assertEquals("run $run", total, shares.values.sum())
            assertTrue("run $run: no negative shares", shares.values.all { it > 0 })
        }
    }

    @Test
    fun `balances always sum to zero and the plan settles everyone in at most n-1 payments`() {
        val rnd = Random(7)
        repeat(runs) { run ->
            val people = (1..rnd.nextInt(1, 10)).map { "u$it" }
            val expenses = (0 until rnd.nextInt(0, 12)).map {
                val total = rnd.nextLong(1, 5_000_000)
                val shares = (SplitCalculator.split(total, randomSpec(rnd, people, total)) as SplitOutcome.Ok).shares
                LedgerExpense(paidBy = randomPayers(rnd, people, total), shares = shares)
            }
            val settlements = (0 until rnd.nextInt(0, 4)).mapNotNull {
                if (people.size < 2) return@mapNotNull null
                val (from, to) = people.shuffled(rnd).take(2)
                LedgerSettlement(from, to, rnd.nextLong(1, 100_000))
            }

            expenses.forEach { assertEquals("run $run paid", it.shares.values.sum(), it.paidBy.values.sum()) }

            val balances = BalanceCalculator.balances(expenses, settlements, people.toSet())
            assertEquals("run $run: zero sum", 0L, balances.values.sum())

            val plan = SettlementPlanner.suggest(balances)
            val active = balances.count { it.value != 0L }
            assertTrue("run $run: ${plan.size} payments for $active people", plan.size <= maxOf(0, active - 1))
            assertTrue("run $run: positive payments", plan.all { it.amountPaise > 0 && it.fromUid != it.toUid })

            val after = BalanceCalculator.balances(
                expenses,
                settlements + plan.map { LedgerSettlement(it.fromUid, it.toUid, it.amountPaise) },
                people.toSet(),
            )
            assertTrue("run $run: plan settles everyone, left $after", after.values.all { it == 0L })
        }
    }

    @Test
    fun `an equal split gives everyone the same to within one paisa, extras in order`() {
        val rnd = Random(20261224)
        repeat(2_000) { run ->
            val people = (1..rnd.nextInt(1, 9)).map { "p$it" }
            val total = rnd.nextLong(1, 5_000_000)
            val shares = (SplitCalculator.split(total, SplitSpec.Equal(people)) as SplitOutcome.Ok).shares
            val base = total / people.size
            val extra = (total % people.size).toInt()
            people.forEachIndexed { i, p ->
                val expected = base + if (i < extra) 1 else 0
                assertEquals("run $run: $p of $total among ${people.size}", expected, shares[p] ?: 0L)
            }
        }
    }
}
