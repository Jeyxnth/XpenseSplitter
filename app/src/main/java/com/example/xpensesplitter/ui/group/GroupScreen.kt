package com.example.xpensesplitter.ui.group

import com.example.xpensesplitter.ui.components.rowMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.xpensesplitter.R
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.PlaqueButton
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.theme.PaintName
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.BalanceBoardContent
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.EmptyState
import com.example.xpensesplitter.ui.components.NotSyncedMark
import com.example.xpensesplitter.ui.components.OfflineBar
import com.example.xpensesplitter.ui.components.SectionHeader
import com.example.xpensesplitter.ui.components.DateHeader
import com.example.xpensesplitter.ui.components.dayLabel
import com.example.xpensesplitter.ui.components.icon
import com.example.xpensesplitter.ui.theme.Paint
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.paintNameFor
import kotlin.math.abs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import com.example.xpensesplitter.domain.model.SettlementStatus
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors

sealed interface GroupScreenState {
    data object Loading : GroupScreenState
    data object Error : GroupScreenState
    data class Ready(val group: GroupUi) : GroupScreenState
}

private enum class GroupTab { EXPENSES, BALANCES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(
    state: GroupScreenState,
    offline: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onOpenExpense: (String) -> Unit,
    onSettleUp: () -> Unit,
    onPayment: (PaymentUi) -> Unit,
    onInvite: () -> Unit,
    onSettings: () -> Unit,
    onRetry: () -> Unit,
    onConfirmPayment: (String) -> Unit = {},
    onDeclinePayment: (String) -> Unit = {},
    onRemovePayment: (String) -> Unit = {},
    startOnBalances: Boolean = false,
) {
    var declining by remember { mutableStateOf<LedgerRow.PaymentRow?>(null) }
    val group = (state as? GroupScreenState.Ready)?.group
    val paintName = paintNameFor(group?.id ?: "")
    val paint = Xpense.colors.paint(paintName)
    val bar = Xpense.colors.bar
    val listState = rememberLazyListState()
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    var tab by rememberSaveable { mutableStateOf(if (startOnBalances) GroupTab.BALANCES else GroupTab.EXPENSES) }
    var menu by remember { mutableStateOf(false) }

    StatusBarIconsFor(bar.board)
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        if (scrolled && group != null) {
                            Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        if (group != null) {
                            IconButton(onClick = onInvite) {
                                Icon(Icons.Outlined.PersonAdd, contentDescription = stringResource(R.string.group_invite))
                            }
                            Box {
                                IconButton(onClick = { menu = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.group_more))
                                }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text(stringResource(R.string.group_invite)) }, onClick = { menu = false; onInvite() })
                                    DropdownMenuItem(text = { Text(stringResource(R.string.group_settings)) }, onClick = { menu = false; onSettings() })
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = bar.board,
                        titleContentColor = bar.ink,
                        navigationIconContentColor = bar.ink,
                        actionIconContentColor = bar.ink,
                    ),
                )
                OfflineBar(offline)
            }
        },
        floatingActionButton = {
            if (group != null) {
                PlaqueButton(
                    text = stringResource(R.string.group_add_expense),
                    icon = Icons.Outlined.Add,
                    paint = null,
                    onClick = onAddExpense,
                )
            }
        },
    ) { padding ->
        when (state) {
            GroupScreenState.Loading -> Box(Modifier.fillMaxSize().padding(padding))
            GroupScreenState.Error -> EmptyState(
                title = stringResource(R.string.group_load_error),
                body = stringResource(R.string.home_error_body),
                primaryLabel = stringResource(R.string.try_again),
                onPrimary = onRetry,
                modifier = Modifier.padding(padding),
            )
            is GroupScreenState.Ready -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
            ) {
                item(key = "board") { GroupBoard(state.group, paint, onSettleUp) }
                stickyHeader(key = "tabs") {
                    PrimaryTabRow(
                        selectedTabIndex = tab.ordinal,
                        containerColor = MaterialTheme.colorScheme.background,
                    ) {
                        Tab(selected = tab == GroupTab.EXPENSES, onClick = { tab = GroupTab.EXPENSES }, text = { Text(stringResource(R.string.group_tab_expenses)) })
                        Tab(selected = tab == GroupTab.BALANCES, onClick = { tab = GroupTab.BALANCES }, text = { Text(stringResource(R.string.group_tab_balances)) })
                    }
                }
                when (tab) {
                    GroupTab.EXPENSES -> expensesTab(
                        state.group, onAddExpense, onInvite, onOpenExpense,
                        onConfirmPayment = onConfirmPayment,
                        onDeclinePayment = { declining = it },
                        onRemovePayment = onRemovePayment,
                    )
                    GroupTab.BALANCES -> balancesTab(state.group, onPayment)
                }
            }
        }
    }
    declining?.let { row ->
        DeclineDialog(
            row,
            onDecline = { onDeclinePayment(row.id); declining = null },
            onDismiss = { declining = null },
        )
    }
}

