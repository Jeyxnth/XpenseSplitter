package com.example.xpensesplitter.ui.nav

import com.example.xpensesplitter.ui.about.LicencesScreen
import com.example.xpensesplitter.ui.about.PrivacyPolicyScreen
import androidx.compose.ui.platform.LocalContext
import com.example.xpensesplitter.domain.FeedKind
import com.example.xpensesplitter.domain.Reminders
import com.example.xpensesplitter.ui.components.sendReminder
import com.example.xpensesplitter.ui.home.HomeContent
import com.example.xpensesplitter.ui.home.MainActions
import com.example.xpensesplitter.ui.home.MainScreen
import com.example.xpensesplitter.ui.home.MainTab
import com.example.xpensesplitter.ui.home.PersonSheet
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.CompositionLocalProvider
import com.example.xpensesplitter.ui.components.LocalAppSnackbar
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.compose.ui.platform.LocalDensity
import com.example.xpensesplitter.ui.theme.LocalReducedMotion
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.domain.repository.DataError
import com.example.xpensesplitter.domain.repository.WriteFailures
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.ui.expense.AddExpenseEvent
import com.example.xpensesplitter.ui.expense.AddExpenseRoute
import com.example.xpensesplitter.ui.expense.ExpenseDetailsRoute
import com.example.xpensesplitter.ui.group.GroupScreen
import com.example.xpensesplitter.ui.invite.InviteRoute
import com.example.xpensesplitter.ui.settings.GroupSettingsEvent
import com.example.xpensesplitter.ui.settings.GroupSettingsRoute
import com.example.xpensesplitter.ui.invite.JoinRoute
import com.example.xpensesplitter.ui.group.GroupScreenState
import com.example.xpensesplitter.ui.group.GroupViewModel
import com.example.xpensesplitter.ui.home.HomeViewModel
import com.example.xpensesplitter.ui.profile.ProfileScreen
import com.example.xpensesplitter.ui.profile.ProfileViewModel
import com.example.xpensesplitter.ui.settle.SettleDirection
import com.example.xpensesplitter.ui.settle.SettleUpRoute
import com.example.xpensesplitter.ui.theme.Xpense
import kotlinx.coroutines.launch

/**
 * The signed-in app. One back stack per signed-in person: signing out drops it, so the next
 * person never lands on the last person's screens. One snackbar host is shared, so a message
 * raised as a screen closes (Settle up → "Sent to Kabir to confirm") shows on the screen below.
 */
