package com.example.xpensesplitter.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.example.xpensesplitter.data.RecurringRunner
import com.example.xpensesplitter.domain.Feed
import com.example.xpensesplitter.domain.GroupLedger
import com.example.xpensesplitter.domain.PeopleBalances
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.UserProfile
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
    runner: RecurringRunner,
) : ViewModel() {

    private val retry = MutableStateFlow(0)

    init {
        // Add any repeating expenses that have come due, once there is a connection.
        viewModelScope.launch {
            auth.session.map { it as? Session.SignedIn }.flatMapLatest { s ->
                if (s == null) flowOf(null)
                else combine(groups.observeGroups(s.uid), connectivity.isOnline) { g, online -> if (online && g is Live.Ready) s.uid to g.value else null }
            }.collect { ready -> ready?.let { (uid, list) -> runner.run(list, uid) } }
        }
    }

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
                    combine(visible.map { ledgerOf(it) }) { loaded ->
                        val ledgers = loaded.map { it.first }
                        HomeContent.Ready(
                            groups = loaded.map { (l, pending) -> summaryOf(l, s.uid, pending) },
                            people = PeopleBalances.forMe(s.uid, ledgers),
                            feed = Feed.build(s.uid, ledgers),
                        )
                    }
                } }
            }
        }
    }

    /** One group's expenses, payments and activity, kept live, with whether any are unsynced. */
    private fun ledgerOf(group: Group): Flow<Pair<GroupLedger, Boolean>> =
        combine(
            expenses.observeExpenses(group.id),
            expenses.observeSettlements(group.id),
            expenses.observeActivity(group.id),
            expenses.pendingDeletes,
        ) { e, st, act, pending ->
            val ex = (e as? Live.Ready)?.value.orEmpty().filter { it.id !in pending }
            val se = (st as? Live.Ready)?.value.orEmpty()
            val ac = (act as? Live.Ready)?.value.orEmpty()
            GroupLedger(group, ex, se, ac) to (group.hasPendingWrites || ex.any { it.hasPendingWrites } || se.any { it.hasPendingWrites })
        }.onStart { emit(GroupLedger(group, emptyList(), emptyList(), emptyList()) to group.hasPendingWrites) }

    /** One group's line on Home. Shows 0 until that group's ledger has loaded. */
    private fun summaryOf(l: GroupLedger, me: String, pending: Boolean) = GroupSummary(
        id = l.group.id,
        name = l.group.name,
        memberCount = l.group.memberIds.size,
        myBalancePaise = l.balances()[me] ?: 0L,
        pending = pending,
    )

    val state: StateFlow<HomeUiState> = combine(content, connectivity.isOnline, session, profile) { c, online, s, p ->
        HomeUiState(
            content = c,
            overallPaise = (c as? HomeContent.Ready)?.groups?.sumOf { it.myBalancePaise } ?: 0L,
            offline = !online,
            userName = p?.name ?: s?.name.orEmpty(),
            myUpi = p?.upiId,
            myUid = s?.uid.orEmpty(),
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