@Composable
private fun DeclineDialog(row: LedgerRow.PaymentRow, onDecline: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.decline_title)) },
        text = { Text(stringResource(R.string.decline_body, row.fromRealName, Money.format(row.amountPaise))) },
        confirmButton = { TextButton(onClick = onDecline) { Text(stringResource(R.string.decline_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settle_cancel)) } },
    )
}

@Composable
private fun GroupBoard(group: GroupUi, paint: Paint, onSettleUp: () -> Unit) {
    val people = pluralStringResource(R.plurals.people_count, group.memberCount, group.memberCount)
    Board(paint) {
        BalanceBoardContent(
            balancePaise = group.myBalancePaise,
            context = people,
            paint = paint,
            title = group.name,
        )
        val line = counterpartyLine(group)
        if (line != null) {
            Spacer(Modifier.size(8.dp))
            Text(line, style = MaterialTheme.typography.bodyMedium, color = paint.ink.copy(alpha = 0.85f))
        }
        if (group.anyoneUnsettled) {
            Spacer(Modifier.size(16.dp))
            Button(
                onClick = onSettleUp,
                colors = ButtonDefaults.buttonColors(containerColor = paint.ink, contentColor = paint.board),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.group_settle_up))
            }
        }
    }
}

@Composable
private fun counterpartyLine(group: GroupUi): String? = when (val c = group.counterparty) {
    Counterparty.None -> if (group.anyoneUnsettled) stringResource(R.string.group_others_settle) else null
    is Counterparty.Pay -> when (c.people.size) {
        0 -> null
        1 -> stringResource(R.string.group_pay_one, c.people[0].name, Money.format(c.people[0].amountPaise))
        2 -> stringResource(
            R.string.group_pay_two,
            c.people[0].name, Money.format(c.people[0].amountPaise),
            c.people[1].name, Money.format(c.people[1].amountPaise),
        )
        else -> pluralStringResource(R.plurals.group_pay_many, c.people.size - 1, c.people[0].name, Money.format(c.people[0].amountPaise), c.people.size - 1)
    }
    is Counterparty.Get -> when (c.people.size) {
        0 -> null
        1 -> stringResource(R.string.group_get_one, c.people[0].name, Money.format(c.people[0].amountPaise))
        2 -> stringResource(R.string.group_get_two, c.people[0].name, c.people[1].name)
        else -> pluralStringResource(R.plurals.group_get_many, c.people.size - 1, c.people[0].name, c.people.size - 1)
    }
}

private fun LazyListScope.expensesTab(
    group: GroupUi,
    onAddExpense: () -> Unit,
    onInvite: () -> Unit,
    onOpenExpense: (String) -> Unit,
    onConfirmPayment: (String) -> Unit,
    onDeclinePayment: (LedgerRow.PaymentRow) -> Unit,
    onRemovePayment: (String) -> Unit,
) {
    if (group.toConfirm.isNotEmpty()) {
        item(key = "confirm-h") { SectionHeader(stringResource(R.string.group_to_confirm_header)) }
        items(group.toConfirm, key = { "c-${it.id}" }) { row ->
            Box(Modifier.rowMotion(this)) {
                ConfirmPaymentItem(row, onConfirm = { onConfirmPayment(row.id) }, onDecline = { onDeclinePayment(row) })
            }
        }
    }
    if (group.days.isEmpty()) {
        item(key = "empty") {
            if (group.isJustMe) {
                EmptyState(
                    title = stringResource(R.string.group_just_you_title),
                    body = stringResource(R.string.group_just_you_body),
                    primaryLabel = stringResource(R.string.group_invite),
                    onPrimary = onInvite,
                    secondaryLabel = stringResource(R.string.group_add_anyway),
                    onSecondary = onAddExpense,
                )
            } else {
                EmptyState(
                    title = stringResource(R.string.group_empty_title),
                    body = stringResource(R.string.group_empty_body),
                )
            }
        }
        return
    }
    group.days.forEach { day ->
        item(key = "d-${day.date}") { DateHeader(dayLabel(day.date)) }
        items(day.rows, key = { it.id }) { row ->
            Box(Modifier.rowMotion(this)) {
                when (row) {
                    is LedgerRow.ExpenseRow -> ExpenseRowItem(row, onClick = { onOpenExpense(row.id) })
                    is LedgerRow.PaymentRow -> PaymentRowItem(row, onRemove = { onRemovePayment(row.id) })
                    is LedgerRow.DeletedRow -> DeletedRowItem(row)
                }
            }
        }
    }
}

