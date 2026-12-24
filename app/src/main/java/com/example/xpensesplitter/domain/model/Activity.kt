package com.example.xpensesplitter.domain.model

import java.time.Instant
import java.time.LocalDate

/** The parts of an expense that decide who owes what, as recorded in the activity log. */
data class ExpenseSnapshot(
    val title: String,
    val amountPaise: Long,
    val paidBy: Map<String, Long>,
    val shares: Map<String, Long>,
    val splitType: String,
    val category: String?,
    val note: String?,
    val date: LocalDate,
)

enum class ActivityType { EDIT, DELETE }

/**
 * One entry in a group's activity log: someone edited or deleted an expense. The server
 * checks that [before] and [after] match the real expense, and nobody can change or remove
 * an entry, so the log can be trusted.
 */
data class ExpenseActivity(
    val id: String,
    val type: ActivityType,
    val expenseId: String,
    val byUid: String,
    val at: Instant?,
    val before: ExpenseSnapshot,
    /** Null for a delete. */
    val after: ExpenseSnapshot?,
)
