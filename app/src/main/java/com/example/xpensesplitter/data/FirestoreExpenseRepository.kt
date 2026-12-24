package com.example.xpensesplitter.data

import com.example.xpensesplitter.di.ApplicationScope
import com.example.xpensesplitter.domain.Recurrence
import com.example.xpensesplitter.domain.RecurringExpense
import com.example.xpensesplitter.domain.Repeat
import com.example.xpensesplitter.domain.model.Expense
import java.time.LocalDate
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.ExpenseDraft
import com.example.xpensesplitter.domain.repository.DataError
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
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
    private fun activity(groupId: String) = db.collection(Col.GROUPS).document(groupId).collection(Col.ACTIVITY)
    private fun recurring(groupId: String) = db.collection(Col.GROUPS).document(groupId).collection(Col.RECURRING)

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

    override fun addExpense(groupId: String, uid: String, draft: ExpenseDraft, repeat: Repeat): String {
        val ref = expenses(groupId).document()
        val fields = draft.toFields() + mapOf(
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        // Never awaited: the local cache shows it at once and it syncs when online.
        if (repeat == Repeat.NEVER) {
            failures.watch(WriteKind.EXPENSE, ref.set(fields))
        } else {
            val rule = recurring(groupId).document()
            val anchor = draft.date.dayOfMonth
            val batch = db.batch()
            batch.set(ref, fields + ("recurringId" to rule.id))
            batch.set(
                rule,
                draft.toFields().filterKeys { it != "date" } + mapOf(
                    "repeat" to repeat.name,
                    "anchorDay" to anchor,
                    "nextDate" to Recurrence.after(draft.date, repeat, anchor).toTimestamp(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            failures.watch(WriteKind.EXPENSE, batch.commit())
        }
        return ref.id
    }

    override fun observeRecurring(groupId: String): Flow<Live<List<RecurringExpense>>> =
        recurring(groupId).orderBy("nextDate").liveList { it.toRecurring() }

    override fun stopRecurring(groupId: String, recurringId: String) {
        failures.watch(WriteKind.EXPENSE, recurring(groupId).document(recurringId).delete())
    }

    override suspend fun addDueCopies(groupId: String, uid: String, memberIds: Set<String>, today: LocalDate): Int? {
        val rules = runCatching { recurring(groupId).get(Source.SERVER).await() }.getOrNull() ?: return null
        var added = 0
        for (doc in rules.documents) {
            val r = doc.toRecurring() ?: continue
            if (r.nextDate.isAfter(today)) continue
            if (!memberIds.containsAll(r.draft.paidBy.keys + r.draft.shares.keys)) continue
            added += runCatching {
                db.runTransaction { tx ->
                    // Reads first: the rule as it is now, then each copy it would add.
                    val fresh = tx.get(doc.reference).toRecurring() ?: return@runTransaction 0
                    val due = Recurrence.due(fresh, today)
                    if (due.dates.isEmpty()) return@runTransaction 0
                    val copies = due.dates.map { d -> d to expenses(groupId).document(Recurrence.copyId(fresh.id, d)) }
                    val missing = copies.filter { (_, ref) -> !tx.get(ref).exists() }
                    for ((d, ref) in missing) {
                        tx.set(
                            ref,
                            fresh.draft.copy(date = d).toFields() + mapOf(
                                "createdBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "recurringId" to fresh.id,
                            ),
                        )
                    }
                    tx.update(doc.reference, mapOf("nextDate" to due.nextDate.toTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                    missing.size
                }.await()
            }.getOrDefault(0)
        }
        return added
    }

    /** The expense as this device knows it: the local cache first, so edits work offline. */
    private suspend fun current(ref: DocumentReference): DocumentSnapshot? =
        runCatching { ref.get(Source.CACHE).await() }.getOrNull()?.takeIf { it.exists() }
            ?: runCatching { ref.get(Source.SERVER).await() }.getOrNull()?.takeIf { it.exists() }

    override fun updateExpense(groupId: String, uid: String, expenseId: String, draft: ExpenseDraft) {
        val ref = expenses(groupId).document(expenseId)
        scope.launch {
            val doc = current(ref) ?: return@launch failures.report(WriteKind.EXPENSE, DataError.NOT_FOUND)
            val editCount = (doc.getLong("editCount") ?: 0L) + 1
            val fields = draft.toFields() + ("editCount" to editCount)
            val after = fields.filterKeys { it in SNAPSHOT_FIELDS }
            val batch = db.batch()
            batch.update(ref, fields)
            batch.set(
                activity(groupId).document("${expenseId}_e$editCount"),
                mapOf(
                    "type" to "edit",
                    "expenseId" to expenseId,
                    "by" to uid,
                    "at" to FieldValue.serverTimestamp(),
                    "before" to doc.rawExpenseSnapshot(),
                    "after" to after,
                ),
            )
            failures.watch(WriteKind.EXPENSE, batch.commit())
        }
    }

    override fun scheduleDelete(groupId: String, uid: String, expenseId: String) {
        _pendingDeletes.update { it + expenseId }
        deleteJobs.remove(expenseId)?.cancel()
        deleteJobs[expenseId] = scope.launch {
            delay(ExpenseRepository.UNDO_WINDOW_MS)
            deleteJobs.remove(expenseId)
            val ref = expenses(groupId).document(expenseId)
            val doc = current(ref)
            if (doc == null) {
                failures.report(WriteKind.EXPENSE, DataError.NOT_FOUND)
            } else {
                val batch = db.batch()
                batch.delete(ref)
                batch.set(
                    activity(groupId).document("${expenseId}_del"),
                    mapOf(
                        "type" to "delete",
                        "expenseId" to expenseId,
                        "by" to uid,
                        "at" to FieldValue.serverTimestamp(),
                        "before" to doc.rawExpenseSnapshot(),
                    ),
                )
                failures.watch(WriteKind.EXPENSE, batch.commit())
            }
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
                    "status" to if (uid == toUid) "confirmed" else "pending",
                ),
            ),
        )
        return ref.id
    }

    override fun respondToSettlement(groupId: String, settlementId: String, confirmed: Boolean) {
        failures.watch(
            WriteKind.SETTLEMENT,
            settlements(groupId).document(settlementId).update(
                mapOf(
                    "status" to if (confirmed) "confirmed" else "declined",
                    "respondedAt" to FieldValue.serverTimestamp(),
                ),
            ),
        )
    }

    override fun observeActivity(groupId: String): Flow<Live<List<ExpenseActivity>>> =
        activity(groupId)
            .orderBy("at", Query.Direction.DESCENDING)
            .liveList { it.toActivity() }

    override fun deleteSettlement(groupId: String, settlementId: String) {
        failures.watch(WriteKind.SETTLEMENT, settlements(groupId).document(settlementId).delete())
    }

    companion object {
        /** Must match snap() in firestore.rules. */
        private val SNAPSHOT_FIELDS = setOf("title", "amountPaise", "paidBy", "shares", "splitType", "category", "note", "date")

        /** Matches the snackbar's long duration closely enough; the snackbar is the visible timer. */
    }
}