@Composable
fun AppNav(uid: String, writeFailures: WriteFailures, joinCode: String?, onJoinCodeUsed: () -> Unit) {
    val backStack = rememberNavBackStack(HomeKey)
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    // A message to show after a screen closes; shown by whichever screen is now on top.
    var message by remember { mutableStateOf<UiMessage?>(null) }
    LaunchedEffect(message) {
        message?.let { m ->
            snackbar.currentSnackbarData?.dismiss()
            val show = suspend { snackbar.showSnackbar(m.text, actionLabel = m.actionLabel, duration = if (m.visibleMs != null) SnackbarDuration.Indefinite else SnackbarDuration.Short) }
            // A timed message (Undo) stays exactly as long as its action works, then closes itself.
            val result = if (m.visibleMs != null) withTimeoutOrNull(m.visibleMs) { show() } else show()
            if (result == SnackbarResult.ActionPerformed) m.onAction?.invoke()
            message = null
        }
    }

    // An invite link opened from outside (a scanned QR) goes straight to Join.
    LaunchedEffect(joinCode) {
        if (joinCode != null) {
            backStack.add(JoinKey(joinCode))
            onJoinCodeUsed()
        }
    }

    // Offline writes aren't awaited, so a write the server refuses later is reported here.
    LaunchedEffect(uid) {
        writeFailures.failures.collect { f ->
            snackbar.showSnackbar(
                resources.getString(if (f.error == DataError.PERMISSION_DENIED) R.string.write_failed_denied else R.string.write_failed_other),
            )
        }
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    val density = LocalDensity.current
    val reduced = LocalReducedMotion.current
    val transitions = remember(density, reduced) { ScreenTransitions(density, reduced) }
    CompositionLocalProvider(LocalAppSnackbar provides snackbar) {
        NavDisplay(
            backStack = backStack,
            onBack = { back() },
            transitionSpec = transitions.push(),
            popTransitionSpec = transitions.pop(),
            predictivePopTransitionSpec = transitions.predictivePop(),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<HomeKey> { HomeRoute(snackbar, backStack) }
                entry<ProfileKey> {
                    ProfileRoute(snackbar, onBack = ::back, onPrivacy = { backStack.add(PrivacyKey) }, onLicences = { backStack.add(LicencesKey) })
                }
                entry<PrivacyKey> { PrivacyPolicyScreen(onBack = ::back) }
                entry<LicencesKey> { LicencesScreen(onBack = ::back) }
                entry<GroupKey> { key -> GroupRoute(key, snackbar, backStack, onBack = ::back) }
                entry<SettleKey> { key ->
                    SettleUpRoute(
                        groupId = key.groupId,
                        otherUid = key.otherUid,
                        onBack = ::back,
                        onRecorded = { e ->
                            back()
                            val amount = Money.format(e.amountPaise)
                            val text = when (e.direction) {
                                SettleDirection.I_PAY -> resources.getString(R.string.settle_sent_to_confirm, e.otherName)
                                SettleDirection.I_RECEIVE -> resources.getString(R.string.settle_recorded_received, e.otherName, amount)
                            }
                            message = UiMessage(text)
                        },
                    )
                }
                entry<JoinKey> { key ->
                    JoinRoute(
                        initialCode = key.code,
                        onBack = ::back,
                        onJoined = { groupId ->
                            // Join is replaced by the group, so Back from the group goes Home.
                            back()
                            backStack.add(GroupKey(groupId))
                        },
                    )
                }
                entry<AddExpenseKey> { key ->
                    AddExpenseRoute(
                        groupId = key.groupId,
                        expenseId = key.expenseId,
                        onClose = ::back,
                        onSaved = { e ->
                            back()
                            message = UiMessage(
                                when (e) {
                                    is AddExpenseEvent.Saved ->
                                        resources.getString(if (e.edited) R.string.add_saved_edit else R.string.add_saved, e.title)
                                    AddExpenseEvent.Unchanged -> resources.getString(R.string.add_unchanged)
                                },
                            )
                        },
                    )
                }
                entry<ExpenseKey> { key ->
                    ExpenseDetailsRoute(
                        groupId = key.groupId,
                        expenseId = key.expenseId,
                        onBack = ::back,
                        onEdit = { backStack.add(AddExpenseKey(key.groupId, key.expenseId)) },
                        onDeleted = { title, undo ->
                            back()
                            message = UiMessage(
                                resources.getString(R.string.details_deleted, title), resources.getString(R.string.undo), undo,
                                visibleMs = ExpenseRepository.UNDO_WINDOW_MS,
                            )
                        },
                    )
                }
                entry<InviteKey> { key -> InviteRoute(key.groupId, ::back) }
                entry<GroupSettingsKey> { key ->
                    GroupSettingsRoute(
                        groupId = key.groupId,
                        onBack = ::back,
                        onEvent = { e ->
                            when (e) {
                                is GroupSettingsEvent.Renamed -> message = UiMessage(resources.getString(R.string.settings_renamed, e.name))
                                is GroupSettingsEvent.Removed -> message = UiMessage(resources.getString(R.string.settings_removed, e.name))
                                is GroupSettingsEvent.Left, is GroupSettingsEvent.Deleted -> {
                                    // The group is gone for me: go Home, not back to its screens.
                                    while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                    message = UiMessage(
                                        if (e is GroupSettingsEvent.Left) resources.getString(R.string.settings_left, e.groupName)
                                        else resources.getString(R.string.settings_deleted, (e as GroupSettingsEvent.Deleted).groupName),
                                    )
                                }
                            }
                        },
                    )
                }
            },
        )
    }
}

/** A snackbar message, optionally with one action such as Undo. */
data class UiMessage(
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val visibleMs: Long? = null,
)

