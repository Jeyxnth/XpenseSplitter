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

/** Painted motifs from lorry and signboard art. INITIAL paints the first letter of the name. */
enum class AvatarMotif { INITIAL, FLOWER, SUN, STAR, PAISLEY, MOON }

/** A painted avatar: a colour and a motif. Stored as "COLOUR:MOTIF", e.g. "RANI:FLOWER". */
data class Avatar(val colour: AvatarColour, val motif: AvatarMotif) {
    fun encode(): String = "${colour.name}:${motif.name}"

    companion object {
        fun decode(value: String?): Avatar? {
            val parts = value?.split(':') ?: return null
            if (parts.size != 2) return null
            val colour = AvatarColour.entries.firstOrNull { it.name == parts[0] } ?: return null
            val motif = AvatarMotif.entries.firstOrNull { it.name == parts[1] } ?: return null
            return Avatar(colour, motif)
        }

        /** Used until someone picks their own: a colour fixed by their id, with their initial. */
        fun defaultFor(uid: String): Avatar {
            var h = 0
            uid.forEach { h = 31 * h + it.code }
            return Avatar(AvatarColour.entries[Math.floorMod(h, AvatarColour.entries.size)], AvatarMotif.INITIAL)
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
) {
    fun toLedger() = LedgerExpense(paidBy = paidBy, shares = shares)
}

data class Settlement(
    val id: String,
    val fromUid: String,
    val toUid: String,
    val amountPaise: Long,
    val createdBy: String,
    val createdAt: Instant?,
    val hasPendingWrites: Boolean = false,
) {
    fun toLedger() = LedgerSettlement(fromUid, toUid, amountPaise)
}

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
