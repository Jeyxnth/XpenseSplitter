package com.example.xpensesplitter.data

import com.example.xpensesplitter.di.ApplicationScope
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds the copies of repeating expenses that have come due. Runs when a member's app shows
 * the group, at most once a day per group once it has reached the server; any member's phone
 * can do it, and the fixed copy ids keep two phones from adding the same copy.
 */
@Singleton
class RecurringRunner @Inject constructor(
    private val expenses: ExpenseRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val doneOn = HashMap<String, LocalDate>()

    fun run(groups: List<Group>, uid: String) {
        scope.launch {
            mutex.withLock {
                val today = LocalDate.now()
                for (g in groups) {
                    if (g.deleting || uid !in g.memberIds || doneOn[g.id] == today) continue
                    val added = expenses.addDueCopies(g.id, uid, g.memberIds.toSet(), today)
                    if (added != null) doneOn[g.id] = today
                }
            }
        }
    }
}
