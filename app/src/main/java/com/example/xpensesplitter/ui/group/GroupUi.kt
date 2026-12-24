package com.example.xpensesplitter.ui.group

import com.example.xpensesplitter.domain.BalanceCalculator
import com.example.xpensesplitter.domain.SettlementPlanner
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import com.example.xpensesplitter.domain.model.countedLedger
import java.time.LocalDate
import java.time.ZoneId

data class NamedAmount(val uid: String, val name: String, val amountPaise: Long)

sealed interface Counterparty {
    data object None : Counterparty
    /** I owe these people, largest first. */
    data class Pay(val people: List<NamedAmount>) : Counterparty
    /** These people owe me, largest first. */
    data class Get(val people: List<NamedAmount>) : Counterparty
}

sealed interface LedgerRow {
    val id: String
    val pending: Boolean

    data class ExpenseRow(
        override val id: String,
        val title: String,
        val category: Category,
        val payerNames: List<String>,
        val payerIsMe: Boolean,
        val amountPaise: Long,
        /** paid − share for me; null when I'm not involved. */
        val myEffectPaise: Long?,
        override val pending: Boolean,
        val edited: Boolean = false,
        val repeating: Boolean = false,
    ) : LedgerRow

    data class PaymentRow(
        override val id: String,
        val fromName: String,
        val toName: String,
        val amountPaise: Long,
        val involvesMe: Boolean,
        override val pending: Boolean,
        val status: SettlementStatus = SettlementStatus.CONFIRMED,
        val fromIsMe: Boolean = false,
        val toIsMe: Boolean = false,
        /** The payer's and receiver's own names, for "Waiting for Kabir" even when a name reads "You". */
        val fromRealName: String = fromName,
        val toRealName: String = toName,
    ) : LedgerRow

    /** An expense someone deleted, kept visible so nothing disappears silently. */
    data class DeletedRow(
        override val id: String,
        val title: String,
        val amountPaise: Long,
        val byName: String,
        override val pending: Boolean = false,
    ) : LedgerRow
}

data class DaySection(val date: LocalDate, val rows: List<LedgerRow>)

data class MemberBalanceUi(
    val uid: String,
    val name: String,
    val isMe: Boolean,
    val hasLeft: Boolean,
    val balancePaise: Long,
    val avatar: Avatar = Avatar.defaultFor(uid),
    /** The person's own name, for the avatar's initial even when [name] reads "You". */
    val realName: String = name,
)

data class PaymentUi(
    val fromUid: String,
    val toUid: String,
    val fromName: String,
    val toName: String,
    val amountPaise: Long,
    val fromIsMe: Boolean,
    val toIsMe: Boolean,
)

data class GroupUi(
    val id: String,
    val name: String,
    val memberCount: Int,
    val myBalancePaise: Long,
    val counterparty: Counterparty,
    val anyoneUnsettled: Boolean,
    val isJustMe: Boolean,
    val isCreator: Boolean,
    val days: List<DaySection>,
    val members: List<MemberBalanceUi>,
    val suggestions: List<PaymentUi>,
    val hasPending: Boolean,
    /** Payments others say they made to me, waiting for my answer. */
    val toConfirm: List<LedgerRow.PaymentRow> = emptyList(),
)

/** Pure mapping from the domain to what the Group screen shows. */
object GroupMapper {

