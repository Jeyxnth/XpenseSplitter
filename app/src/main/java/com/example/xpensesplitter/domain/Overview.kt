package com.example.xpensesplitter.domain

import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import com.example.xpensesplitter.domain.model.countedLedger
import java.time.Instant

/** Everything loaded for one group: what Home needs to work out people and activity. */
data class GroupLedger(
    val group: Group,
    val expenses: List<Expense>,
    val settlements: List<Settlement>,
    val activity: List<ExpenseActivity>,
) {
    fun balances(): Map<String, Long> =
        BalanceCalculator.balances(expenses.map { it.toLedger() }, settlements.countedLedger(), group.memberIds.toSet())
}

/** What one person and I owe each other in one group. Positive: they owe me. */
data class GroupShare(val groupId: String, val groupName: String, val paise: Long)

/** One person's standing with me across every group we share. Positive [netPaise]: they owe me. */
data class PersonBalance(
    val uid: String,
    val name: String,
    val avatar: Avatar,
    val upiId: String?,
    val netPaise: Long,
    val groups: List<GroupShare>,
)

object PeopleBalances {
    /**
     * Each group's suggested payments that involve me, summed per person. These are the same
     * payments Settle up offers, so the numbers on Home match what each group asks for.
     * People who are square with me are left out. Owed-to-me first, then by size.
     */
    fun forMe(me: String, ledgers: List<GroupLedger>): List<PersonBalance> {
        val shares = LinkedHashMap<String, MutableList<GroupShare>>()
        for (l in ledgers) {
            val plan = SettlementPlanner.suggest(l.balances())
            for (p in plan) {
                val (other, signed) = when (me) {
                    p.toUid -> p.fromUid to p.amountPaise
                    p.fromUid -> p.toUid to -p.amountPaise
                    else -> continue
                }
                shares.getOrPut(other) { mutableListOf() } += GroupShare(l.group.id, l.group.name, signed)
            }
        }
        return shares.mapNotNull { (uid, list) ->
            val net = list.sumOf { it.paise }
            if (net == 0L) return@mapNotNull null
            // Their latest details: from the most recent group that has them.
            val member = ledgers.firstNotNullOfOrNull { it.group.members[uid] }
            PersonBalance(
                uid = uid,
                name = member?.name ?: "Someone",
                avatar = member?.avatar ?: Avatar.defaultFor(uid),
                upiId = ledgers.firstNotNullOfOrNull { l -> l.group.members[uid]?.upiId?.takeIf { it.isNotBlank() } },
                netPaise = net,
                groups = list.sortedByDescending { kotlin.math.abs(it.paise) },
            )
        }.sortedWith(compareByDescending<PersonBalance> { it.netPaise > 0 }.thenByDescending { kotlin.math.abs(it.netPaise) }.thenBy { it.name.lowercase() })
    }
}

enum class FeedKind { ADDED, EDITED, DELETED, PAYMENT_WAITING, PAYMENT_CONFIRMED, PAYMENT_DECLINED }

/**
 * One line in the activity feed. [amountPaise] is the expense or payment amount; [myEffect] is
 * what it changed for me (positive: owed to me), or null when I'm not in it.
 */
data class FeedItem(
    val id: String,
    val kind: FeedKind,
    val groupId: String,
    val groupName: String,
    val at: Instant,
    val actorUid: String,
    val actorName: String,
    val title: String,
    val amountPaise: Long,
    val myEffect: Long?,
    val expenseId: String? = null,
    /** For payments: who received it. */
    val toUid: String? = null,
    val toName: String? = null,
    val pending: Boolean = false,
    /** Added by a repeating expense. */
    val repeating: Boolean = false,
)

