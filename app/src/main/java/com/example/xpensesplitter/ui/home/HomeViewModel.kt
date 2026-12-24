package com.example.xpensesplitter.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.domain.BalanceCalculator
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.UserProfile
import com.example.xpensesplitter.domain.model.countedLedger
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.ProfileRepository
import com.example.xpensesplitter.domain.repository.Session
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val groups: GroupRepository,
    private val expenses: ExpenseRepository,
    profiles: ProfileRepository,
    connectivity: ConnectivityMonitor,
) : ViewModel() {

    private val retry = MutableStateFlow(0)

    private val session = auth.session.map { it as? Session.SignedIn }

    private val profile: StateFlow<UserProfile?> = session.flatMapLatest { s ->
        if (s == null) flowOf(null) else profiles.observeProfile(s.uid).map { (it as? Live.Ready)?.value }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val content: Flow<HomeContent> = combine(session, retry) { s, _ -> s }.flatMapLatest { s ->
        if (s == null) return@flatMapLatest flowOf(HomeContent.Loading)
        groups.observeGroups(s.uid).flatMapLatest { live ->
            when (live) {
                Live.Loading -> flowOf(HomeContent.Loading)
                is Live.Failed -> flowOf(HomeContent.Error)
                // A group its creator started deleting is hidden from everyone else; the creator
                // still sees it so they can finish the delete.
                is Live.Ready -> live.value.filter { !it.deleting || it.isCreator(s.uid) }.let { visible -> if (visible.isEmpty()) {
                    flowOf(HomeContent.Ready(emptyList()))
                } else {
                    combine(visible.map { summaryOf(it, s.uid) }) { HomeContent.Ready(it.toList()) }
                } }
            }
        }
    }

    /** One group's line on Home, kept live. Shows 0 until that group's ledger has loaded. */
    private fun summaryOf(group: Group, me: String): Flow<GroupSummary> =
        combine(expenses.observeExpenses(group.id), expenses.observeSettlements(group.id), expenses.pendingDeletes) { e, st, pending ->
            val ex = (e as? Live.Ready)?.value.orEmpty().filter { it.id !in pending }
            val se = (st as? Live.Ready)?.value.orEmpty()
            val balance = BalanceCalculator.balances(ex.map { it.toLedger() }, se.countedLedger(), group.memberIds.toSet())[me] ?: 0L
            GroupSummary(
                id = group.id,
                name = group.name,
                memberCount = group.memberIds.size,
                myBalancePaise = balance,
                pending = group.hasPendingWrites || ex.any { it.hasPendingWrites } || se.any { it.hasPendingWrites },
            )
        }.onStart { emit(GroupSummary(group.id, group.name, group.memberIds.size, 0, group.hasPendingWrites)) }

    val state: StateFlow<HomeUiState> = combine(content, connectivity.isOnline, session, profile) { c, online, s, p ->
        HomeUiState(
            content = c,
            overallPaise = (c as? HomeContent.Ready)?.groups?.sumOf { it.myBalancePaise } ?: 0L,
            offline = !online,
            userName = p?.name ?: s?.name.orEmpty(),
            avatar = p?.avatar ?: Avatar.defaultFor(s?.uid.orEmpty()),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        // Start with the signed-in name so the avatar letter is right from the first frame.
        (auth.session.value as? Session.SignedIn).let { s ->
            HomeUiState(userName = s?.name.orEmpty(), avatar = Avatar.defaultFor(s?.uid.orEmpty()))
        },
    )

    fun retry() {
        retry.value++
    }

    /** Creates the group (works offline) and returns its id, or null if the name is empty. */
    fun createGroup(name: String): String? {
        val s = auth.session.value as? Session.SignedIn ?: return null
        val clean = Validation.cleanName(name).take(60)
        if (clean.isEmpty()) return null
        val p = profile.value
        return groups.createGroup(
            uid = s.uid,
            creatorName = p?.name ?: s.name,
            creatorPhotoUrl = p?.photoUrl ?: s.photoUrl,
            creatorUpi = p?.upiId,
            creatorAvatar = p?.avatar,
            name = clean,
        )
    }
}