@Composable
private fun RowShell(
    spoken: String,
    onClick: (() -> Unit)?,
    leading: @Composable () -> Unit,
    middle: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val large = LocalDensity.current.fontScale >= 1.5f
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = if (large) Alignment.Top else Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(16.dp))
        if (large) {
            Column(Modifier.weight(1f)) {
                middle()
                trailing()
            }
        } else {
            Column(Modifier.weight(1f)) { middle() }
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
private fun ExpenseRowItem(row: LedgerRow.ExpenseRow, onClick: () -> Unit) {
    val payer = when (row.payerNames.size) {
        1 -> row.payerNames[0]
        2 -> "${row.payerNames[0]} & ${row.payerNames[1]}"
        else -> pluralStringResource(R.plurals.people_count, row.payerNames.size, row.payerNames.size)
    }
    val paidLine = stringResource(R.string.group_paid, payer, Money.format(row.amountPaise))
    val effect = row.myEffectPaise
    val (effectText, effectColor) = when {
        effect == null -> stringResource(R.string.row_not_involved) to MaterialTheme.colorScheme.onSurfaceVariant
        effect > 0 -> stringResource(R.string.row_lent, Money.format(effect)) to Xpense.colors.owed
        effect < 0 -> stringResource(R.string.row_borrowed, Money.format(-effect)) to Xpense.colors.owing
        else -> stringResource(R.string.row_settled) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val large = LocalDensity.current.fontScale >= 1.5f
    RowShell(
        spoken = "${row.title}. $paidLine. $effectText" +
            (if (row.edited) ". " + stringResource(R.string.expense_edited) else "") +
            (if (row.repeating) ". " + stringResource(R.string.repeat_tag) else "") +
            if (row.pending) ". " + stringResource(R.string.not_synced) else "",
        onClick = onClick,
        leading = { Icon(row.category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        middle = {
            Text(row.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    paidLine,
                    if (row.repeating) stringResource(R.string.repeat_tag) else null,
                    if (row.edited) stringResource(R.string.expense_edited) else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailing = {
            Column(horizontalAlignment = if (large) Alignment.Start else Alignment.End) {
                Text(effectText, style = Xpense.type.amountRow, color = effectColor, textAlign = if (large) TextAlign.Start else TextAlign.End)
                if (row.pending) NotSyncedMark()
            }
        },
    )
}

@Composable
private fun PaymentRowItem(row: LedgerRow.PaymentRow, onRemove: () -> Unit) {
    val title = stringResource(R.string.group_settlement, row.fromName, row.toName)
    val statusLine = when (row.status) {
        SettlementStatus.PENDING -> stringResource(R.string.payment_waiting, row.toRealName)
        SettlementStatus.DECLINED -> stringResource(R.string.payment_declined, row.toRealName)
        SettlementStatus.CONFIRMED -> null
    }
    val action = when {
        !row.fromIsMe -> null
        row.status == SettlementStatus.PENDING -> stringResource(R.string.payment_cancel)
        row.status == SettlementStatus.DECLINED -> stringResource(R.string.payment_remove)
        else -> null
    }
    // Not yet counted: the amount reads quieter and struck through when declined.
    val amountColor = if (row.status == SettlementStatus.CONFIRMED) MaterialTheme.colorScheme.onSurfaceVariant
    else MaterialTheme.colorScheme.outline
    RowShell(
        spoken = "$title ${Money.format(row.amountPaise)}" + (statusLine?.let { ". $it" } ?: "") +
            if (row.pending) ". " + stringResource(R.string.not_synced) else "",
        onClick = null,
        leading = { Icon(Icons.Outlined.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        middle = {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (statusLine != null) {
                Text(statusLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (action != null) {
                TextButton(onClick = onRemove, contentPadding = PaddingValues(horizontal = 0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(action)
                }
            }
        },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Money.format(row.amountPaise),
                    style = Xpense.type.amountRow.copy(
                        textDecoration = if (row.status == SettlementStatus.DECLINED) TextDecoration.LineThrough else null,
                    ),
                    color = amountColor,
                )
                if (row.pending) NotSyncedMark()
            }
        },
    )
}

/** Someone says they paid me: two plain answers, both easy to reach with a thumb. */
@Composable
private fun ConfirmPaymentItem(row: LedgerRow.PaymentRow, onConfirm: () -> Unit, onDecline: () -> Unit) {
    val title = stringResource(R.string.payment_says_paid, row.fromRealName)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(
            Modifier.semantics(mergeDescendants = true) { },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(Money.format(row.amountPaise), style = Xpense.type.amountRow)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onDecline,
                colors = solidOutlinedButtonColors(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.payment_didnt_get), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Button(onClick = onConfirm, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.payment_got_it))
            }
        }
    }
}

@Composable
private fun DeletedRowItem(row: LedgerRow.DeletedRow) {
    val title = stringResource(R.string.deleted_row, row.byName, row.title)
    val amount = Money.format(row.amountPaise)
    RowShell(
        spoken = "$title. $amount",
        onClick = null,
        leading = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
        middle = {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        trailing = {
            Text(
                amount,
                style = Xpense.type.amountRow.copy(textDecoration = TextDecoration.LineThrough),
                color = MaterialTheme.colorScheme.outline,
            )
        },
    )
}

private fun LazyListScope.balancesTab(group: GroupUi, onPayment: (PaymentUi) -> Unit) {
    if (group.suggestions.isNotEmpty()) {
        item(key = "sugg-h") { SectionHeader(stringResource(R.string.group_suggested)) }
        items(group.suggestions, key = { "s-${it.fromUid}-${it.toUid}" }) { p -> PaymentLineItem(p, onClick = { onPayment(p) }) }
    } else {
        item(key = "settled") {
            Text(
                stringResource(R.string.group_all_settled),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    item(key = "mem-h") { SectionHeader(stringResource(R.string.group_members_balances)) }
    items(group.members, key = { "m-${it.uid}" }) { m ->
        MemberBalanceRow(m)
        HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** One strict line per payment: from → to, amount at the end. "Yours" uses the primary ink. */
@Composable
private fun PaymentLineItem(p: PaymentUi, onClick: () -> Unit) {
    val mine = p.fromIsMe || p.toIsMe
    val amount = Money.format(p.amountPaise)
    val spoken = stringResource(R.string.cd_payment_line, p.fromName, p.toName, amount)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            val nameColor = MaterialTheme.colorScheme.onSurface
            val mineColor = MaterialTheme.colorScheme.primary
            Text(
                p.fromName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (p.fromIsMe) FontWeight.Medium else FontWeight.Normal),
                color = if (p.fromIsMe) mineColor else nameColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                modifier = Modifier.padding(horizontal = 8.dp).size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                p.toName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (p.toIsMe) FontWeight.Medium else FontWeight.Normal),
                color = if (p.toIsMe) mineColor else nameColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            amount,
            style = Xpense.type.amountRow,
            color = if (mine) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (mine) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraSmall).padding(horizontal = 6.dp) else Modifier,
        )
    }
}

@Composable
private fun MemberBalanceRow(m: MemberBalanceUi) {
    val amount = Money.format(abs(m.balancePaise))
    val (text, color) = when {
        m.balancePaise > 0 -> stringResource(if (m.isMe) R.string.member_you_get_back else R.string.member_gets_back, amount) to Xpense.colors.owed
        m.balancePaise < 0 -> stringResource(if (m.isMe) R.string.member_you_owe else R.string.member_owes, amount) to Xpense.colors.owing
        else -> stringResource(R.string.member_settled) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val name = if (m.hasLeft) stringResource(R.string.member_left, m.name) else m.name
    val avatarName = m.realName
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$name, $text" }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PaintedAvatar(m.avatar, avatarName, 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (m.isMe) FontWeight.Medium else FontWeight.Normal),
            color = if (m.hasLeft) MaterialTheme.colorScheme.onSurfaceVariant else LocalContentColor.current,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(text, style = Xpense.type.amountRow, color = color, textAlign = TextAlign.End)
    }
}