@Composable
private fun HomeRoute(snackbar: SnackbarHostState, backStack: NavBackStack<NavKey>) {
    val vm = hiltViewModel<HomeViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var creating by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var personUid by rememberSaveable { mutableStateOf<String?>(null) }
    // Back from Groups or Activity goes to Home first; Back from Home leaves the app.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = tab != MainTab.HOME,
        onBackCompleted = { tab = MainTab.HOME },
    )
    MainScreen(
        state = state,
        tab = tab,
        snackbar = snackbar,
        actions = MainActions(
            onTab = { tab = it },
            onOpenGroup = { backStack.add(GroupKey(it)) },
            onNewGroup = { creating = true },
            onJoin = { backStack.add(JoinKey()) },
            onProfile = { backStack.add(ProfileKey) },
            onRetry = vm::retry,
            onOpenFeed = { f ->
                if (f.expenseId != null && f.kind != FeedKind.DELETED) backStack.add(ExpenseKey(f.groupId, f.expenseId))
                else backStack.add(GroupKey(f.groupId))
            },
            onPerson = { personUid = it.uid },
        ),
    )
    val person = (state.content as? HomeContent.Ready)?.people?.firstOrNull { it.uid == personUid }
    if (person != null) {
        PersonSheet(
            p = person,
            onDismiss = { personUid = null },
            onSettle = { groupId ->
                personUid = null
                backStack.add(SettleKey(groupId, person.uid))
            },
            onRemind = {
                sendReminder(context, Reminders.message(person.name, person, state.myUpi), resources.getString(R.string.remind_chooser))
            },
        )
    }
    if (creating) {
        NewGroupDialog(
            onDismiss = { creating = false },
            onCreate = { name ->
                vm.createGroup(name)?.let { id ->
                    creating = false
                    backStack.add(GroupKey(id))
                }
            },
        )
    }
}

@Composable
private fun NewGroupDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_group_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text(stringResource(R.string.new_group_name)) },
                placeholder = { Text(stringResource(R.string.new_group_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onCreate(name) }),
                colors = solidFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.new_group_create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun GroupRoute(key: GroupKey, snackbar: SnackbarHostState, backStack: NavBackStack<NavKey>, onBack: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val vm = hiltViewModel<GroupViewModel, GroupViewModel.Factory>(
        key = key.groupId,
        creationCallback = { it.create(key.groupId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val offline by vm.offline.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    GroupScreen(
        state = state,
        offline = offline,
        snackbar = snackbar,
        onBack = onBack,
        onAddExpense = { backStack.add(AddExpenseKey(key.groupId)) },
        onOpenExpense = { backStack.add(ExpenseKey(key.groupId, it)) },
        onSettleUp = {
            // Settle with the first person the plan pairs me with; if I'm square, say so.
            val mine = (state as? GroupScreenState.Ready)?.group?.suggestions?.firstOrNull { it.fromIsMe || it.toIsMe }
            if (mine != null) {
                backStack.add(SettleKey(key.groupId, if (mine.fromIsMe) mine.toUid else mine.fromUid))
            } else {
                scope.launch { snackbar.showSnackbar(resources.getString(R.string.settle_only_between_others)) }
            }
        },
        onPayment = { p ->
            when {
                p.fromIsMe -> backStack.add(SettleKey(key.groupId, p.toUid))
                p.toIsMe -> backStack.add(SettleKey(key.groupId, p.fromUid))
                else -> scope.launch { snackbar.showSnackbar(resources.getString(R.string.settle_only_between_others)) }
            }
        },
        onInvite = { backStack.add(InviteKey(key.groupId)) },
        onSettings = { backStack.add(GroupSettingsKey(key.groupId)) },
        onRetry = vm::retry,
        onConfirmPayment = { id ->
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            vm.confirmPayment(id)
        },
        onDeclinePayment = vm::declinePayment,
        onRemovePayment = vm::removePayment,
        startOnBalances = key.balances,
    )
}

@Composable
private fun ProfileRoute(snackbar: SnackbarHostState, onBack: () -> Unit, onPrivacy: () -> Unit, onLicences: () -> Unit) {
    val vm = hiltViewModel<ProfileViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    LaunchedEffect(vm) {
        vm.saved.collect { snackbar.showSnackbar(resources.getString(R.string.profile_saved)) }
    }
    ProfileScreen(
        state = state.copy(name = vm.nameField ?: state.name, upiId = vm.upiField ?: state.upiId),
        snackbar = snackbar,
        onBack = onBack,
        onNameChange = vm::onName,
        onUpiChange = vm::onUpi,
        onColour = vm::onColour,
        onTheme = vm::onTheme,
        onSave = vm::save,
        onSignOut = vm::signOut,
        onPrivacy = onPrivacy,
        onLicences = onLicences,
    )
}
