package com.example.xpensesplitter.data

import com.example.xpensesplitter.di.ApplicationScope
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.ExpenseDraft
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.WriteKind
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreExpenseRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val failures: WriteFailureBus,
    @param:ApplicationScope private val scope: CoroutineScope,
) : ExpenseRepository {

    private fun expenses(groupId: String) = db.collection(Col.GROUPS).document(groupId).collection(Col.EXPENSES)
    private fun settlements(groupId: String) = db.collection(Col.GROUPS).document(groupId).collection(Col.SETTLEMENTS)

    private val _pendingDeletes = MutableStateFlow<Set<String>>(emptySet())
    override val pendingDeletes: StateFlow<Set<String>> = _pendingDeletes.asStateFlow()
    private val deleteJobs = HashMap<String, Job>()

    override fun observeExpenses(groupId: String): Flow<Live<List<Expense>>> =
        expenses(groupId)
            .orderBy("date", Query.Direction.DESCENDING)
            .liveList { it.toExpense() }
            .combine(pendingDeletes) { live, hidden ->
                if (live is Live.Ready && hidden.isNotEmpty()) {
                    live.copy(value = live.value.filterNot { it.id in hidden })
                } else {
                    live
                }
            }

    override fun observeSettlements(groupId: String): Flow<Live<List<Settlement>>> =
        settlements(groupId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .liveList { it.toSettlement() }

    private fun ExpenseDraft.toFields(): Map<String, Any?> = mapOf(
        "title" to title.trim(),
        "amountPaise" to amountPaise,
        "paidBy" to paidBy,
        "shares" to shares,
        "splitType" to splitType.name,
        "category" to category.key,
        "note" to note?.trim()?.takeIf { it.isNotEmpty() },
        "date" to date.toTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    override fun addExpense(groupId: String, uid: String, draft: ExpenseDraft): String {
        val ref = expenses(groupId).document()
        val fields = draft.toFields() + mapOf(
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        // Never awaited: the local cache shows it at once and it syncs when online.
        failures.watch(WriteKind.EXPENSE, ref.set(fields))
        return ref.id
    }

    override fun updateExpense(groupId: String, expenseId: String, draft: ExpenseDraft) {
        failures.watch(WriteKind.EXPENSE, expenses(groupId).document(expenseId).update(draft.toFields()))
    }

    override fun scheduleDelete(groupId: String, expenseId: String) {
        _pendingDeletes.update { it + expenseId }
        deleteJobs.remove(expenseId)?.cancel()
        deleteJobs[expenseId] = scope.launch {
            delay(UNDO_WINDOW_MS)
            deleteJobs.remove(expenseId)
            failures.watch(WriteKind.EXPENSE, expenses(groupId).document(expenseId).delete())
            // Keep it hidden until the listener drops it, so it doesn't flash back.
            delay(2_000)
            _pendingDeletes.update { it - expenseId }
        }
    }

    override fun undoDelete(expenseId: String) {
        deleteJobs.remove(expenseId)?.cancel()
        _pendingDeletes.update { it - expenseId }
    }

    override fun recordSettlement(groupId: String, uid: String, fromUid: String, toUid: String, amountPaise: Long): String {
        val ref = settlements(groupId).document()
        failures.watch(
            WriteKind.SETTLEMENT,
            ref.set(
                mapOf(
                    "fromUid" to fromUid,
                    "toUid" to toUid,
                    "amountPaise" to amountPaise,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ),
        )
        return ref.id
    }

    override fun deleteSettlement(groupId: String, settlementId: String) {
        failures.watch(WriteKind.SETTLEMENT, settlements(groupId).document(settlementId).delete())
    }

    companion object {
        /** Matches the snackbar's long duration closely enough; the snackbar is the visible timer. */
        const val UNDO_WINDOW_MS = 6_000L
    }
}
