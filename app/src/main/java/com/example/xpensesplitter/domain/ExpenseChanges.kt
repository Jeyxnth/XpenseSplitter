package com.example.xpensesplitter.domain

import com.example.xpensesplitter.domain.model.ExpenseSnapshot
import java.time.LocalDate

/** What an edit changed, in the order a person would want to read it: money first. */
sealed interface ExpenseChange {
    data class Amount(val from: Long, val to: Long) : ExpenseChange
    /** Who paid, or how much each payer paid, changed. */
    data class Payers(val from: Map<String, Long>, val to: Map<String, Long>) : ExpenseChange
    /** Who shares it, or how much each person's share is, changed. */
    data class Shares(val from: Map<String, Long>, val to: Map<String, Long>) : ExpenseChange
    data class Title(val from: String, val to: String) : ExpenseChange
    data class Date(val from: LocalDate, val to: LocalDate) : ExpenseChange
    data class Category(val from: String?, val to: String?) : ExpenseChange
    data class Note(val from: String?, val to: String?) : ExpenseChange
}

object ExpenseChanges {
    fun between(before: ExpenseSnapshot, after: ExpenseSnapshot): List<ExpenseChange> = buildList {
        if (before.amountPaise != after.amountPaise) add(ExpenseChange.Amount(before.amountPaise, after.amountPaise))
        if (before.paidBy != after.paidBy) add(ExpenseChange.Payers(before.paidBy, after.paidBy))
        if (before.shares != after.shares) add(ExpenseChange.Shares(before.shares, after.shares))
        if (before.title != after.title) add(ExpenseChange.Title(before.title, after.title))
        if (before.date != after.date) add(ExpenseChange.Date(before.date, after.date))
        if (before.category != after.category) add(ExpenseChange.Category(before.category, after.category))
        if (before.note != after.note) add(ExpenseChange.Note(before.note, after.note))
    }

    /** How the edit moved one person's position (paid minus share), in paise; 0 if it didn't. */
    fun effectOn(uid: String, before: ExpenseSnapshot, after: ExpenseSnapshot): Long {
        fun net(s: ExpenseSnapshot) = (s.paidBy[uid] ?: 0L) - (s.shares[uid] ?: 0L)
        return net(after) - net(before)
    }
}
