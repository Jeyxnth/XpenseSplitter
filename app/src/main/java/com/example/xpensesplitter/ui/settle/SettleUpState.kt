package com.example.xpensesplitter.ui.settle

import com.example.xpensesplitter.domain.BalanceCalculator
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.domain.SettlementPlanner
import com.example.xpensesplitter.domain.UpiLink
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import com.example.xpensesplitter.domain.model.countedLedger

enum class SettleDirection { I_PAY, I_RECEIVE }

enum class AmountError { EMPTY, ZERO, INVALID }

/** Which question the confirm dialog is asking. */
enum class ConfirmKind {
    /** Back from a UPI app: did it go through? */
    AFTER_UPI,
    /** I paid another way (cash, another app). */
    PAID_OTHER_WAY,
    /** They paid me. */
    RECEIVED,
}

data class SettleUpUiState(
    val loading: Boolean = true,
    /** The group is gone or the other person is no longer in it. */
    val unavailable: Boolean = false,
    val groupId: String = "",
    val groupName: String = "",
    val direction: SettleDirection = SettleDirection.I_PAY,
    val otherUid: String = "",
    val otherName: String = "",
    val otherAvatar: Avatar = Avatar.defaultFor(""),
    /** What the settlement plan says moves between us in [direction]; 0 if nothing. */
    val owedPaise: Long = 0,
    /** What I've said I paid them that they haven't confirmed yet. Not counted in [owedPaise]. */
    val pendingPaise: Long = 0,
    val amountText: String = "",
    val amountError: AmountError? = null,
    /** The payee's UPI ID, only when I pay and they have added one. */
    val payeeUpiId: String? = null,
    /** My own UPI ID, for the reminder when they owe me. */
    val myUpiId: String? = null,
    val confirm: ConfirmKind? = null,
    val offline: Boolean = false,
) {
    /** The typed amount in paise, when it is valid and above zero. */
    val amountPaise: Long? get() = Money.parse(amountText)?.takeIf { it > 0 }

    /** The `upi://pay` link for the typed amount, or null when UPI can't be offered. */
    val upiLink: String?
        get() = if (direction != SettleDirection.I_PAY) null
        else payeeUpiId?.let { id -> amountPaise?.let { UpiLink.pay(id, otherName, it, groupName) } }

    /** What is still to pay after payments waiting for confirmation. */
    val remainingPaise: Long get() = (owedPaise - pendingPaise).coerceAtLeast(0)

    /** The figure on the board: the typed amount, else what is still to pay. */
    val boardPaise: Long get() = amountPaise ?: remainingPaise
}

/** Pure mapping from the group's ledger to the Settle up screen. */
object SettleUpMapper {

    /** Ledger part of the state; the form fields ([amountText] etc.) are kept by the caller. */
    fun map(
        group: Group,
        expenses: List<Expense>,
        settlements: List<Settlement>,
        me: String,
        otherUid: String,
    ): SettleUpUiState {
        val other = group.members[otherUid]
        if (other == null || otherUid == me || otherUid !in group.memberIds || me !in group.memberIds) {
            return SettleUpUiState(loading = false, unavailable = true, groupId = group.id, groupName = group.name)
        }
        val balances = BalanceCalculator.balances(
            expenses.map { it.toLedger() },
            settlements.countedLedger(),
            group.memberIds.toSet(),
        )
        val plan = SettlementPlanner.suggest(balances)
        val iPay = plan.firstOrNull { it.fromUid == me && it.toUid == otherUid }?.amountPaise
        val theyPay = plan.firstOrNull { it.fromUid == otherUid && it.toUid == me }?.amountPaise
        val direction = if (iPay == null && theyPay != null) SettleDirection.I_RECEIVE else SettleDirection.I_PAY
        val owed = (if (direction == SettleDirection.I_PAY) iPay else theyPay) ?: 0L
        val pending = if (direction == SettleDirection.I_PAY) {
            settlements.filter { it.status == SettlementStatus.PENDING && it.fromUid == me && it.toUid == otherUid }
                .sumOf { it.amountPaise }
        } else 0L
        val remaining = (owed - pending).coerceAtLeast(0)
        return SettleUpUiState(
            loading = false,
            groupId = group.id,
            groupName = group.name,
            direction = direction,
            otherUid = otherUid,
            otherName = other.name,
            otherAvatar = other.avatar ?: Avatar.defaultFor(otherUid),
            owedPaise = owed,
            pendingPaise = pending,
            amountText = if (remaining > 0) Money.toInput(remaining) else "",
            payeeUpiId = if (direction == SettleDirection.I_PAY) other.upiId?.trim()?.takeIf { it.isNotEmpty() } else null,
            myUpiId = group.members[me]?.upiId?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    fun validate(amountText: String): AmountError? {
        if (amountText.isBlank()) return AmountError.EMPTY
        val paise = Money.parse(amountText) ?: return AmountError.INVALID
        return if (paise <= 0) AmountError.ZERO else null
    }
}
