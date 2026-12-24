package com.example.xpensesplitter.ui.settings

import com.example.xpensesplitter.domain.BalanceCalculator
import com.example.xpensesplitter.domain.Repeat
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.countedLedger

data class SettingsMember(
    val uid: String,
    val name: String,
    val avatar: Avatar,
    val isMe: Boolean,
    val isCreator: Boolean,
    val balancePaise: Long,
    /** I made the group, this is someone else, and they're settled up. */
    val canRemove: Boolean,
)

data class GroupSettingsUi(
    val groupId: String,
    val name: String,
    val isCreator: Boolean,
    val members: List<SettingsMember>,
    val myBalancePaise: Long,
    /** Anyone but the creator may leave, once settled up. */
    val canLeave: Boolean,
    /** Someone else still owes or is owed, so I can't remove them yet. */
    val someoneUnsettled: Boolean,
    val deleting: Boolean,
)

/** One repeating expense in the group, with Stop. */
data class RecurringLine(
    val id: String,
    val title: String,
    val amountPaise: Long,
    val repeat: Repeat,
    val nextDate: java.time.LocalDate,
    /** Someone it is split with has left, so no copies are added until it is set up again. */
    val paused: Boolean,
)

sealed interface GroupSettingsState {
    data object Loading : GroupSettingsState
    /** Deleted, or I'm no longer in it. */
    data object Gone : GroupSettingsState
    /** [group] is kept for the writes that need it (rename also updates the invite). */
    data class Ready(val ui: GroupSettingsUi, val group: Group) : GroupSettingsState
}

object GroupSettingsMapper {
    fun map(group: Group, expenses: List<Expense>, settlements: List<Settlement>, me: String): GroupSettingsUi {
        val balances = BalanceCalculator.balances(
            expenses.map { it.toLedger() },
            settlements.countedLedger(),
            group.memberIds.toSet(),
        )
        val iCreated = group.isCreator(me)
        val members = group.currentMembers
            .map { m ->
                val b = balances[m.uid] ?: 0L
                SettingsMember(
                    uid = m.uid,
                    name = m.name,
                    avatar = m.avatar ?: Avatar.defaultFor(m.uid),
                    isMe = m.uid == me,
                    isCreator = group.isCreator(m.uid),
                    balancePaise = b,
                    canRemove = iCreated && m.uid != me && b == 0L,
                )
            }
            .sortedBy { !it.isMe }
        val mine = balances[me] ?: 0L
        return GroupSettingsUi(
            groupId = group.id,
            name = group.name,
            isCreator = iCreated,
            members = members,
            myBalancePaise = mine,
            canLeave = !iCreated && mine == 0L,
            someoneUnsettled = iCreated && members.any { !it.isMe && it.balancePaise != 0L },
            deleting = group.deleting,
        )
    }
}