object Feed {
    /** Newest first. Items without a time yet (just written offline) count as now. */
    fun build(me: String, ledgers: List<GroupLedger>, now: Instant = Instant.now(), limit: Int = 200): List<FeedItem> {
        val out = ArrayList<FeedItem>()
        for (l in ledgers) {
            val g = l.group
            for (e in l.expenses) {
                out += FeedItem(
                    id = "add-${g.id}-${e.id}",
                    kind = FeedKind.ADDED,
                    groupId = g.id,
                    groupName = g.name,
                    at = e.createdAt ?: now,
                    actorUid = e.createdBy,
                    actorName = g.nameOf(e.createdBy),
                    title = e.title,
                    amountPaise = e.amountPaise,
                    myEffect = effect(me, e.paidBy, e.shares),
                    expenseId = e.id,
                    pending = e.hasPendingWrites,
                    repeating = e.recurringId != null,
                )
            }
            for (a in l.activity) {
                val snap = a.after ?: a.before
                out += FeedItem(
                    id = "act-${g.id}-${a.id}",
                    kind = if (a.type == ActivityType.EDIT) FeedKind.EDITED else FeedKind.DELETED,
                    groupId = g.id,
                    groupName = g.name,
                    at = a.at ?: now,
                    actorUid = a.byUid,
                    actorName = g.nameOf(a.byUid),
                    title = snap.title,
                    amountPaise = snap.amountPaise,
                    myEffect = effect(me, snap.paidBy, snap.shares),
                    expenseId = a.expenseId.takeIf { a.type == ActivityType.EDIT },
                )
            }
            for (s in l.settlements) {
                val kind = when (s.status) {
                    SettlementStatus.PENDING -> FeedKind.PAYMENT_WAITING
                    SettlementStatus.CONFIRMED -> FeedKind.PAYMENT_CONFIRMED
                    SettlementStatus.DECLINED -> FeedKind.PAYMENT_DECLINED
                }
                out += FeedItem(
                    id = "pay-${g.id}-${s.id}",
                    kind = kind,
                    groupId = g.id,
                    groupName = g.name,
                    at = s.respondedAt ?: s.createdAt ?: now,
                    actorUid = s.fromUid,
                    actorName = g.nameOf(s.fromUid),
                    title = "",
                    amountPaise = s.amountPaise,
                    myEffect = when (me) {
                        s.fromUid -> if (s.counts) s.amountPaise else null
                        s.toUid -> if (s.counts) -s.amountPaise else null
                        else -> null
                    },
                    toUid = s.toUid,
                    toName = g.nameOf(s.toUid),
                    pending = s.hasPendingWrites,
                )
            }
        }
        return out.sortedWith(compareByDescending<FeedItem> { it.at }.thenBy { it.id }).take(limit)
    }

    /** What an expense means for me: paid minus share. Null when I neither paid nor share. */
    private fun effect(me: String, paidBy: Map<String, Long>, shares: Map<String, Long>): Long? {
        if (me !in paidBy && me !in shares) return null
        return (paidBy[me] ?: 0L) - (shares[me] ?: 0L)
    }
}

object Reminders {
    /**
     * A friendly nudge to send someone who owes me. Names each group when there is more than
     * one, and adds my UPI ID when I have one so they can pay straight away.
     */
    fun message(theirName: String, person: PersonBalance, myUpi: String?): String {
        val first = theirName.trim().split(' ').firstOrNull().orEmpty().ifEmpty { theirName }
        val owing = person.groups.filter { it.paise > 0 }
        val owed = person.groups.filter { it.paise < 0 }
        val total = Money.format(person.netPaise)
        val where = when {
            // Money goes both ways: show both sides, so the total adds up.
            owed.isNotEmpty() -> " overall: " + owing.joinToString(", ") { "${Money.format(it.paise)} for ${it.groupName}" } +
                ", less " + owed.joinToString(", ") { "${Money.format(-it.paise)} I owe you for ${it.groupName}" }
            owing.size == 1 -> " for ${owing[0].groupName}"
            owing.isEmpty() -> ""
            else -> " (" + owing.joinToString(", ") { "${it.groupName} ${Money.format(it.paise)}" } + ")"
        }
        val upi = myUpi?.trim()?.takeIf { it.isNotEmpty() }?.let { "\nMy UPI ID: $it" }.orEmpty()
        return "Hi $first! Just a gentle reminder from XpenseSplitter: $total$where.$upi\nThanks!"
    }
}
