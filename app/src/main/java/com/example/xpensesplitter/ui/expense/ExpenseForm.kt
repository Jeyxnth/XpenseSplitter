package com.example.xpensesplitter.ui.expense

import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.domain.SplitCalculator
import com.example.xpensesplitter.domain.SplitError
import com.example.xpensesplitter.domain.SplitOutcome
import com.example.xpensesplitter.domain.SplitSpec
import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.ExpenseDraft
import java.time.LocalDate

/** Everything the Add/Edit expense form holds, as typed. Pure data: no Android, no Firebase. */
data class ExpenseForm(
    val amountText: String = "",
    val title: String = "",
    /** Null means one person paid: [singlePayer]. Otherwise what each payer typed. */
    val payerAmounts: Map<String, String>? = null,
    val singlePayer: String = "",
    val splitType: SplitType = SplitType.EQUAL,
    /** Who shares it, for an equal split. */
    val included: Set<String> = emptySet(),
    /** What was typed per person for exact (₹), percent (%) or shares (weights). */
    val values: Map<String, String> = emptyMap(),
    val category: Category = Category.GENERAL,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
)

enum class FormProblem { AMOUNT_MISSING, AMOUNT_TOO_LARGE, TITLE_MISSING, NOBODY_SHARES, SPLIT_OFF, PAYERS_OFF, VALUE_INVALID }

/** What the form shows under the split: how much is left to hand out, in the split's own unit. */
sealed interface SplitStatus {
    data object Ok : SplitStatus
    data object NeedAmount : SplitStatus
    /** Positive: still to assign. Negative: too much assigned. */
    data class RupeesLeft(val paise: Long) : SplitStatus
    data class PercentLeft(val basisPoints: Int) : SplitStatus
    data object Invalid : SplitStatus
}

object ExpenseFormLogic {

    /** A fresh form: I paid, everyone shares equally. */
    fun new(me: String, members: List<String>, today: LocalDate = LocalDate.now()) = ExpenseForm(
        singlePayer = me,
        included = members.toSet(),
        date = today,
    )

    /**
     * The form for editing [e]. Percentages and share weights aren't stored, only the paise
     * they produced, so they are worked back from those; if weights can't be recovered the
     * split opens as exact amounts, which gives the same paise.
     */
    fun fromExpense(e: Expense): ExpenseForm {
        val base = ExpenseForm(
            amountText = Money.toInput(e.amountPaise),
            title = e.title,
            payerAmounts = if (e.paidBy.size > 1) e.paidBy.mapValues { Money.toInput(it.value) } else null,
            singlePayer = e.paidBy.keys.first(),
            category = e.category,
            date = e.date,
            note = e.note.orEmpty(),
            included = e.shares.keys,
        )
        return when (e.splitType) {
            SplitType.EQUAL -> base.copy(splitType = SplitType.EQUAL)
            SplitType.EXACT -> base.copy(splitType = SplitType.EXACT, values = e.shares.mapValues { Money.toInput(it.value) })
            SplitType.PERCENT -> {
                val bp = percentBack(e.shares, e.amountPaise)
                base.copy(splitType = SplitType.PERCENT, values = bp.mapValues { Money.formatPercent(it.value) })
            }
            SplitType.SHARES -> {
                val weights = weightsBack(e.shares)
                if (weights == null) {
                    base.copy(splitType = SplitType.EXACT, values = e.shares.mapValues { Money.toInput(it.value) })
                } else {
                    base.copy(splitType = SplitType.SHARES, values = weights.mapValues { it.value.toString() })
                }
            }
        }
    }

    /** Percent in basis points, rounded, with the last person absorbing rounding so they sum to 100%. */
    internal fun percentBack(shares: Map<String, Long>, total: Long): Map<String, Int> {
        if (total <= 0) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        shares.forEach { (uid, p) -> out[uid] = Math.round(p * 10_000.0 / total).toInt() }
        val diff = 10_000 - out.values.sum()
        out.keys.lastOrNull()?.let { out[it] = out.getValue(it) + diff }
        return out
    }

    /** Smallest whole weights that give exactly these shares, or null if they'd be too large. */
    internal fun weightsBack(shares: Map<String, Long>): Map<String, Int>? {
        val g = shares.values.fold(0L) { a, b -> gcd(a, b) }
        if (g <= 0) return null
        val w = shares.mapValues { it.value / g }
        return if (w.values.all { it in 1..SplitCalculator.MAX_SHARE_WEIGHT }) w.mapValues { it.value.toInt() } else null
    }

    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

    fun payers(form: ExpenseForm, total: Long): Map<String, Long>? =
        form.payerAmounts?.mapValues { Money.parse(it.value.ifBlank { "0" }) ?: return null }?.filterValues { it > 0 }
            ?: mapOf(form.singlePayer to total)

