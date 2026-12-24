package com.example.xpensesplitter.ui.expense

import com.example.xpensesplitter.domain.ExpenseChange
import com.example.xpensesplitter.domain.ExpenseChanges
import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.Group
import java.time.Instant
import java.time.LocalDate

/** [name] is what the row says ("You" for me); [realName] gives the avatar its initial. */
data class PersonAmount(val uid: String, val name: String, val realName: String, val avatar: Avatar, val paise: Long, val isMe: Boolean)

/** One edit in the history: who, when, what changed, and what it did to my balance. */
data class HistoryEntry(
    val byName: String,
    val at: Instant?,
    val changes: List<ExpenseChange>,
    /** Change in my paid-minus-share, in paise; 0 if this edit didn't touch me. */
    val effectOnMe: Long,
)

data class ExpenseDetailsUi(
    val title: String,
    val amountPaise: Long,
    val date: LocalDate,
    val category: Category,
    val note: String?,
    val payers: List<PersonAmount>,
    val shares: List<PersonAmount>,
    /** Paid minus share for me: positive, I lent; negative, I owe; 0, not involved or even. */
    val myNetPaise: Long,
    val involvesMe: Boolean,
    val addedBy: String,
    val addedAt: Instant?,
    val canEdit: Boolean,
    val pendingSync: Boolean,
    /** Newest first. */
    val history: List<HistoryEntry>,
    /** Everyone's name by uid, for describing who-paid and split changes. */
    val names: Map<String, String>,
    val me: String,
)

sealed interface ExpenseDetailsState {
    data object Loading : ExpenseDetailsState
    /** The expense no longer exists; [deletedBy] is known when the log recorded it. */
    data class Gone(val deletedBy: String?) : ExpenseDetailsState
    data class Ready(val ui: ExpenseDetailsUi) : ExpenseDetailsState
}

object ExpenseDetailsMapper {
    fun map(group: Group, expense: Expense, activity: List<ExpenseActivity>, me: String, you: String): ExpenseDetailsUi {
        fun name(uid: String) = if (uid == me) you else group.nameOf(uid)
        fun person(uid: String, paise: Long) = PersonAmount(
            uid, name(uid), group.nameOf(uid), group.members[uid]?.avatar ?: Avatar.defaultFor(uid), paise, uid == me,
        )
        val history = activity
            .filter { it.expenseId == expense.id && it.type == ActivityType.EDIT && it.after != null }
            .sortedByDescending { it.at ?: Instant.MAX }
            .map { a ->
                HistoryEntry(
                    byName = name(a.byUid),
                    at = a.at,
                    changes = ExpenseChanges.between(a.before, a.after!!),
                    effectOnMe = ExpenseChanges.effectOn(me, a.before, a.after),
                )
            }
        val uids = (expense.paidBy.keys + expense.shares.keys)
        return ExpenseDetailsUi(
            title = expense.title,
            amountPaise = expense.amountPaise,
            date = expense.date,
            category = expense.category,
            note = expense.note,
            payers = expense.paidBy.map { (u, p) -> person(u, p) },
            shares = expense.shares.map { (u, p) -> person(u, p) }.sortedBy { !it.isMe },
            myNetPaise = (expense.paidBy[me] ?: 0L) - (expense.shares[me] ?: 0L),
            involvesMe = me in uids,
            addedBy = name(expense.createdBy),
            addedAt = expense.createdAt,
            canEdit = expense.createdBy == me || group.isCreator(me),
            pendingSync = expense.hasPendingWrites,
            history = history,
            names = (group.members.keys + uids).associateWith { name(it) },
            me = me,
        )
    }
}
