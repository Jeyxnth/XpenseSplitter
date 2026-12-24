package com.example.xpensesplitter.ui.invite

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.domain.InviteCodes
import com.example.xpensesplitter.domain.model.InvitePreview
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.DataError
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.Outcome
import com.example.xpensesplitter.domain.repository.ProfileRepository
import com.example.xpensesplitter.domain.repository.Session
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The link a QR code carries; the app opens it, and the code alone works as typed text too. */
object InviteLink {
    const val SCHEME = "xpensesplitter"
    fun of(code: String) = "$SCHEME://join/$code"
}

data class InviteUi(val groupName: String, val code: String) {
    val pretty get() = InviteCodes.pretty(code)
    val link get() = InviteLink.of(code)
}

@HiltViewModel(assistedFactory = InviteViewModel.Factory::class)
class InviteViewModel @AssistedInject constructor(
    @Assisted val groupId: String,
    groups: GroupRepository,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(groupId: String): InviteViewModel
    }

    /** Null while loading or if the group can't be read. */
    val state: StateFlow<InviteUi?> = groups.observeGroup(groupId)
        .map { (it as? Live.Ready)?.value?.let { g -> InviteUi(g.name, g.inviteCode) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

enum class JoinProblem { CODE_INVALID, NOT_FOUND, OFFLINE, OTHER }

/** Typed or scanned code → preview of the group → join. Nothing joins without the tap. */
@HiltViewModel(assistedFactory = JoinViewModel.Factory::class)
class JoinViewModel @AssistedInject constructor(
    @Assisted initialCode: String?,
    private val auth: AuthRepository,
    private val groups: GroupRepository,
    private val profiles: ProfileRepository,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(initialCode: String?): JoinViewModel
    }

    var codeText by mutableStateOf(initialCode?.let { InviteCodes.normalize(it)?.let(InviteCodes::pretty) ?: it }.orEmpty())
        private set
    var preview by mutableStateOf<InvitePreview?>(null)
        private set
    var problem by mutableStateOf<JoinProblem?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    private val _joined = Channel<String>(Channel.BUFFERED)
    /** The group id to open, after joining or if I was already in it. */
    val joined = _joined.receiveAsFlow()

    init {
        if (initialCode != null) lookUp()
    }

    fun onCode(t: String) {
        codeText = t.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == ' ' }.take(11)
        problem = null
        preview = null
        // Look up as soon as a full code is typed, so nobody has to find another button.
        if (InviteCodes.normalize(codeText) != null) lookUp()
    }

    /** From the scanner: a link or a bare code. */
    fun onScanned(raw: String) {
        val code = InviteCodes.normalize(raw)
        if (code == null) {
            problem = JoinProblem.CODE_INVALID
            return
        }
        codeText = InviteCodes.pretty(code)
        lookUp()
    }

    fun lookUp() {
        val code = InviteCodes.normalize(codeText) ?: run { problem = JoinProblem.CODE_INVALID; return }
        if (busy) return
        busy = true
        problem = null
        viewModelScope.launch {
            when (val r = groups.previewInvite(code)) {
                is Outcome.Success -> preview = r.value
                is Outcome.Failure -> problem = r.error.toProblem()
            }
            busy = false
        }
    }

    fun join() {
        val invite = preview ?: return
        val s = auth.session.value as? Session.SignedIn ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            val profile = (profiles.observeProfile(s.uid).first { it !is Live.Loading } as? Live.Ready)?.value
            val r = groups.joinGroup(
                uid = s.uid,
                name = profile?.name ?: s.name,
                photoUrl = profile?.photoUrl ?: s.photoUrl,
                upiId = profile?.upiId,
                avatar = profile?.avatar,
                invite = invite,
            )
            busy = false
            when {
                r is Outcome.Success -> _joined.trySend(r.value)
                r is Outcome.Failure && r.error == DataError.ALREADY_MEMBER -> _joined.trySend(invite.groupId)
                r is Outcome.Failure -> problem = r.error.toProblem()
            }
        }
    }

    private fun DataError.toProblem() = when (this) {
        DataError.NOT_FOUND -> JoinProblem.NOT_FOUND
        DataError.OFFLINE -> JoinProblem.OFFLINE
        else -> JoinProblem.OTHER
    }
}
