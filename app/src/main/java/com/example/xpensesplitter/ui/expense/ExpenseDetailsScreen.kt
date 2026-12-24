package com.example.xpensesplitter.ui.expense

import com.example.xpensesplitter.ui.components.LocalAppSnackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.ExpenseChange
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.NotSyncedMark
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.ShadedText
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.dayLabel
import com.example.xpensesplitter.ui.components.icon
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.paintNameFor
import java.time.ZoneId
import kotlin.math.abs

@Composable
fun ExpenseDetailsRoute(
    groupId: String,
    expenseId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: (title: String, undo: () -> Unit) -> Unit,
) {
    val vm = hiltViewModel<ExpenseDetailsViewModel, ExpenseDetailsViewModel.Factory>(
        creationCallback = { it.create(groupId, expenseId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    ExpenseDetailsScreen(
        groupId = groupId,
        state = state,
        onBack = onBack,
        onEdit = onEdit,
        onDelete = {
            val title = (state as? ExpenseDetailsState.Ready)?.ui?.title.orEmpty()
            vm.delete()
            onDeleted(title, vm::undoDelete)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailsScreen(
    groupId: String,
    state: ExpenseDetailsState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bar = Xpense.colors.bar
    val paint = Xpense.colors.paint(paintNameFor(groupId))
    val ui = (state as? ExpenseDetailsState.Ready)?.ui
    StatusBarIconsFor(bar.board)
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(LocalAppSnackbar.current) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    if (ui?.canEdit == true) {
                        IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.details_edit)) }
                        IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.details_delete)) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bar.board,
                    navigationIconContentColor = bar.ink,
                    actionIconContentColor = bar.ink,
                ),
            )
        },
    ) { padding ->
        when (state) {
            ExpenseDetailsState.Loading -> Unit
            is ExpenseDetailsState.Gone -> Text(
                if (state.deletedBy != null) stringResource(R.string.details_gone_by, state.deletedBy) else stringResource(R.string.details_gone),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(padding).padding(24.dp),
            )
            is ExpenseDetailsState.Ready -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
            ) {
                val d = state.ui
                Board(paint) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(d.category.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${categoryLabel(d.category)} · ${dayLabel(d.date)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    ShadedText(d.title, Xpense.type.boardTitle, paint, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(12.dp))
                    ShadedText(Money.format(d.amountPaise), Xpense.type.boardFigure, paint)
                    Spacer(Modifier.height(12.dp))
                    Text(myPart(d), style = MaterialTheme.typography.bodyLarge)
                    if (d.pendingSync) {
                        Spacer(Modifier.height(8.dp))
                        NotSyncedMark()
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Header(R.string.details_paid_by)
                    d.payers.forEach { PersonLine(it) }
                    Header(R.string.details_split)
                    d.shares.forEach { PersonLine(it) }
                    d.note?.let {
                        Header(R.string.details_note)
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                    Header(R.string.details_history)
                    d.history.forEach { HistoryItem(it, d) }
                    Text(
                        stringResource(R.string.details_added_by, d.addedBy, d.addedAt?.let { dayLabel(it.atZone(ZoneId.systemDefault()).toLocalDate()) } ?: dayLabel(d.date)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun myPart(d: ExpenseDetailsUi): String {
    val amount = Money.format(abs(d.myNetPaise))
    return when {
        !d.involvesMe -> stringResource(R.string.details_not_involved)
        d.myNetPaise > 0 -> stringResource(R.string.details_you_lent, amount)
        d.myNetPaise < 0 -> stringResource(R.string.details_you_owe, amount)
        else -> stringResource(R.string.details_even)
    }
}

@Composable
private fun Header(title: Int) {
    Spacer(Modifier.height(24.dp))
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun PersonLine(p: PersonAmount) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        PaintedAvatar(p.avatar, p.realName, 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(p.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(Money.format(p.paise), style = Xpense.type.amountRow)
    }
}

@Composable
private fun HistoryItem(h: HistoryEntry, d: ExpenseDetailsUi) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            stringResource(R.string.details_edited_by, h.byName, h.at?.let { dayLabel(it.atZone(ZoneId.systemDefault()).toLocalDate()) } ?: ""),
            style = MaterialTheme.typography.bodyLarge,
        )
        h.changes.forEach { c ->
            Text("· " + changeText(c, d), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (h.effectOnMe != 0L) {
            Text(
                if (h.effectOnMe > 0) stringResource(R.string.details_effect_up, Money.format(h.effectOnMe))
                else stringResource(R.string.details_effect_down, Money.format(-h.effectOnMe)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    HorizontalDivider()
}

@Composable
private fun changeText(c: ExpenseChange, d: ExpenseDetailsUi): String {
    fun people(m: Map<String, Long>) = m.entries.joinToString(", ") { "${d.names[it.key] ?: "?"} ${Money.format(it.value)}" }
    return when (c) {
        is ExpenseChange.Amount -> stringResource(R.string.change_amount, Money.format(c.from), Money.format(c.to))
        is ExpenseChange.Payers -> stringResource(R.string.change_payers, people(c.from), people(c.to))
        is ExpenseChange.Shares -> {
            val mineBefore = c.from[d.me]
            val mineAfter = c.to[d.me]
            if (mineBefore != mineAfter) {
                stringResource(R.string.change_shares_mine, Money.format(mineBefore ?: 0), Money.format(mineAfter ?: 0))
            } else {
                stringResource(R.string.change_shares)
            }
        }
        is ExpenseChange.Title -> stringResource(R.string.change_title, c.from)
        is ExpenseChange.Date -> stringResource(R.string.change_date, dayLabel(c.from), dayLabel(c.to))
        is ExpenseChange.Category -> stringResource(
            R.string.change_category,
            categoryLabel(Category.fromKey(c.from)),
            categoryLabel(Category.fromKey(c.to)),
        )
        is ExpenseChange.Note -> stringResource(
            when {
                c.from == null -> R.string.change_note_added
                c.to == null -> R.string.change_note_removed
                else -> R.string.change_note
            },
        )
    }
}
