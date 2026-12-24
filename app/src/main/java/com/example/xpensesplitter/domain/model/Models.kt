package com.example.xpensesplitter.domain.model

import com.example.xpensesplitter.domain.LedgerExpense
import com.example.xpensesplitter.domain.LedgerSettlement
import com.example.xpensesplitter.domain.SplitType
import java.time.Instant
import java.time.LocalDate

data class UserProfile(
    val uid: String,
    val name: String,
    val email: String?,
    val photoUrl: String?,
    val upiId: String?,
    val avatar: Avatar? = null,
)

enum class AvatarColour { MARIGOLD, PEACOCK, RANI, LEAF, SKY, BRICK }

/** An avatar is the person's initial on a disc of the colour they pick. Stored as the colour name. */
data class Avatar(val colour: AvatarColour) {
    fun encode(): String = colour.name

    companion object {
        fun decode(value: String?): Avatar? =
            AvatarColour.entries.firstOrNull { it.name == value }?.let(::Avatar)

        /** Used until someone picks their own: a colour fixed by their id. */
        fun defaultFor(uid: String): Avatar {
            var h = 0
            uid.forEach { h = 31 * h + it.code }
            return Avatar(AvatarColour.entries[Math.floorMod(h, AvatarColour.entries.size)])
        }
    }
}

/** A person in a group's members map. [isCurrent] is false for people who have left. */
data class Member(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val upiId: String?,
    val isCurrent: Boolean,
    val avatar: Avatar? = null,
)

data class Group(
    val id: String,
    val name: String,
    val createdBy: String,
    val memberIds: List<String>,
    /** Everyone who has ever been in the group, so old expenses keep their names. */
    val members: Map<String, Member>,
    val inviteCode: String,
    val createdAt: Instant?,
    val hasPendingWrites: Boolean = false,
    /** The creator started deleting the group and it hasn't finished. */
    val deleting: Boolean = false,
) {
    /** Current members, sorted by name so lists and leftover paise are stable. */
    val currentMembers: List<Member>
        get() = memberIds.mapNotNull { members[it] }.sortedWith(compareBy({ it.name.lowercase() }, { it.uid }))

    fun nameOf(uid: String): String = members[uid]?.name ?: "Someone"

    fun isCreator(uid: String) = createdBy == uid
}

enum class Category(val key: String) {
    GENERAL("general"),
    FOOD("food"),
    GROCERIES("groceries"),
    TRAVEL("travel"),
    STAY("stay"),
    RENT("rent"),
    UTILITIES("utilities"),
    FUN("fun"),
    SHOPPING("shopping"),
    OTHER("other");

    companion object {
        fun fromKey(key: String?): Category = entries.firstOrNull { it.key == key } ?: GENERAL
    }
}

data class Expense(
    val id: String,
    val title: String,
    val amountPaise: Long,
    val paidBy: Map<String, Long>,
    val shares: Map<String, Long>,
    val splitType: SplitType,
    val category: Category,
    val note: String?,
    val date: LocalDate,
    val createdBy: String,
    val createdAt: Instant?,
    val updatedAt: Instant?,
    val hasPendingWrites: Boolean = false,
    /** How many times it has been edited; each edit has an entry in the group's activity log. */
    val editCount: Int = 0,
    /** Set when a repeating expense added this one. */
    val recurringId: String? = null,
) {
    fun toLedger() = LedgerExpense(paidBy = paidBy, shares = shares)
}

/** A payment the payer records waits for the receiver; one the receiver records counts at once. */
enum class SettlementStatus { PENDING, CONFIRMED, DECLINED }

data class Settlement(
    val id: String,
    val fromUid: String,
    val toUid: String,
    val amountPaise: Long,
    val createdBy: String,
    val createdAt: Instant?,
    val hasPendingWrites: Boolean = false,
    val status: SettlementStatus = SettlementStatus.CONFIRMED,
    val respondedAt: Instant? = null,
) {
    /** Only confirmed payments change balances. */
    val counts: Boolean get() = status == SettlementStatus.CONFIRMED

    fun toLedger() = LedgerSettlement(fromUid, toUid, amountPaise)
}

/** The payments that count towards balances, ready for the ledger. */
fun List<Settlement>.countedLedger() = filter { it.counts }.map { it.toLedger() }

data class InvitePreview(
    val code: String,
    val groupId: String,
    val groupName: String,
)

/** What a new or edited expense needs. Shares are already computed and validated. */
data class ExpenseDraft(
    val title: String,
    val amountPaise: Long,
    val paidBy: Map<String, Long>,
    val shares: Map<String, Long>,
    val splitType: SplitType,
    val category: Category,
    val note: String?,
    val date: LocalDate,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }
