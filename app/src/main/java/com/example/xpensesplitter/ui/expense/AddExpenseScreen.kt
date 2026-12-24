package com.example.xpensesplitter.ui.expense

import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.example.xpensesplitter.ui.components.LocalAppSnackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.dayLabel
import com.example.xpensesplitter.ui.components.icon
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.ui.theme.Xpense
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun AddExpenseRoute(groupId: String, expenseId: String?, onClose: () -> Unit, onSaved: (AddExpenseEvent) -> Unit) {
    val vm = hiltViewModel<AddExpenseViewModel, AddExpenseViewModel.Factory>(
        creationCallback = { it.create(groupId, expenseId) },
    )
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(vm) {
        vm.events.collect {
            if (it is AddExpenseEvent.Saved) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onSaved(it)
        }
    }
    AddExpenseScreen(vm, onClose)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExpenseScreen(vm: AddExpenseViewModel, onClose: () -> Unit) {
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    val close = { if (vm.hasChanges) askDiscard = true else onClose() }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = vm.hasChanges,
        onBackCompleted = { askDiscard = true },
    )
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(if (vm.isEdit) R.string.add_discard_edit_title else R.string.add_discard_title)) },
            confirmButton = {
                TextButton(onClick = { askDiscard = false; onClose() }) { Text(stringResource(R.string.add_discard)) }
            },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.add_keep_editing)) } },
        )
    }
    val bar = Xpense.colors.bar
    StatusBarIconsFor(bar.board)
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(LocalAppSnackbar.current) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (vm.isEdit) R.string.add_title_edit else R.string.add_title_new)) },
                navigationIcon = {
                    IconButton(onClick = close) { Icon(Icons.Outlined.Close, stringResource(R.string.add_close)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bar.board,
                    titleContentColor = bar.ink,
                    navigationIconContentColor = bar.ink,
                ),
            )
        },
    ) { padding ->
        if (vm.loading) return@Scaffold
        if (vm.unavailable) {
            Text(
                stringResource(R.string.add_unavailable),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(padding).padding(24.dp),
            )
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(16.dp))
                AmountAndTitle(vm)
                Spacer(Modifier.height(16.dp))
                CategoryRow(vm.form.category, vm::onCategory)
                Spacer(Modifier.height(8.dp))
                DateChip(vm.form.date, vm::onDate)
                Section(R.string.add_paid_by)
                PaidBy(vm)
                Section(R.string.add_split)
                Split(vm)
                Section(R.string.add_note_header)
                OutlinedTextField(
                    value = vm.form.note,
                    onValueChange = vm::onNote,
                    label = { Text(stringResource(R.string.add_note)) },
                    colors = solidFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
            }
            Column(Modifier.padding(16.dp).navigationBarsPadding()) {
                vm.problem?.let {
                    Text(
                        problemText(it),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                val haptics = LocalHapticFeedback.current
                Button(onClick = {
                    vm.save()
                    if (vm.problem != null) haptics.performHapticFeedback(HapticFeedbackType.Reject)
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(if (vm.isEdit) R.string.add_save_changes else R.string.add_save))
                }
            }
        }
    }
}

