package com.example.xpensesplitter.ui.expense

import com.example.xpensesplitter.domain.Repeat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.Session
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class FormPerson(val uid: String, val name: String, val avatar: Avatar, val isMe: Boolean)

sealed interface AddExpenseEvent {
    data class Saved(val title: String, val edited: Boolean) : AddExpenseEvent
    /** Nothing changed, so nothing was saved or logged. */
    data object Unchanged : AddExpenseEvent
}

/**
 * Add or edit one expense. The form lives in Compose state, so typing is never delayed by a
 * flow; the group and the expense being edited are read once when the screen opens.
 */
@HiltViewModel(assistedFactory = AddExpenseViewModel.Factory::class)
class AddExpenseViewModel @AssistedInject constructor(
    @Assisted("groupId") val groupId: String,
    @Assisted("expenseId") val expenseId: String?,
    private val auth: AuthRepository,
    private val groups: GroupRepository,
    private val expenses: ExpenseRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("groupId") groupId: String, @Assisted("expenseId") expenseId: String?): AddExpenseViewModel
    }

    var loading by mutableStateOf(true)
        private set
    /** The group or expense is gone, or I can't edit it. */
    var unavailable by mutableStateOf(false)
        private set
    var people by mutableStateOf(emptyList<FormPerson>())
        private set
    var form by mutableStateOf(ExpenseForm())
        private set
    /** Problems show only after the first Save tap, so nobody is scolded mid-typing. */
    var problem by mutableStateOf<FormProblem?>(null)
        private set
    var groupName by mutableStateOf("")
        private set

    val isEdit get() = expenseId != null
    private var original: Expense? = null
    private var triedSave = false
    private var startForm by mutableStateOf<ExpenseForm?>(null)

    /** Something was typed or changed since the form opened, so leaving would lose it. */
    val hasChanges get() = startForm != null && form != startForm

    private val _events = Channel<AddExpenseEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val me = (auth.session.value as? Session.SignedIn)?.uid
            val (g, e) = combine(groups.observeGroup(groupId), expenses.observeExpenses(groupId)) { g, e -> g to e }
                .first { (g, e) -> g !is Live.Loading && (expenseId == null || e !is Live.Loading) }
            val group = (g as? Live.Ready)?.value
            if (me == null || group == null || me !in group.memberIds) {
                unavailable = true; loading = false; return@launch
            }
            groupName = group.name
            if (expenseId == null) {
                people = peopleFor(group, me, extra = emptySet())
                form = ExpenseFormLogic.new(me, people.map { it.uid })
            } else {
                val ex = (e as? Live.Ready)?.value?.firstOrNull { it.id == expenseId }
                if (ex == null || !(ex.createdBy == me || group.isCreator(me))) {
                    unavailable = true; loading = false; return@launch
                }
                original = ex
                people = peopleFor(group, me, extra = ex.paidBy.keys + ex.shares.keys)
                form = ExpenseFormLogic.fromExpense(ex)
            }
            startForm = form
            loading = false
        }
    }

    /** Current members (me first), then anyone who has left but is in the expense being edited. */
    private fun peopleFor(group: Group, me: String, extra: Set<String>): List<FormPerson> {
        val current = group.currentMembers.sortedBy { it.uid != me }
        val former = extra.filter { it !in group.memberIds }.mapNotNull { group.members[it] }
        return (current + former).map { m ->
            FormPerson(m.uid, m.name, m.avatar ?: Avatar.defaultFor(m.uid), m.uid == me)
        }
    }

    private val order get() = people.map { it.uid }

    val status: SplitStatus get() = ExpenseFormLogic.status(form, order)
    val preview: Map<String, Long>? get() = ExpenseFormLogic.preview(form, order)

    private fun edit(change: (ExpenseForm) -> ExpenseForm) {
        form = change(form)
        if (triedSave) problem = (ExpenseFormLogic.toDraft(form, order) as? ExpenseFormLogic.Result.Problem)?.problem
    }

    fun onAmount(t: String) = edit { it.copy(amountText = t.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(16)) }
    fun onTitle(t: String) = edit { it.copy(title = t.take(80)) }
    fun onNote(t: String) = edit { it.copy(note = t.take(500)) }
    fun onCategory(c: Category) = edit { it.copy(category = c) }
    fun onDate(d: LocalDate) = edit { it.copy(date = d) }
    fun onRepeat(r: Repeat) = edit { it.copy(repeat = r) }
    fun onSinglePayer(uid: String) = edit { it.copy(singlePayer = uid, payerAmounts = null) }

    /** Switch to several payers, starting with the current payer holding the whole amount. */
    fun onSeveralPayers() = edit { f ->
        f.copy(payerAmounts = order.associateWith { if (it == f.singlePayer) f.amountText else "" })
    }

    fun onPayerAmount(uid: String, t: String) = edit { f ->
        f.copy(payerAmounts = (f.payerAmounts ?: emptyMap()) + (uid to t.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(16)))
    }

    fun onSplitType(t: SplitType) = edit { f ->
        if (f.splitType == t) f else f.copy(splitType = t, values = emptyMap())
    }

    fun onToggle(uid: String) = edit { f -> f.copy(included = if (uid in f.included) f.included - uid else f.included + uid) }
    fun onValue(uid: String, t: String) = edit { f -> f.copy(values = f.values + (uid to t.take(12))) }

    fun save() {
        triedSave = true
        val me = (auth.session.value as? Session.SignedIn)?.uid ?: return
        when (val r = ExpenseFormLogic.toDraft(form, order)) {
            is ExpenseFormLogic.Result.Problem -> problem = r.problem
            is ExpenseFormLogic.Result.Ok -> {
                problem = null
                val old = original
                when {
                    old == null -> {
                        // Saved locally at once and synced later.
                        expenses.addExpense(groupId, me, r.draft, form.repeat)
                        _events.trySend(AddExpenseEvent.Saved(r.draft.title, edited = false))
                    }
                    ExpenseFormLogic.sameAs(r.draft, old) -> _events.trySend(AddExpenseEvent.Unchanged)
                    else -> {
                        expenses.updateExpense(groupId, me, old.id, r.draft)
                        _events.trySend(AddExpenseEvent.Saved(r.draft.title, edited = true))
                    }
                }
            }
        }
    }
}
