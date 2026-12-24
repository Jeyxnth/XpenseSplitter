package com.example.xpensesplitter.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.DataError
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.Outcome
import com.example.xpensesplitter.domain.repository.Session
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GroupSettingsEvent {
    data class Renamed(val name: String) : GroupSettingsEvent
    data class Removed(val name: String) : GroupSettingsEvent
    data class Left(val groupName: String) : GroupSettingsEvent
    data class Deleted(val groupName: String) : GroupSettingsEvent
}

enum class DeleteProblem { OFFLINE, OTHER }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = GroupSettingsViewModel.Factory::class)
class GroupSettingsViewModel @AssistedInject constructor(
    @Assisted val groupId: String,
    private val auth: AuthRepository,
    private val groups: GroupRepository,
    private val expenses: ExpenseRepository,
    connectivity: ConnectivityMonitor,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(groupId: String): GroupSettingsViewModel
    }

    val state: StateFlow<GroupSettingsState> = auth.session.flatMapLatest { s ->
        if (s !is Session.SignedIn) return@flatMapLatest flowOf(GroupSettingsState.Loading)
        combine(
            groups.observeGroup(groupId),
            expenses.observeExpenses(groupId),
            expenses.observeSettlements(groupId),
            expenses.pendingDeletes,
        ) { g, e, st, pending ->
            when {
                g is Live.Failed -> GroupSettingsState.Gone
                g is Live.Ready && s.uid !in g.value.memberIds -> GroupSettingsState.Gone
                g is Live.Ready && e is Live.Ready && st is Live.Ready -> GroupSettingsState.Ready(
                    GroupSettingsMapper.map(g.value, e.value.filter { it.id !in pending }, st.value, s.uid),
                    g.value,
                )
                else -> GroupSettingsState.Loading
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupSettingsState.Loading)

    val online: StateFlow<Boolean> = connectivity.isOnline

    val recurring: StateFlow<List<RecurringLine>> = combine(groups.observeGroup(groupId), expenses.observeRecurring(groupId)) { g, r ->
        val members = (g as? Live.Ready)?.value?.memberIds?.toSet().orEmpty()
        (r as? Live.Ready)?.value.orEmpty().map {
            RecurringLine(
                id = it.id,
                title = it.draft.title,
                amountPaise = it.draft.amountPaise,
                repeat = it.repeat,
                nextDate = it.nextDate,
                paused = members.isNotEmpty() && !members.containsAll(it.draft.paidBy.keys + it.draft.shares.keys),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun stopRecurring(id: String) = expenses.stopRecurring(groupId, id)

    /** What's typed in the name field; null until the person types, so the saved name shows. */
    var nameField by mutableStateOf<String?>(null)
        private set
    var deleting by mutableStateOf(false)
        private set
    var deleteProblem by mutableStateOf<DeleteProblem?>(null)
        private set

    private val _events = Channel<GroupSettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val ready get() = (state.value as? GroupSettingsState.Ready)?.ui

    fun onName(t: String) {
        nameField = t.take(Validation.NAME_MAX)
    }

    fun canSaveName(current: String): Boolean {
        val typed = nameField?.let(Validation::cleanName) ?: return false
        return typed.isNotEmpty() && typed != current
    }

    fun saveName() {
        val ui = ready ?: return
        val clean = nameField?.let(Validation::cleanName)?.takeIf { it.isNotEmpty() && it != ui.name } ?: return
        val group = currentGroup() ?: return
        groups.renameGroup(group, clean)
        nameField = null
        _events.trySend(GroupSettingsEvent.Renamed(clean))
    }

    fun remove(uid: String) {
        val m = ready?.members?.firstOrNull { it.uid == uid } ?: return
        // Checked again against the latest numbers; the rules can't see balances.
        if (!m.canRemove) return
        groups.removeMember(groupId, uid)
        _events.trySend(GroupSettingsEvent.Removed(m.name))
    }

    fun leave() {
        val ui = ready ?: return
        val me = (auth.session.value as? Session.SignedIn)?.uid ?: return
        if (!ui.canLeave) return
        groups.leaveGroup(groupId, me)
        _events.trySend(GroupSettingsEvent.Left(ui.name))
    }

    fun delete() {
        val ui = ready ?: return
        if (!ui.isCreator || deleting) return
        val group = currentGroup() ?: return
        deleting = true
        deleteProblem = null
        viewModelScope.launch {
            when (val r = groups.deleteGroup(group)) {
                is Outcome.Success -> _events.trySend(GroupSettingsEvent.Deleted(ui.name))
                is Outcome.Failure -> deleteProblem = if (r.error == DataError.OFFLINE) DeleteProblem.OFFLINE else DeleteProblem.OTHER
            }
            deleting = false
        }
    }

    private fun currentGroup() = (state.value as? GroupSettingsState.Ready)?.group
}
