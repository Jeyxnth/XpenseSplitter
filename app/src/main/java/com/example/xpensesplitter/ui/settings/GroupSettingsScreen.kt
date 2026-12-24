package com.example.xpensesplitter.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.ui.text.style.TextOverflow
import com.example.xpensesplitter.domain.Repeat
import com.example.xpensesplitter.ui.components.IconDisc
import com.example.xpensesplitter.ui.components.dayLabel
import com.example.xpensesplitter.ui.theme.paintNameFor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.ui.components.LocalAppSnackbar
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors
import com.example.xpensesplitter.ui.invite.BlackBar
import com.example.xpensesplitter.ui.theme.Xpense

@Composable
fun GroupSettingsRoute(groupId: String, onBack: () -> Unit, onEvent: (GroupSettingsEvent) -> Unit) {
    val vm = hiltViewModel<GroupSettingsViewModel, GroupSettingsViewModel.Factory>(
        key = "settings-$groupId",
        creationCallback = { it.create(groupId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val recurring by vm.recurring.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.events.collect(onEvent) }
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        topBar = { BlackBar(R.string.settings_title, onBack) },
        snackbarHost = { SnackbarHost(LocalAppSnackbar.current) },
    ) { padding ->
        when (val s = state) {
            GroupSettingsState.Loading -> Unit
            GroupSettingsState.Gone -> Text(
                stringResource(R.string.settings_gone),
                Modifier.padding(padding).padding(24.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            is GroupSettingsState.Ready -> GroupSettingsContent(s.ui, recurring, vm, online, Modifier.padding(padding))
        }
    }
}

@Composable
private fun GroupSettingsContent(ui: GroupSettingsUi, recurring: List<RecurringLine>, vm: GroupSettingsViewModel, online: Boolean, modifier: Modifier) {
    var confirm by rememberSaveable { mutableStateOf<String?>(null) } // "leave", "delete", "stop:<id>" or a uid to remove
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        // ---- Name
        SectionTitle(R.string.settings_name)
        OutlinedTextField(
            value = vm.nameField ?: ui.name,
            onValueChange = vm::onName,
            singleLine = true,
            label = { Text(stringResource(R.string.settings_name_label)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.saveName() }),
            colors = solidFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        if (vm.canSaveName(ui.name)) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = vm::saveName, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.settings_save_name))
            }
        }

        // ---- Members
        Spacer(Modifier.height(28.dp))
        SectionTitle(R.string.settings_members)
        ui.members.forEach { m ->
            MemberLine(m, onRemove = { confirm = m.uid })
        }
        if (ui.someoneUnsettled) {
            Text(
                stringResource(R.string.settings_remove_needs_settled),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        // ---- Repeating expenses
        if (recurring.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            SectionTitle(R.string.settings_repeating)
            recurring.forEach { r -> RecurringRow(r, onStop = { confirm = "stop:" + r.id }) }
        }

        // ---- Leave or delete
        Spacer(Modifier.height(28.dp))
        HorizontalDivider()
        Spacer(Modifier.height(20.dp))
        if (ui.isCreator) {
            if (ui.deleting) {
                Text(
                    stringResource(R.string.settings_delete_unfinished),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            Text(
                stringResource(R.string.settings_creator_cant_leave),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { confirm = "delete" },
                enabled = !vm.deleting && online,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                if (vm.deleting) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.settings_deleting))
                } else {
                    Text(stringResource(if (ui.deleting) R.string.settings_delete_finish else R.string.settings_delete))
                }
            }
            val problem = when {
                !online -> stringResource(R.string.settings_delete_needs_connection)
                vm.deleteProblem == DeleteProblem.OFFLINE -> stringResource(R.string.settings_delete_offline)
                vm.deleteProblem == DeleteProblem.OTHER -> stringResource(R.string.settings_delete_failed)
                else -> null
            }
            problem?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else {
            OutlinedButton(
                onClick = { confirm = "leave" },
                enabled = ui.canLeave,
                colors = solidOutlinedButtonColors(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(stringResource(R.string.settings_leave)) }
            if (!ui.canLeave) {
                val amount = Money.format(ui.myBalancePaise, absolute = true)
                Text(
                    stringResource(
                        if (ui.myBalancePaise < 0) R.string.settings_leave_owe else R.string.settings_leave_owed,
                        amount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    when (val c = confirm) {
        null -> Unit
        "leave" -> ConfirmDialog(
            title = stringResource(R.string.settings_leave_title, ui.name),
            body = stringResource(R.string.settings_leave_body),
            action = stringResource(R.string.settings_leave),
            onConfirm = { confirm = null; vm.leave() },
            onDismiss = { confirm = null },
        )
        "delete" -> ConfirmDialog(
            title = stringResource(R.string.settings_delete_title, ui.name),
            body = pluralStringResource(R.plurals.settings_delete_body, ui.members.size, ui.members.size),
            action = stringResource(R.string.settings_delete_confirm),
            destructive = true,
            onConfirm = { confirm = null; vm.delete() },
            onDismiss = { confirm = null },
        )
        else -> if (c.startsWith("stop:")) {
            recurring.firstOrNull { it.id == c.removePrefix("stop:") }?.let { r ->
                ConfirmDialog(
                    title = stringResource(R.string.settings_stop_title, r.title),
                    body = stringResource(R.string.settings_stop_body),
                    action = stringResource(R.string.settings_repeating_stop),
                    onConfirm = { confirm = null; vm.stopRecurring(r.id) },
                    onDismiss = { confirm = null },
                )
            } ?: run { confirm = null }
        } else ui.members.firstOrNull { it.uid == c }?.let { m ->
            ConfirmDialog(
                title = stringResource(R.string.settings_remove_title, m.name),
                body = stringResource(R.string.settings_remove_body, m.name),
                action = stringResource(R.string.settings_remove),
                onConfirm = { confirm = null; vm.remove(m.uid) },
                onDismiss = { confirm = null },
            )
        } ?: run { confirm = null }
    }
}

@Composable
private fun SectionTitle(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun MemberLine(m: SettingsMember, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaintedAvatar(m.avatar, m.name, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(
                if (m.isMe) stringResource(R.string.settings_member_you, m.name) else m.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            val amount = Money.format(m.balancePaise, absolute = true)
            val (line, color) = when {
                m.balancePaise > 0 -> stringResource(if (m.isMe) R.string.settings_you_get_back else R.string.member_gets_back, amount) to Xpense.colors.owed
                m.balancePaise < 0 -> stringResource(if (m.isMe) R.string.settings_you_owe else R.string.member_owes, amount) to Xpense.colors.owing
                else -> stringResource(R.string.member_settled) to MaterialTheme.colorScheme.onSurfaceVariant
            }
            val role = if (m.isCreator) stringResource(R.string.settings_made_group) + " · " else ""
            Text(role + line, style = MaterialTheme.typography.bodyMedium, color = color)
        }
        if (m.canRemove) {
            TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.settings_remove))
            }
        }
    }
}

@Composable
private fun RecurringRow(r: RecurringLine, onStop: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconDisc(Icons.Outlined.Repeat, Xpense.colors.paint(paintNameFor(r.id)), size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(r.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (r.paused) stringResource(R.string.settings_repeating_paused)
                else stringResource(
                    R.string.settings_repeating_line,
                    Money.format(r.amountPaise),
                    stringResource(if (r.repeat == Repeat.WEEKLY) R.string.repeat_tag_weekly else R.string.repeat_tag_monthly),
                    dayLabel(r.nextDate),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.settings_repeating_stop))
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    action: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(action, color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
