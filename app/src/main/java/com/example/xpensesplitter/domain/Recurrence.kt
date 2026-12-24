package com.example.xpensesplitter.domain

import com.example.xpensesplitter.domain.model.ExpenseDraft
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class Repeat { NEVER, WEEKLY, MONTHLY }

/**
 * An expense that repeats: what to add, how often, and the next date it is due.
 * [anchorDay] is the day of the month it started on, so a bill on the 31st lands on the
 * last day of shorter months and goes back to the 31st after them.
 */
data class RecurringExpense(
    val id: String,
    val draft: ExpenseDraft,
    val repeat: Repeat,
    val anchorDay: Int,
    val nextDate: LocalDate,
    val createdBy: String,
)

object Recurrence {
    /** At most this many copies are added in one go after a long gap; the rest follow next time. */
    const val MAX_CATCH_UP = 12

    fun after(date: LocalDate, repeat: Repeat, anchorDay: Int): LocalDate = when (repeat) {
        Repeat.WEEKLY -> date.plusWeeks(1)
        Repeat.MONTHLY -> {
            val m = date.plusMonths(1)
            m.withDayOfMonth(minOf(anchorDay, m.lengthOfMonth()))
        }
        Repeat.NEVER -> error("Never doesn't repeat")
    }

    data class Due(val dates: List<LocalDate>, val nextDate: LocalDate)

    /** The dates due on or before [today], oldest first, and the next date after them. */
    fun due(r: RecurringExpense, today: LocalDate, max: Int = MAX_CATCH_UP): Due {
        val dates = ArrayList<LocalDate>()
        var next = r.nextDate
        while (!next.isAfter(today) && dates.size < max) {
            dates += next
            next = after(next, r.repeat, r.anchorDay)
        }
        return Due(dates, next)
    }

    /**
     * The id of the copy added for [date]. The same on every phone, so two members opening
     * the app at once can't add the same week twice.
     */
    fun copyId(recurringId: String, date: LocalDate): String =
        recurringId + "_" + date.format(DateTimeFormatter.BASIC_ISO_DATE)
}