    fun map(
        group: Group,
        expenses: List<Expense>,
        settlements: List<Settlement>,
        me: String,
        you: String,
        youLower: String,
        zone: ZoneId = ZoneId.systemDefault(),
        activity: List<ExpenseActivity> = emptyList(),
    ): GroupUi {
        val balances = BalanceCalculator.balances(
            expenses.map { it.toLedger() },
            settlements.countedLedger(),
            group.memberIds.toSet(),
        )
        val plan = SettlementPlanner.suggest(balances)
        val myBalance = balances[me] ?: 0L

        fun name(uid: String) = if (uid == me) you else group.nameOf(uid)

        val counterparty = when {
            myBalance < 0 -> Counterparty.Pay(
                plan.filter { it.fromUid == me }.map { NamedAmount(it.toUid, group.nameOf(it.toUid), it.amountPaise) },
            )
            myBalance > 0 -> Counterparty.Get(
                plan.filter { it.toUid == me }.map { NamedAmount(it.fromUid, group.nameOf(it.fromUid), it.amountPaise) },
            )
            else -> Counterparty.None
        }

        val expenseRows = expenses.map { e ->
            val involved = me in e.paidBy || me in e.shares
            e.date to LedgerRow.ExpenseRow(
                id = e.id,
                title = e.title,
                category = e.category,
                payerNames = e.paidBy.keys.map { name(it) },
                payerIsMe = e.paidBy.keys == setOf(me),
                amountPaise = e.amountPaise,
                myEffectPaise = if (involved) (e.paidBy[me] ?: 0L) - (e.shares[me] ?: 0L) else null,
                pending = e.hasPendingWrites,
                edited = e.editCount > 0,
                repeating = e.recurringId != null,
            )
        }
        val allPayments = settlements.map { s ->
            val day = s.createdAt?.atZone(zone)?.toLocalDate() ?: LocalDate.now(zone)
            day to LedgerRow.PaymentRow(
                id = s.id,
                fromName = name(s.fromUid),
                toName = if (s.toUid == me) youLower else group.nameOf(s.toUid),
                amountPaise = s.amountPaise,
                involvesMe = s.fromUid == me || s.toUid == me,
                pending = s.hasPendingWrites,
                status = s.status,
                fromIsMe = s.fromUid == me,
                toIsMe = s.toUid == me,
                fromRealName = group.nameOf(s.fromUid),
                toRealName = group.nameOf(s.toUid),
            )
        }
        val (toConfirm, paymentRows) = allPayments.partition { (_, p) -> p.toIsMe && p.status == SettlementStatus.PENDING }
        val deletedRows = activity.filter { it.type == ActivityType.DELETE }.map { a ->
            val day = a.at?.atZone(zone)?.toLocalDate() ?: LocalDate.now(zone)
            day to LedgerRow.DeletedRow(
                id = a.id,
                title = a.before.title,
                amountPaise = a.before.amountPaise,
                byName = name(a.byUid),
            )
        }
        val days = (expenseRows + paymentRows + deletedRows)
            .groupBy({ it.first }, { it.second })
            .toSortedMap(compareByDescending { it })
            .map { (date, rows) -> DaySection(date, rows) }

        val members = balances
            .filter { (uid, b) -> uid in group.memberIds || b != 0L }
            .map { (uid, b) ->
                MemberBalanceUi(
                    uid = uid,
                    name = if (uid == me) you else group.nameOf(uid),
                    isMe = uid == me,
                    hasLeft = uid !in group.memberIds,
                    balancePaise = b,
                    avatar = group.members[uid]?.avatar ?: Avatar.defaultFor(uid),
                    realName = group.nameOf(uid),
                )
            }
            .sortedWith(compareByDescending<MemberBalanceUi> { it.isMe }.thenByDescending { kotlin.math.abs(it.balancePaise) }.thenBy { it.name })

        val suggestions = plan
            .map {
                PaymentUi(
                    fromUid = it.fromUid,
                    toUid = it.toUid,
                    fromName = name(it.fromUid),
                    toName = name(it.toUid),
                    amountPaise = it.amountPaise,
                    fromIsMe = it.fromUid == me,
                    toIsMe = it.toUid == me,
                )
            }
            .sortedByDescending { it.fromIsMe || it.toIsMe }

        return GroupUi(
            id = group.id,
            name = group.name,
            memberCount = group.memberIds.size,
            myBalancePaise = myBalance,
            counterparty = counterparty,
            anyoneUnsettled = plan.isNotEmpty(),
            isJustMe = group.memberIds.size <= 1,
            isCreator = group.isCreator(me),
            days = days,
            members = members,
            suggestions = suggestions,
            hasPending = group.hasPendingWrites || expenses.any { it.hasPendingWrites } || settlements.any { it.hasPendingWrites },
            toConfirm = toConfirm.map { it.second },
        )
    }
}
