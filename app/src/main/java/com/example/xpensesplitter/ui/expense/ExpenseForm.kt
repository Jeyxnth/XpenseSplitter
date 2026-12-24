package com.example.xpensesplitter.ui.expense

import com.example.xpensesplitter.domain.Repeat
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
    /** What was typed per person for exact amounts (₹). */
    val values: Map<String, String> = emptyMap(),
    val category: Category = Category.GENERAL,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    /** New expenses only: add it again every week or month from [date]. */
    val repeat: Repeat = Repeat.NEVER,
)

enum class FormProblem { AMOUNT_MISSING, AMOUNT_TOO_LARGE, TITLE_MISSING, NOBODY_SHARES, SPLIT_OFF, PAYERS_OFF, VALUE_INVALID }

/** What the form shows under the split: how much is left to hand out, in the split's own unit. */
sealed interface SplitStatus {
    data object Ok : SplitStatus
    data object NeedAmount : SplitStatus
    /** Positive: still to assign. Negative: too much assigned. */
    data class RupeesLeft(val paise: Long) : SplitStatus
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
     * The form for editing [e]. Equal splits open as equal; anything else opens as exact
     * amounts with the stored paise, which includes expenses saved as percentages or shares.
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
        return if (e.splitType == SplitType.EQUAL) {
            base.copy(splitType = SplitType.EQUAL)
        } else {
            base.copy(splitType = SplitType.EXACT, values = e.shares.mapValues { Money.toInput(it.value) })
        }
    }

    fun payers(form: ExpenseForm, total: Long): Map<String, Long>? =
        form.payerAmounts?.mapValues { Money.parse(it.value.ifBlank { "0" }) ?: return null }?.filterValues { it > 0 }
            ?: mapOf(form.singlePayer to total)

    fun spec(form: ExpenseForm, order: List<String>): SplitSpec? = when (form.splitType) {
        SplitType.EQUAL -> SplitSpec.Equal(order.filter { it in form.included })
        else -> SplitSpec.Exact(order.associateWith { Money.parse(form.values[it].orEmpty().ifBlank { "0" }) ?: return null })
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
            else -> {
                if (total == null) return SplitStatus.NeedAmount
                val left = total - (spec as SplitSpec.Exact).amounts.values.sum()
                if (left == 0L) SplitStatus.Ok else SplitStatus.RupeesLeft(left)
            }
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
                    is SplitError.SharesDoNotAddUp -> FormProblem.SPLIT_OFF
                    else -> FormProblem.VALUE_INVALID
                },
            )
        }
    }

    /**
     * True when saving [draft] would change nothing that the edit log records. How the split was
     * entered doesn't count: an expense saved as shares that reopens as the same amounts is
     * unchanged.
     */
    fun sameAs(draft: ExpenseDraft, e: Expense) =
        draft.title == e.title && draft.amountPaise == e.amountPaise && draft.paidBy == e.paidBy &&
            draft.shares == e.shares && draft.category == e.category && draft.note == e.note &&
            draft.date == e.date

    sealed interface Result {
        data class Ok(val draft: ExpenseDraft) : Result
        data class Problem(val problem: FormProblem) : Result
    }
}
