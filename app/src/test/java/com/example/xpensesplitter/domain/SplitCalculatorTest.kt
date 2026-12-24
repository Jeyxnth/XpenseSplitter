package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {

    private val abc = listOf("a", "b", "c")

    private fun ok(outcome: SplitOutcome): Map<String, Long> {
        assertTrue("expected Ok but was $outcome", outcome is SplitOutcome.Ok)
        return (outcome as SplitOutcome.Ok).shares
    }

    private fun err(outcome: SplitOutcome): SplitError {
        assertTrue("expected Invalid but was $outcome", outcome is SplitOutcome.Invalid)
        return (outcome as SplitOutcome.Invalid).error
    }

    @Test
    fun `equal split of 900 rupees among three is 300 each`() {
        val shares = ok(SplitCalculator.split(90_000, SplitSpec.Equal(abc)))
        assertEquals(mapOf("a" to 30_000L, "b" to 30_000L, "c" to 30_000L), shares)
    }

    @Test
    fun `100 rupees three ways gives the extra paisa to the first participant`() {
        val shares = ok(SplitCalculator.split(10_000, SplitSpec.Equal(abc)))
        assertEquals(mapOf("a" to 3_334L, "b" to 3_333L, "c" to 3_333L), shares)
        assertEquals(10_000L, shares.values.sum())
    }

    @Test
    fun `leftover paise follow participant order, not alphabetical order`() {
        val shares = ok(SplitCalculator.split(100, SplitSpec.Equal(listOf("c", "b", "a"))))
        assertEquals(mapOf("c" to 34L, "b" to 33L, "a" to 33L), shares)
    }

    @Test
    fun `two leftover paise go to the first two participants`() {
        val shares = ok(SplitCalculator.split(1_100, SplitSpec.Equal(abc)))
        assertEquals(mapOf("a" to 367L, "b" to 367L, "c" to 366L), shares)
    }

    @Test
    fun `equal split among a subset leaves others out`() {
        val shares = ok(SplitCalculator.split(5_000, SplitSpec.Equal(listOf("a", "c"))))
        assertEquals(mapOf("a" to 2_500L, "c" to 2_500L), shares)
    }

    @Test
    fun `one participant takes the whole amount`() {
        assertEquals(mapOf("a" to 12_345L), ok(SplitCalculator.split(12_345, SplitSpec.Equal(listOf("a")))))
    }

    @Test
    fun `exact amounts must add up to the total`() {
        val shares = ok(SplitCalculator.split(10_000, SplitSpec.Exact(mapOf("a" to 7_000L, "b" to 3_000L))))
        assertEquals(mapOf("a" to 7_000L, "b" to 3_000L), shares)

        val e = err(SplitCalculator.split(10_000, SplitSpec.Exact(mapOf("a" to 7_000L, "b" to 2_000L))))
        assertEquals(SplitError.SharesDoNotAddUp(remainingPaise = 1_000), e)

        val over = err(SplitCalculator.split(10_000, SplitSpec.Exact(mapOf("a" to 7_000L, "b" to 4_000L))))
        assertEquals(SplitError.SharesDoNotAddUp(remainingPaise = -1_000), over)
    }

    @Test
    fun `exact amounts drop people with zero`() {
        val shares = ok(SplitCalculator.split(10_000, SplitSpec.Exact(mapOf("a" to 10_000L, "b" to 0L))))
        assertEquals(mapOf("a" to 10_000L), shares)
    }

    @Test
    fun `percentages use basis points and largest remainder`() {
        // 33.34 / 33.33 / 33.33 % of 100.00
        val shares = ok(
            SplitCalculator.split(
                10_000,
                SplitSpec.Percent(linkedMapOf("a" to 3_334, "b" to 3_333, "c" to 3_333)),
            ),
        )
        assertEquals(mapOf("a" to 3_334L, "b" to 3_333L, "c" to 3_333L), shares)

        // 50/50 of an odd amount: the extra paisa goes to the first in order.
        val odd = ok(SplitCalculator.split(101, SplitSpec.Percent(linkedMapOf("b" to 5_000, "a" to 5_000))))
        assertEquals(mapOf("b" to 51L, "a" to 50L), odd)
    }

    @Test
    fun `percentages must add up to 100`() {
        val e = err(SplitCalculator.split(10_000, SplitSpec.Percent(linkedMapOf("a" to 6_000, "b" to 3_000))))
        assertEquals(SplitError.PercentagesDoNotAddUp(remainingBasisPoints = 1_000), e)
    }

    @Test
    fun `shares split by weight`() {
        // 2 : 1 : 1 of 1000
        val shares = ok(SplitCalculator.split(100_000, SplitSpec.Shares(linkedMapOf("a" to 2, "b" to 1, "c" to 1))))
        assertEquals(mapOf("a" to 50_000L, "b" to 25_000L, "c" to 25_000L), shares)

        // 1 : 1 : 1 of 100.00 matches the equal split
        val thirds = ok(SplitCalculator.split(10_000, SplitSpec.Shares(linkedMapOf("a" to 1, "b" to 1, "c" to 1))))
        assertEquals(mapOf("a" to 3_334L, "b" to 3_333L, "c" to 3_333L), thirds)
    }

    @Test
    fun `largest remainder beats participant order`() {
        // 1 : 2 of 1 paisa ... b's exact share is 0.667, a's is 0.333, so b gets it.
        val shares = ok(SplitCalculator.split(1, SplitSpec.Shares(linkedMapOf("a" to 1, "b" to 2))))
        assertEquals(mapOf("b" to 1L), shares)
    }

    @Test
    fun `invalid input is rejected`() {
        assertEquals(SplitError.AmountNotPositive, err(SplitCalculator.split(0, SplitSpec.Equal(abc))))
        assertEquals(SplitError.AmountNotPositive, err(SplitCalculator.split(-5, SplitSpec.Equal(abc))))
        assertEquals(SplitError.AmountTooLarge, err(SplitCalculator.split(Money.MAX_PAISE + 1, SplitSpec.Equal(abc))))
        assertEquals(SplitError.NoParticipants, err(SplitCalculator.split(100, SplitSpec.Equal(emptyList()))))
        assertEquals(SplitError.DuplicateParticipant, err(SplitCalculator.split(100, SplitSpec.Equal(listOf("a", "a")))))
        assertEquals(SplitError.NegativeValue, err(SplitCalculator.split(100, SplitSpec.Exact(mapOf("a" to 200L, "b" to -100L)))))
        assertEquals(SplitError.NoParticipants, err(SplitCalculator.split(100, SplitSpec.Shares(linkedMapOf("a" to 0, "b" to 0)))))
        assertEquals(SplitError.NegativeValue, err(SplitCalculator.split(100, SplitSpec.Shares(linkedMapOf("a" to 2, "b" to -1)))))
        assertEquals(SplitError.ValueTooLarge, err(SplitCalculator.split(100, SplitSpec.Shares(linkedMapOf("a" to SplitCalculator.MAX_SHARE_WEIGHT + 1)))))
        assertEquals(SplitError.NegativeValue, err(SplitCalculator.split(100, SplitSpec.Percent(linkedMapOf("a" to 11_000, "b" to -1_000)))))
    }

    @Test
    fun `largest allowed amount splits without overflow`() {
        val shares = ok(SplitCalculator.split(Money.MAX_PAISE, SplitSpec.Shares(linkedMapOf("a" to 999, "b" to 1, "c" to 7))))
        assertEquals(Money.MAX_PAISE, shares.values.sum())
        val pct = ok(SplitCalculator.split(Money.MAX_PAISE, SplitSpec.Percent(linkedMapOf("a" to 1, "b" to 9_999))))
        assertEquals(Money.MAX_PAISE, pct.values.sum())
    }

    @Test
    fun `payers must add up to the total`() {
        assertEquals(null, SplitCalculator.validatePayers(10_000, mapOf("a" to 6_000L, "b" to 4_000L)))
        assertEquals(SplitError.PayersDoNotAddUp(remainingPaise = 1_000), SplitCalculator.validatePayers(10_000, mapOf("a" to 9_000L)))
        assertEquals(SplitError.NoPayers, SplitCalculator.validatePayers(10_000, emptyMap()))
        assertEquals(SplitError.NoPayers, SplitCalculator.validatePayers(10_000, mapOf("a" to 0L)))
        assertEquals(SplitError.NegativeValue, SplitCalculator.validatePayers(10_000, mapOf("a" to 11_000L, "b" to -1_000L)))
    }
}