@Composable
private fun Section(title: Int) {
    Spacer(Modifier.height(24.dp))
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun AmountAndTitle(vm: AddExpenseViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!vm.isEdit) focus.requestFocus() }
    OutlinedTextField(
        value = vm.form.amountText,
        onValueChange = vm::onAmount,
        label = { Text(stringResource(R.string.add_amount)) },
        prefix = { Text("₹ ", style = Xpense.type.amountEntry) },
        textStyle = Xpense.type.amountEntry,
        singleLine = true,
        isError = vm.problem == FormProblem.AMOUNT_MISSING || vm.problem == FormProblem.AMOUNT_TOO_LARGE,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = solidFieldColors(),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = vm.form.title,
        onValueChange = vm::onTitle,
        label = { Text(stringResource(R.string.add_what)) },
        placeholder = { Text(stringResource(R.string.add_what_hint)) },
        singleLine = true,
        isError = vm.problem == FormProblem.TITLE_MISSING,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = solidFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CategoryRow(selected: Category, onSelect: (Category) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.forEach { c ->
            FilterChip(
                selected = c == selected,
                onClick = { onSelect(c) },
                label = { Text(categoryLabel(c)) },
                leadingIcon = { Icon(c.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateChip(date: LocalDate, onDate: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    AssistChip(
        onClick = { open = true },
        label = { Text(stringResource(R.string.add_date, dayLabel(date))) },
        leadingIcon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.heightIn(min = 48.dp),
    )
    if (open) {
        val today = LocalDate.now()
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                // No expenses from the future.
                override fun isSelectableDate(utcTimeMillis: Long) =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(picker) }
    }
}

@Composable
private fun PaidBy(vm: AddExpenseViewModel) {
    val f = vm.form
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.people.forEach { p ->
            FilterChip(
                selected = f.payerAmounts == null && f.singlePayer == p.uid,
                onClick = { vm.onSinglePayer(p.uid) },
                label = { Text(if (p.isMe) stringResource(R.string.you) else p.name) },
                leadingIcon = { PaintedAvatar(p.avatar, p.name, 24.dp) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
        if (vm.people.size > 1) {
            FilterChip(
                selected = f.payerAmounts != null,
                onClick = vm::onSeveralPayers,
                label = { Text(stringResource(R.string.add_several_paid)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
    f.payerAmounts?.let { amounts ->
        Spacer(Modifier.height(8.dp))
        vm.people.forEach { p ->
            PersonValueRow(p, amounts[p.uid].orEmpty(), suffix = null, prefix = "₹", onChange = { vm.onPayerAmount(p.uid, it) })
        }
        val total = Money.parse(f.amountText) ?: 0
        val paid = amounts.values.sumOf { Money.parse(it.ifBlank { "0" }) ?: 0 }
        if (total > 0 && paid != total) {
            StatusLine(
                if (paid < total) stringResource(R.string.add_payers_left, Money.format(total - paid))
                else stringResource(R.string.add_payers_over, Money.format(paid - total)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Split(vm: AddExpenseViewModel) {
    val f = vm.form
    val types = listOf(SplitType.EQUAL, SplitType.EXACT, SplitType.PERCENT, SplitType.SHARES)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        types.forEachIndexed { i, t ->
            SegmentedButton(
                selected = f.splitType == t,
                onClick = { vm.onSplitType(t) },
                shape = SegmentedButtonDefaults.itemShape(i, types.size),
                label = { Text(splitLabel(t), maxLines = 1) },
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    // Exactly what will be saved, leftover paise included.
    val preview = vm.preview
    vm.people.forEach { p ->
        when (f.splitType) {
            SplitType.EQUAL -> Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(value = p.uid in f.included, role = Role.Checkbox, onValueChange = { vm.onToggle(p.uid) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = p.uid in f.included, onCheckedChange = null)
                Spacer(Modifier.width(12.dp))
                PaintedAvatar(p.avatar, p.name, 32.dp)
                Spacer(Modifier.width(12.dp))
                Text(if (p.isMe) stringResource(R.string.you) else p.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                preview?.get(p.uid)?.let { share ->
                    Text(Money.format(share), style = Xpense.type.amountRow, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SplitType.EXACT -> PersonValueRow(p, f.values[p.uid].orEmpty(), suffix = null, prefix = "₹") { vm.onValue(p.uid, it) }
            SplitType.PERCENT -> PersonValueRow(p, f.values[p.uid].orEmpty(), suffix = "%", prefix = null, comesTo = preview?.let { it[p.uid] ?: 0L }) { vm.onValue(p.uid, it) }
            SplitType.SHARES -> PersonValueRow(p, f.values[p.uid].orEmpty(), suffix = stringResource(R.string.add_shares_unit), prefix = null, number = true, comesTo = preview?.let { it[p.uid] ?: 0L }) { vm.onValue(p.uid, it) }
        }
    }
    when (val s = vm.status) {
        is SplitStatus.RupeesLeft -> StatusLine(
            if (s.paise > 0) stringResource(R.string.add_left, Money.format(s.paise)) else stringResource(R.string.add_over, Money.format(-s.paise)),
        )
        is SplitStatus.PercentLeft -> StatusLine(
            if (s.basisPoints > 0) stringResource(R.string.add_percent_left, Money.formatPercent(s.basisPoints))
            else stringResource(R.string.add_percent_over, Money.formatPercent(-s.basisPoints)),
        )
        SplitStatus.Invalid -> StatusLine(stringResource(R.string.add_value_invalid))
        else -> Unit
    }
}

@Composable
private fun PersonValueRow(
    p: FormPerson,
    value: String,
    suffix: String?,
    prefix: String?,
    number: Boolean = false,
    comesTo: Long? = null,
    onChange: (String) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        PaintedAvatar(p.avatar, p.name, 32.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (p.isMe) stringResource(R.string.you) else p.name, style = MaterialTheme.typography.bodyLarge)
            // For % and shares, the rupees this works out to.
            comesTo?.let {
                Text(Money.format(it), style = Xpense.type.amountRow, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = { t -> onChange(t.filter { it.isDigit() || (!number && (it == '.' || it == ',')) }) },
            prefix = prefix?.let { { Text(it) } },
            suffix = suffix?.let { { Text(it) } },
            singleLine = true,
            placeholder = { Text("0") },
            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Decimal),
            colors = solidFieldColors(),
            modifier = Modifier.width(140.dp),
        )
    }
}

@Composable
private fun StatusLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun problemText(p: FormProblem) = stringResource(
    when (p) {
        FormProblem.AMOUNT_MISSING -> R.string.add_err_amount
        FormProblem.AMOUNT_TOO_LARGE -> R.string.add_err_too_large
        FormProblem.TITLE_MISSING -> R.string.add_err_title
        FormProblem.NOBODY_SHARES -> R.string.add_err_nobody
        FormProblem.SPLIT_OFF -> R.string.add_err_split
        FormProblem.PAYERS_OFF -> R.string.add_err_payers
        FormProblem.VALUE_INVALID -> R.string.add_value_invalid
    },
)

@Composable
fun splitLabel(t: SplitType) = stringResource(
    when (t) {
        SplitType.EQUAL -> R.string.split_equal
        SplitType.EXACT -> R.string.split_exact
        SplitType.PERCENT -> R.string.split_percent
        SplitType.SHARES -> R.string.split_shares
    },
)

@Composable
fun categoryLabel(c: Category) = stringResource(
    when (c) {
        Category.GENERAL -> R.string.cat_general
        Category.FOOD -> R.string.cat_food
        Category.GROCERIES -> R.string.cat_groceries
        Category.TRAVEL -> R.string.cat_travel
        Category.STAY -> R.string.cat_stay
        Category.RENT -> R.string.cat_rent
        Category.UTILITIES -> R.string.cat_utilities
        Category.FUN -> R.string.cat_fun
        Category.SHOPPING -> R.string.cat_shopping
        Category.OTHER -> R.string.cat_other
    },
)
