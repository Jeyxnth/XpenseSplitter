package com.example.xpensesplitter.domain

/**
 * How an expense was divided. The app offers equal and exact amounts; PERCENT and SHARES were
 * offered earlier and stay so expenses saved that way still load. They are stored as paise like
 * the rest, and open as exact amounts when edited.
 */
enum class SplitType { EQUAL, EXACT, PERCENT, SHARES }

/**
 * How an expense is divided. Participant order matters: when paise are left over in an equal
 * split they are handed out in this order.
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
}

sealed interface SplitError {
    data object AmountNotPositive : SplitError
    data object AmountTooLarge : SplitError
    data object NoParticipants : SplitError
    data object DuplicateParticipant : SplitError
    data object NegativeValue : SplitError
    data object NoPayers : SplitError

    /** Positive means there is still money to assign; negative means too much is assigned. */
    data class SharesDoNotAddUp(val remainingPaise: Long) : SplitError
    data class PayersDoNotAddUp(val remainingPaise: Long) : SplitError
}

sealed interface SplitOutcome {
    /** Shares keyed by uid, only people with a non-zero share, in participant order. */
    data class Ok(val shares: Map<String, Long>) : SplitOutcome
    data class Invalid(val error: SplitError) : SplitOutcome
}

object SplitCalculator {
    fun split(totalPaise: Long, spec: SplitSpec): SplitOutcome {
        if (totalPaise <= 0) return invalid(SplitError.AmountNotPositive)
        if (totalPaise > Money.MAX_PAISE) return invalid(SplitError.AmountTooLarge)
        return when (spec) {
            is SplitSpec.Equal -> equal(totalPaise, spec.participants)
            is SplitSpec.Exact -> exact(totalPaise, spec.amounts)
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

    private fun invalid(e: SplitError) = SplitOutcome.Invalid(e)
}
