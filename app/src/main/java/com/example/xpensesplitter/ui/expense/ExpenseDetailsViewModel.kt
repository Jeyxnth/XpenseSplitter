package com.example.xpensesplitter.ui.expense

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.Session
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel(assistedFactory = ExpenseDetailsViewModel.Factory::class)
class ExpenseDetailsViewModel @AssistedInject constructor(
    @Assisted("groupId") val groupId: String,
    @Assisted("expenseId") val expenseId: String,
    private val auth: AuthRepository,
    groups: GroupRepository,
    private val expenses: ExpenseRepository,
    @ApplicationContext context: Context,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("groupId") groupId: String, @Assisted("expenseId") expenseId: String): ExpenseDetailsViewModel
    }

    private val you = context.getString(R.string.you)

    val state: StateFlow<ExpenseDetailsState> = combine(
        groups.observeGroup(groupId),
        expenses.observeExpenses(groupId),
        expenses.observeActivity(groupId),
        expenses.pendingDeletes,
        auth.session,
    ) { g, e, a, pending, s ->
        val me = (s as? Session.SignedIn)?.uid ?: return@combine ExpenseDetailsState.Loading
        if (g !is Live.Ready || e !is Live.Ready) {
            return@combine if (g is Live.Failed || e is Live.Failed) ExpenseDetailsState.Gone(null) else ExpenseDetailsState.Loading
        }
        val log = (a as? Live.Ready)?.value.orEmpty()
        val expense = e.value.firstOrNull { it.id == expenseId }?.takeIf { it.id !in pending }
        if (expense == null) {
            val del = log.firstOrNull { it.expenseId == expenseId && it.type == ActivityType.DELETE }
            ExpenseDetailsState.Gone(del?.let { if (it.byUid == me) you else g.value.nameOf(it.byUid) })
        } else {
            ExpenseDetailsState.Ready(ExpenseDetailsMapper.map(g.value, expense, log, me, you))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExpenseDetailsState.Loading)

    /** Hides it now and deletes it after the undo window; the delete is logged. */
    fun delete() {
        val me = (auth.session.value as? Session.SignedIn)?.uid ?: return
        expenses.scheduleDelete(groupId, me, expenseId)
    }

    fun undoDelete() = expenses.undoDelete(expenseId)
}
