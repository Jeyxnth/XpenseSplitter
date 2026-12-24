package com.example.xpensesplitter.domain

enum class SplitType { EQUAL, EXACT, PERCENT, SHARES }

/**
 * How an expense is divided. Participant order matters: when paise are left over
 * they are handed out in this order (after largest remainder for percent and shares).
 */
sealed interface SplitSpec {
    val type: SplitType

    data class Equal(val participants: List<String>) : SplitSpec {
        override val type get() = SplitType.EQUAL
    }

    /** Paise per person. */
    data class Exact(val amounts: Map<String, Long>) : SplitSpec {
        override val type get() = SplitType.EXACT
    }

    /** Basis points per person (1% = 100). Must add up to 10 000. */
    data class Percent(val basisPoints: Map<String, Int>) : SplitSpec {
        override val type get() = SplitType.PERCENT
    }

    /** Whole-number weights per person, for example 2 : 1 : 1. */
    data class Shares(val weights: Map<String, Int>) : SplitSpec {
        override val type get() = SplitType.SHARES
    }
}

sealed interface SplitError {
    data object AmountNotPositive : SplitError
    data object AmountTooLarge : SplitError
    data object NoParticipants : SplitError
    data object DuplicateParticipant : SplitError
    data object NegativeValue : SplitError
    data object ValueTooLarge : SplitError
    data object NoPayers : SplitError

    /** Positive means there is still money to assign; negative means too much is assigned. */
    data class SharesDoNotAddUp(val remainingPaise: Long) : SplitError
    data class PercentagesDoNotAddUp(val remainingBasisPoints: Int) : SplitError
    data class PayersDoNotAddUp(val remainingPaise: Long) : SplitError
}

sealed interface SplitOutcome {
    /** Shares keyed by uid, only people with a non-zero share, in participant order. */
    data class Ok(val shares: Map<String, Long>) : SplitOutcome
    data class Invalid(val error: SplitError) : SplitOutcome
}

object SplitCalculator {
    const val MAX_SHARE_WEIGHT = 999

    fun split(totalPaise: Long, spec: SplitSpec): SplitOutcome {
        if (totalPaise <= 0) return invalid(SplitError.AmountNotPositive)
        if (totalPaise > Money.MAX_PAISE) return invalid(SplitError.AmountTooLarge)
        return when (spec) {
            is SplitSpec.Equal -> equal(totalPaise, spec.participants)
            is SplitSpec.Exact -> exact(totalPaise, spec.amounts)
            is SplitSpec.Percent -> percent(totalPaise, spec.basisPoints)
            is SplitSpec.Shares -> weighted(totalPaise, spec.weights.mapValues { it.value.toLong() }, SplitError.ValueTooLarge.takeIf {
                spec.weights.values.any { w -> w > MAX_SHARE_WEIGHT }
            })
        }
    }

    /** Null when the payers are valid for [totalPaise]. */
    fun validatePayers(totalPaise: Long, paidBy: Map<String, Long>): SplitError? {
        if (paidBy.values.any { it < 0 }) return SplitError.NegativeValue
        val positive = paidBy.filterValues { it > 0 }
        if (positive.isEmpty()) return SplitError.NoPayers
        val remaining = totalPaise - positive.values.sum()
        return if (remaining != 0L) SplitError.PayersDoNotAddUp(remaining) else null
    }

    private fun equal(total: Long, participants: List<String>): SplitOutcome {
        if (participants.isEmpty()) return invalid(SplitError.NoParticipants)
        if (participants.toSet().size != participants.size) return invalid(SplitError.DuplicateParticipant)
        val n = participants.size
        val base = total / n
        val leftover = (total % n).toInt()
        val shares = LinkedHashMap<String, Long>()
        participants.forEachIndexed { i, uid ->
            val share = base + if (i < leftover) 1 else 0
            if (share > 0) shares[uid] = share
        }
        return SplitOutcome.Ok(shares)
    }

    private fun exact(total: Long, amounts: Map<String, Long>): SplitOutcome {
        if (amounts.values.any { it < 0 }) return invalid(SplitError.NegativeValue)
        val positive = amounts.filterValues { it > 0 }
        if (positive.isEmpty()) return invalid(SplitError.NoParticipants)
        val remaining = total - positive.values.sum()
        if (remaining != 0L) return invalid(SplitError.SharesDoNotAddUp(remaining))
        return SplitOutcome.Ok(LinkedHashMap(positive))
    }

    private fun percent(total: Long, basisPoints: Map<String, Int>): SplitOutcome {
        if (basisPoints.values.any { it < 0 }) return invalid(SplitError.NegativeValue)
        val sum = basisPoints.values.sum()
        if (sum != 10_000) return invalid(SplitError.PercentagesDoNotAddUp(10_000 - sum))
        return weighted(total, basisPoints.mapValues { it.value.toLong() }, tooLarge = null)
    }

    /**
     * Largest-remainder apportionment: everyone gets floor(total × w / W); the paise
     * left over go to the largest fractional parts, ties broken by participant order.
     */
    private fun weighted(total: Long, weights: Map<String, Long>, tooLarge: SplitError?): SplitOutcome {
        if (weights.values.any { it < 0 }) return invalid(SplitError.NegativeValue)
        if (tooLarge != null) return invalid(tooLarge)
        val active = weights.entries.filter { it.value > 0 }
        if (active.isEmpty()) return invalid(SplitError.NoParticipants)
        val weightSum = active.sumOf { it.value }

        data class Part(val index: Int, val uid: String, val floor: Long, val remainder: Long)

        val parts = active.mapIndexed { i, (uid, w) ->
            val product = Math.multiplyExact(total, w)
            Part(i, uid, product / weightSum, product % weightSum)
        }
        var leftover = total - parts.sumOf { it.floor }
        val bonus = HashSet<String>()
        for (p in parts.sortedWith(compareByDescending<Part> { it.remainder }.thenBy { it.index })) {
            if (leftover == 0L) break
            bonus += p.uid
            leftover--
        }
        val shares = LinkedHashMap<String, Long>()
        for (p in parts) {
            val share = p.floor + if (p.uid in bonus) 1 else 0
            if (share > 0) shares[p.uid] = share
        }
        return SplitOutcome.Ok(shares)
    }

    private fun invalid(e: SplitError) = SplitOutcome.Invalid(e)
}
