package com.example.xpensesplitter.domain

/** The parts of an expense that affect balances. */
data class LedgerExpense(
    val paidBy: Map<String, Long>,
    val shares: Map<String, Long>,
)

/** [fromUid] paid [toUid] outside the app. */
data class LedgerSettlement(
    val fromUid: String,
    val toUid: String,
    val amountPaise: Long,
)

data class SuggestedPayment(
    val fromUid: String,
    val toUid: String,
    val amountPaise: Long,
) {
    fun involves(uid: String) = fromUid == uid || toUid == uid
}

object BalanceCalculator {
    /**
     * Balance = paid − share + settlements sent − settlements received.
     * Positive means the group owes you; negative means you owe.
     * Everyone in the records is included, even people who have left, plus [members].
     */
    fun balances(
        expenses: List<LedgerExpense>,
        settlements: List<LedgerSettlement>,
        members: Set<String> = emptySet(),
    ): Map<String, Long> {
        val out = HashMap<String, Long>()
        members.forEach { out[it] = 0L }
        fun add(uid: String, delta: Long) {
            out[uid] = Math.addExact(out[uid] ?: 0L, delta)
        }
        for (e in expenses) {
            e.paidBy.forEach { (uid, paise) -> add(uid, paise) }
            e.shares.forEach { (uid, paise) -> add(uid, -paise) }
        }
        for (s in settlements) {
            add(s.fromUid, s.amountPaise)
            add(s.toUid, -s.amountPaise)
        }
        return out
    }
}

object SettlementPlanner {
    /**
     * Greedy plan: the largest debtor pays the largest creditor as much as one of them
     * needs, repeatedly. Every step clears at least one person, so it takes at most
     * (people with a non-zero balance − 1) payments. Ties are broken by uid.
     */
    fun suggest(balances: Map<String, Long>): List<SuggestedPayment> {
        require(balances.values.sum() == 0L) { "Balances must sum to zero" }
        val order = compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first }
        val creditors = java.util.PriorityQueue(order)
        val debtors = java.util.PriorityQueue(order)
        balances.forEach { (uid, b) ->
            when {
                b > 0 -> creditors += uid to b
                b < 0 -> debtors += uid to -b
            }
        }
        val plan = ArrayList<SuggestedPayment>()
        while (creditors.isNotEmpty() && debtors.isNotEmpty()) {
            val (cUid, cAmt) = creditors.poll()!!
            val (dUid, dAmt) = debtors.poll()!!
            val pay = minOf(cAmt, dAmt)
            plan += SuggestedPayment(fromUid = dUid, toUid = cUid, amountPaise = pay)
            if (cAmt > pay) creditors += cUid to cAmt - pay
            if (dAmt > pay) debtors += dUid to dAmt - pay
        }
        return plan
    }
}
