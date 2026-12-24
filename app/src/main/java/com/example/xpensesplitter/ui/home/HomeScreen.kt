package com.example.xpensesplitter.ui.home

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.AvatarColour
import com.example.xpensesplitter.domain.model.AvatarMotif
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.PlaqueButton
import com.example.xpensesplitter.ui.components.Wordmark
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.theme.PaintName
import com.example.xpensesplitter.ui.theme.barPaintFor
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.BalanceBoardContent
import com.example.xpensesplitter.ui.components.BalanceWords
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.EmptyState
import com.example.xpensesplitter.ui.components.NotSyncedMark
import com.example.xpensesplitter.ui.components.OfflineBar
import com.example.xpensesplitter.ui.components.PaintChip
import com.example.xpensesplitter.ui.components.SectionHeader
import com.example.xpensesplitter.ui.components.SkeletonLine
import com.example.xpensesplitter.ui.components.acrossGroups
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.paintNameFor
import kotlin.math.abs

data class GroupSummary(
    val id: String,
    val name: String,
    val memberCount: Int,
    val myBalancePaise: Long,
    val pending: Boolean,
)

sealed interface HomeContent {
    data object Loading : HomeContent
    data object Error : HomeContent
    data class Ready(val groups: List<GroupSummary>) : HomeContent
}

data class HomeUiState(
    val content: HomeContent = HomeContent.Loading,
    val overallPaise: Long = 0,
    val offline: Boolean = false,
    val userName: String = "",
    val avatar: Avatar = Avatar(AvatarColour.PEACOCK, AvatarMotif.INITIAL),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbar: SnackbarHostState,
    onOpenGroup: (String) -> Unit,
    onNewGroup: () -> Unit,
    onJoin: () -> Unit,
    onProfile: () -> Unit,
    onRetry: () -> Unit,
) {
    val paint = Xpense.colors.home
    val bar = Xpense.colors.paint(barPaintFor(PaintName.MARIGOLD))
    val listState = rememberLazyListState()
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    StatusBarIconsFor(if (scrolled) MaterialTheme.colorScheme.surfaceContainer else bar.board)
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        if (scrolled) {
                            Text(stringResource(R.string.app_name), style = Xpense.type.wordmark, maxLines = 1)
                        } else {
                            Wordmark(stringResource(R.string.app_name), bar)
                        }
                    },
                    actions = {
                        TextButton(onClick = onJoin) {
                            Text(stringResource(R.string.home_join_short), color = if (scrolled) MaterialTheme.colorScheme.primary else bar.ink)
                        }
                        val profileLabel = stringResource(R.string.home_profile)
                        IconButton(onClick = onProfile, modifier = Modifier.semantics { contentDescription = profileLabel }) {
                            PaintedAvatar(state.avatar, state.userName, 36.dp)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (scrolled) MaterialTheme.colorScheme.surfaceContainer else bar.board,
                        titleContentColor = if (scrolled) MaterialTheme.colorScheme.onSurface else bar.ink,
                        actionIconContentColor = if (scrolled) MaterialTheme.colorScheme.onSurface else bar.ink,
                    ),
                )
                OfflineBar(state.offline)
            }
        },
        floatingActionButton = {
            if (state.content is HomeContent.Ready && state.content.groups.isNotEmpty()) {
                PlaqueButton(
                    text = stringResource(R.string.home_new_group),
                    icon = Icons.Outlined.Add,
                    paint = Xpense.colors.paint(PaintName.PEACOCK),
                    onClick = onNewGroup,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
        ) {
            item(key = "board") {
                Board(paint) {
                    when (val c = state.content) {
                        is HomeContent.Ready -> BalanceBoardContent(
                            balancePaise = state.overallPaise,
                            context = if (c.groups.isEmpty()) stringResource(R.string.home_board_no_groups) else acrossGroups(c.groups.size),
                            paint = paint,
                        )
                        HomeContent.Loading -> {
                            Text(stringResource(R.string.home_loading), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.size(12.dp))
                            SkeletonLine(0.5f, color = paint.ink.copy(alpha = 0.12f), modifier = Modifier.heightIn(min = 48.dp))
                        }
                        HomeContent.Error -> Text(stringResource(R.string.home_error), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            when (val c = state.content) {
                HomeContent.Loading -> items(2) { SkeletonGroupRow() }
                HomeContent.Error -> item {
                    EmptyState(
                        title = stringResource(R.string.home_error),
                        body = stringResource(R.string.home_error_body),
                        primaryLabel = stringResource(R.string.try_again),
                        onPrimary = onRetry,
                    )
                }
                is HomeContent.Ready -> if (c.groups.isEmpty()) {
                    item {
                        EmptyState(
                            title = stringResource(R.string.home_empty_title),
                            body = stringResource(R.string.home_empty_body),
                            primaryLabel = stringResource(R.string.home_new_group),
                            onPrimary = onNewGroup,
                            secondaryLabel = stringResource(R.string.home_join),
                            onSecondary = onJoin,
                        )
                    }
                } else {
                    item(key = "header") { SectionHeader(stringResource(R.string.home_groups_header)) }
                    items(c.groups, key = { it.id }) { g ->
                        GroupRow(g, onClick = { onOpenGroup(g.id) })
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(g: GroupSummary, onClick: () -> Unit) {
    val paint = Xpense.colors.paint(paintNameFor(g.id))
    val large = LocalDensity.current.fontScale >= 1.5f
    val people = pluralStringResource(R.plurals.people_count, g.memberCount, g.memberCount)
    val balanceSpoken = when {
        g.myBalancePaise > 0 -> stringResource(R.string.row_owed, Money.format(abs(g.myBalancePaise)))
        g.myBalancePaise < 0 -> stringResource(R.string.row_owe, Money.format(abs(g.myBalancePaise)))
        else -> stringResource(R.string.row_settled)
    }
    val pendingSpoken = if (g.pending) ", " + stringResource(R.string.not_synced) else ""
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${g.name}, $people, $balanceSpoken$pendingSpoken" }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaintChip(g.name, paint)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(g.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(people, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (large) {
                BalanceWords(g.myBalancePaise, textAlign = TextAlign.Start)
                if (g.pending) NotSyncedMark()
            }
        }
        if (!large) {
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                BalanceWords(g.myBalancePaise)
                if (g.pending) NotSyncedMark()
            }
        }
    }
}

@Composable
private fun SkeletonGroupRow() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonLine(0.6f)
            SkeletonLine(0.3f)
        }
    }
}