    fun spec(form: ExpenseForm, order: List<String>): SplitSpec? = when (form.splitType) {
        SplitType.EQUAL -> SplitSpec.Equal(order.filter { it in form.included })
        SplitType.EXACT -> SplitSpec.Exact(order.associateWith { Money.parse(form.values[it].orEmpty().ifBlank { "0" }) ?: return null })
        SplitType.PERCENT -> SplitSpec.Percent(order.associateWith { Money.parsePercent(form.values[it].orEmpty().ifBlank { "0" }) ?: return null })
        SplitType.SHARES -> SplitSpec.Shares(order.associateWith { form.values[it].orEmpty().ifBlank { "0" }.toIntOrNull()?.takeIf { w -> w >= 0 } ?: return null })
    }

    /** What each person's share comes to, as it would be saved; null until the split is complete. */
    fun preview(form: ExpenseForm, order: List<String>): Map<String, Long>? {
        val total = Money.parse(form.amountText)?.takeIf { it > 0 } ?: return null
        val spec = spec(form, order) ?: return null
        return (SplitCalculator.split(total, spec) as? SplitOutcome.Ok)?.shares
    }

    /** Live feedback under the split; [order] is the people in the form, in display order. */
    fun status(form: ExpenseForm, order: List<String>): SplitStatus {
        val total = Money.parse(form.amountText)?.takeIf { it > 0 }
        val spec = spec(form, order) ?: return SplitStatus.Invalid
        return when (form.splitType) {
            SplitType.EQUAL -> if (total == null) SplitStatus.NeedAmount else SplitStatus.Ok
            SplitType.EXACT -> {
                if (total == null) return SplitStatus.NeedAmount
                val left = total - (spec as SplitSpec.Exact).amounts.values.sum()
                if (left == 0L) SplitStatus.Ok else SplitStatus.RupeesLeft(left)
            }
            SplitType.PERCENT -> {
                val left = 10_000 - (spec as SplitSpec.Percent).basisPoints.values.sum()
                if (left == 0) SplitStatus.Ok else SplitStatus.PercentLeft(left)
            }
            SplitType.SHARES -> if (total == null) SplitStatus.NeedAmount else SplitStatus.Ok
        }
    }

    /** The draft to save, or the first problem to show. */
    fun toDraft(form: ExpenseForm, order: List<String>): Result {
        val total = Money.parse(form.amountText)?.takeIf { it > 0 } ?: return Result.Problem(FormProblem.AMOUNT_MISSING)
        if (total > Money.MAX_PAISE) return Result.Problem(FormProblem.AMOUNT_TOO_LARGE)
        val title = Validation.cleanName(form.title)
        if (title.isEmpty()) return Result.Problem(FormProblem.TITLE_MISSING)
        val paidBy = payers(form, total) ?: return Result.Problem(FormProblem.VALUE_INVALID)
        if (SplitCalculator.validatePayers(total, paidBy) != null) return Result.Problem(FormProblem.PAYERS_OFF)
        val spec = spec(form, order) ?: return Result.Problem(FormProblem.VALUE_INVALID)
        return when (val out = SplitCalculator.split(total, spec)) {
            is SplitOutcome.Ok -> Result.Ok(
                ExpenseDraft(
                    title = title.take(Validation.TITLE_MAX),
                    amountPaise = total,
                    paidBy = paidBy,
                    shares = out.shares,
                    splitType = form.splitType,
                    category = form.category,
                    note = form.note.trim().takeIf { it.isNotEmpty() }?.take(Validation.NOTE_MAX),
                    date = form.date,
                ),
            )
            is SplitOutcome.Invalid -> Result.Problem(
                when (out.error) {
                    SplitError.NoParticipants -> FormProblem.NOBODY_SHARES
                    SplitError.AmountTooLarge -> FormProblem.AMOUNT_TOO_LARGE
                    is SplitError.SharesDoNotAddUp, is SplitError.PercentagesDoNotAddUp -> FormProblem.SPLIT_OFF
                    else -> FormProblem.VALUE_INVALID
                },
            )
        }
    }

    /** True when saving [draft] would change nothing that the edit log records. */
    fun sameAs(draft: ExpenseDraft, e: Expense) =
        draft.title == e.title && draft.amountPaise == e.amountPaise && draft.paidBy == e.paidBy &&
            draft.shares == e.shares && draft.category == e.category && draft.note == e.note &&
            draft.date == e.date && draft.splitType == e.splitType

    sealed interface Result {
        data class Ok(val draft: ExpenseDraft) : Result
        data class Problem(val problem: FormProblem) : Result
    }
}
