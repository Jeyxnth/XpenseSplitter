package com.example.xpensesplitter.ui.group

import com.example.xpensesplitter.data.RecurringRunner
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.Session
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = GroupViewModel.Factory::class)
class GroupViewModel @AssistedInject constructor(
    @Assisted val groupId: String,
    private val auth: AuthRepository,
    groups: GroupRepository,
    private val expenses: ExpenseRepository,
    connectivity: ConnectivityMonitor,
    @ApplicationContext context: Context,
    runner: RecurringRunner,
) : ViewModel() {

    init {
        viewModelScope.launch {
            combine(auth.session, groups.observeGroup(groupId), connectivity.isOnline) { s, g, online ->
                if (online && s is Session.SignedIn && g is Live.Ready) s.uid to g.value else null
            }.collect { ready -> ready?.let { (uid, g) -> runner.run(listOf(g), uid) } }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(groupId: String): GroupViewModel
    }

    private val you = context.getString(R.string.you)
    private val youLower = context.getString(R.string.you_lower)
    private val retry = MutableStateFlow(0)

    val state: StateFlow<GroupScreenState> = combine(auth.session, retry) { s, _ -> s }.flatMapLatest { s ->
        if (s !is Session.SignedIn) return@flatMapLatest flowOf(GroupScreenState.Loading)
        combine(
            groups.observeGroup(groupId),
            expenses.observeExpenses(groupId),
            expenses.observeSettlements(groupId),
            expenses.observeActivity(groupId),
            expenses.pendingDeletes,
        ) { g, e, st, a, pending ->
            when {
                g is Live.Failed || e is Live.Failed || st is Live.Failed -> GroupScreenState.Error
                g is Live.Ready && e is Live.Ready && st is Live.Ready -> GroupScreenState.Ready(
                    GroupMapper.map(
                        g.value, e.value.filter { it.id !in pending }, st.value, s.uid, you, youLower,
                        // The log is extra: the group still shows if it can't be read.
                        activity = (a as? Live.Ready)?.value.orEmpty(),
                    ),
                )
                else -> GroupScreenState.Loading
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupScreenState.Loading)

    val offline: StateFlow<Boolean> = combine(connectivity.isOnline, flowOf(Unit)) { online, _ -> !online }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun retry() {
        retry.value++
    }

    fun confirmPayment(id: String) = expenses.respondToSettlement(groupId, id, confirmed = true)
    fun declinePayment(id: String) = expenses.respondToSettlement(groupId, id, confirmed = false)
    fun removePayment(id: String) = expenses.deleteSettlement(groupId, id)
}
