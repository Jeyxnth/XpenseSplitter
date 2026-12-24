package com.example.xpensesplitter.ui.settle

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** The user-owned part of the screen: what they typed and which question is open. */
private data class SettleForm(
    val amountText: String? = null,
    val amountError: AmountError? = null,
    val confirm: ConfirmKind? = null,
)

sealed interface SettleEvent {
    data class Recorded(val direction: SettleDirection, val otherName: String, val amountPaise: Long) : SettleEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = SettleUpViewModel.Factory::class)
class SettleUpViewModel @AssistedInject constructor(
    @Assisted("groupId") private val groupId: String,
    @Assisted("otherUid") private val otherUid: String,
    private val auth: AuthRepository,
    groups: GroupRepository,
    private val expenses: ExpenseRepository,
    connectivity: ConnectivityMonitor,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("groupId") groupId: String, @Assisted("otherUid") otherUid: String): SettleUpViewModel
    }

    private val form = MutableStateFlow(SettleForm())
    private val _events = Channel<SettleEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val ledger = auth.session.flatMapLatest { session ->
        if (session !is Session.SignedIn) return@flatMapLatest emptyFlow()
        combine(
            groups.observeGroup(groupId),
            expenses.observeExpenses(groupId),
            expenses.observeSettlements(groupId),
            expenses.pendingDeletes,
        ) { g, e, s, hidden ->
            when {
                g is Live.Failed -> SettleUpUiState(loading = false, unavailable = true)
                g is Live.Ready && e is Live.Ready && s is Live.Ready ->
                    SettleUpMapper.map(g.value, e.value.filter { it.id !in hidden }, s.value, session.uid, otherUid)
                else -> SettleUpUiState()
            }
        }
    }

    val state: StateFlow<SettleUpUiState> = combine(ledger, form, connectivity.isOnline) { base, f, online ->
        base.copy(
            amountText = f.amountText ?: base.amountText,
            amountError = f.amountError,
            confirm = f.confirm,
            offline = !online,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettleUpUiState())

    /**
     * What the amount field shows, held in Compose state so each keystroke lands on the text the
     * person just saw. Going round the combined flow first can drop or reorder fast typing.
     */
    var amountField by mutableStateOf<String?>(null)
        private set

    fun onAmountChange(text: String) {
        val clean = text.filter { it.isDigit() || it == '.' || it == ',' }.take(16)
        amountField = clean
        form.update { it.copy(amountText = clean, amountError = null) }
    }

    /** Checks the amount before a UPI app opens or a payment is recorded. */
    fun validate(): Boolean {
        val error = SettleUpMapper.validate(amountField ?: state.value.amountText)
        form.update { it.copy(amountError = error) }
        return error == null
    }

    fun onReturnedFromUpi() = form.update { it.copy(confirm = ConfirmKind.AFTER_UPI) }

    fun onRecordOtherWay() {
        if (!validate()) return
        val kind = if (state.value.direction == SettleDirection.I_PAY) ConfirmKind.PAID_OTHER_WAY else ConfirmKind.RECEIVED
        form.update { it.copy(confirm = kind) }
    }

    fun onDismissConfirm() = form.update { it.copy(confirm = null) }

    /** Records the payment the user just confirmed. Never called without their tap. */
    fun onConfirm() {
        val s = state.value.let { st -> amountField?.let { st.copy(amountText = it) } ?: st }
        val me = (auth.session.value as? Session.SignedIn)?.uid ?: return
        val amount = s.amountPaise ?: return
        val (from, to) = if (s.direction == SettleDirection.I_PAY) me to otherUid else otherUid to me
        expenses.recordSettlement(groupId, me, from, to, amount)
        form.update { it.copy(confirm = null) }
        _events.trySend(SettleEvent.Recorded(s.direction, s.otherName, amount))
    }
}
