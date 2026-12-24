package com.example.xpensesplitter.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.FeedItem
import com.example.xpensesplitter.domain.FeedKind
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.domain.PersonBalance
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.AvatarColour
import com.example.xpensesplitter.ui.components.BalanceBoardContent
import com.example.xpensesplitter.ui.components.BalanceWords
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.CardDivider
import com.example.xpensesplitter.ui.components.DateHeader
import com.example.xpensesplitter.ui.components.IconDisc
import com.example.xpensesplitter.ui.components.ListCard
import com.example.xpensesplitter.ui.components.NotSyncedMark
import com.example.xpensesplitter.ui.components.OfflineBar
import com.example.xpensesplitter.ui.components.PaintChip
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.PlaqueButton
import com.example.xpensesplitter.ui.components.SectionHeader
import com.example.xpensesplitter.ui.components.SkeletonLine
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.acrossGroups
import com.example.xpensesplitter.ui.components.dayLabel
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors
import com.example.xpensesplitter.ui.theme.LocalReducedMotion
import com.example.xpensesplitter.ui.theme.PaintName
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.paintNameFor
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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
    data class Ready(
        val groups: List<GroupSummary>,
        val people: List<PersonBalance> = emptyList(),
        val feed: List<FeedItem> = emptyList(),
    ) : HomeContent
}

data class HomeUiState(
    val content: HomeContent = HomeContent.Loading,
    val overallPaise: Long = 0,
    val offline: Boolean = false,
    val userName: String = "",
    val avatar: Avatar = Avatar(AvatarColour.PEACOCK),
    val myUpi: String? = null,
    val myUid: String = "",
)

enum class MainTab { HOME, GROUPS, ACTIVITY }

/** What the main screen can ask the app to do. */
class MainActions(
    val onTab: (MainTab) -> Unit,
    val onOpenGroup: (String) -> Unit,
    val onNewGroup: () -> Unit,
    val onJoin: () -> Unit,
    val onProfile: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenFeed: (FeedItem) -> Unit,
    val onPerson: (PersonBalance) -> Unit,
)

/** Home, Groups and Activity, with the bottom bar. */
@Composable
fun MainScreen(state: HomeUiState, tab: MainTab, snackbar: SnackbarHostState, actions: MainActions) {
    StatusBarIconsFor(MaterialTheme.colorScheme.background)
    val reduced = LocalReducedMotion.current
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { MainBar(tab, actions.onTab) },
        floatingActionButton = {
            val c = state.content
            if (tab == MainTab.GROUPS && c is HomeContent.Ready && c.groups.isNotEmpty()) {
                PlaqueButton(stringResource(R.string.home_new_group), Icons.Outlined.Add, null, onClick = actions.onNewGroup)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Spacer(Modifier.statusBarsPadding())
            OfflineBar(state.offline)
            Crossfade(targetState = tab, animationSpec = tween(if (reduced) 0 else 150), label = "tab") { t ->
                when (t) {
                    MainTab.HOME -> HomeTab(state, actions)
                    MainTab.GROUPS -> GroupsTab(state, actions)
                    MainTab.ACTIVITY -> ActivityTab(state, actions)
                }
            }
        }
    }
}

@Composable
private fun MainBar(tab: MainTab, onTab: (MainTab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            val colors = NavigationBarItemDefaults.colors(
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(
                Triple(MainTab.HOME, Icons.Outlined.Home, R.string.tab_home),
                Triple(MainTab.GROUPS, Icons.Outlined.Groups, R.string.tab_groups),
                Triple(MainTab.ACTIVITY, Icons.Outlined.History, R.string.tab_activity),
            ).forEach { (t, icon, label) ->
                NavigationBarItem(
                    selected = tab == t,
                    onClick = { onTab(t) },
                    icon = { Icon(icon, contentDescription = null) },
                    label = { Text(stringResource(label), style = MaterialTheme.typography.labelMedium) },
                    colors = colors,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ Home

@Composable
private fun HomeTab(state: HomeUiState, actions: MainActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "greet") {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val first = state.userName.trim().split(' ').firstOrNull().orEmpty()
                Text(
                    if (first.isEmpty()) stringResource(R.string.home_greeting_plain) else stringResource(R.string.home_greeting, first),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val profileLabel = stringResource(R.string.home_profile)
                IconButton(onClick = actions.onProfile, modifier = Modifier.size(56.dp).semantics { contentDescription = profileLabel }) {
                    PaintedAvatar(state.avatar, state.userName, 40.dp)
                }
            }
        }
        item(key = "hero") { HeroCard(state) }
        when (val c = state.content) {
            HomeContent.Loading -> item { ListCard(Modifier.padding(top = 20.dp)) { repeat(2) { SkeletonRow() } } }
            HomeContent.Error -> item { ErrorCard(actions.onRetry) }
            is HomeContent.Ready -> if (c.groups.isEmpty()) {
                item { NoGroupsCard(actions) }
            } else {
                item(key = "people-h") { SectionHeader(stringResource(R.string.home_people)) }
                item(key = "people") {
                    ListCard {
                        if (c.people.isEmpty()) {
                            CardMessage(Icons.Outlined.CheckCircle, stringResource(R.string.home_people_empty_title), stringResource(R.string.home_people_empty_body))
                        } else {
                            c.people.forEachIndexed { i, p ->
                                if (i > 0) CardDivider()
                                PersonRow(p, onClick = { actions.onPerson(p) })
                            }
                        }
                    }
                }
                if (c.feed.isNotEmpty()) {
                    item(key = "recent-h") { SectionHeader(stringResource(R.string.home_recent)) }
                    item(key = "recent") {
                        ListCard {
                            c.feed.take(5).forEachIndexed { i, f ->
                                if (i > 0) CardDivider()
                                FeedRow(f, state.myUid, onClick = { actions.onOpenFeed(f) })
                            }
                            CardDivider(0.dp)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable(role = Role.Button) { actions.onTab(MainTab.ACTIVITY) }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.home_see_all), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(state: HomeUiState) {
    val paint = Xpense.colors.hero
    Board(paint) {
        when (val c = state.content) {
            is HomeContent.Ready -> {
                BalanceBoardContent(
                    balancePaise = state.overallPaise,
                    context = if (c.groups.isEmpty()) stringResource(R.string.home_board_no_groups) else acrossGroups(c.groups.size),
                    paint = paint,
                )
                val owe = c.people.filter { it.netPaise < 0 }.sumOf { -it.netPaise }
                val owed = c.people.filter { it.netPaise > 0 }.sumOf { it.netPaise }
                // Money goes both ways: show the two halves behind the net figure.
                if (owe > 0 && owed > 0) {
                    Spacer(Modifier.height(16.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroChip(stringResource(R.string.hero_owed_part, Money.format(owed)), highlight = true)
                        HeroChip(stringResource(R.string.hero_owe_part, Money.format(owe)), highlight = false)
                    }
                }
            }
            HomeContent.Loading -> {
                Text(stringResource(R.string.home_loading), style = MaterialTheme.typography.bodyLarge, color = paint.shade)
                Spacer(Modifier.size(12.dp))
                SkeletonLine(0.5f, color = paint.ink.copy(alpha = 0.12f), modifier = Modifier.heightIn(min = 48.dp))
            }
            HomeContent.Error -> Text(stringResource(R.string.home_error), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun HeroChip(text: String, highlight: Boolean) {
    val paint = Xpense.colors.hero
    // In light theme the highlight is lime on the black card; in dark theme the card is lime.
    val lime = highlight && !Xpense.colors.isDark
    Text(
        text,
        style = Xpense.type.amountRow.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
        color = if (lime) Color(0xFF141414) else paint.ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (lime) paint.accent else paint.ink.copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun PersonRow(p: PersonBalance, onClick: () -> Unit) {
    val groups = p.groups.joinToString(", ") { it.groupName }
    val balance = if (p.netPaise > 0) stringResource(R.string.row_owed, Money.format(p.netPaise)) else stringResource(R.string.row_owe, Money.format(-p.netPaise))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${p.name}, $balance" }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaintedAvatar(p.avatar, p.name, 40.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.person_in, groups),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        BalanceWords(p.netPaise)
    }
}

// ------------------------------------------------------------------ Groups

@Composable
private fun GroupsTab(state: HomeUiState, actions: MainActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 104.dp)) {
        item(key = "title") {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tab_groups), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = actions.onJoin, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.home_join), color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
        when (val c = state.content) {
            HomeContent.Loading -> item { ListCard { repeat(3) { SkeletonRow() } } }
            HomeContent.Error -> item { ErrorCard(actions.onRetry) }
            is HomeContent.Ready -> if (c.groups.isEmpty()) {
                item { NoGroupsCard(actions) }
            } else {
                item(key = "groups") {
                    ListCard {
                        c.groups.forEachIndexed { i, g ->
                            if (i > 0) CardDivider()
                            GroupRow(g, onClick = { actions.onOpenGroup(g.id) })
                        }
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
        PaintChip(g.name, paint, size = 44)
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

// ------------------------------------------------------------------ Activity

@Composable
private fun ActivityTab(state: HomeUiState, actions: MainActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "title") {
            Text(
                stringResource(R.string.tab_activity),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
            )
        }
        when (val c = state.content) {
            HomeContent.Loading -> item { ListCard(Modifier.padding(top = 12.dp)) { repeat(3) { SkeletonRow() } } }
            HomeContent.Error -> item { ErrorCard(actions.onRetry) }
            is HomeContent.Ready -> if (c.feed.isEmpty()) {
                item {
                    ListCard(Modifier.padding(top = 12.dp)) {
                        CardMessage(Icons.Outlined.History, stringResource(R.string.activity_empty_title), stringResource(R.string.activity_empty_body))
                    }
                }
            } else {
                feedByDay(c.feed, state.myUid, actions)
            }
        }
    }
}

private fun LazyListScope.feedByDay(feed: List<FeedItem>, me: String, actions: MainActions) {
    val zone = ZoneId.systemDefault()
    feed.groupBy { it.at.atZone(zone).toLocalDate() }.forEach { (day, items) ->
        item(key = "day-$day") { DateHeader(dayLabel(day)) }
        item(key = "card-$day") {
            ListCard {
                items.forEachIndexed { i, f ->
                    if (i > 0) CardDivider()
                    FeedRow(f, me, onClick = { actions.onOpenFeed(f) })
                }
            }
        }
    }
}

@Composable
private fun FeedRow(f: FeedItem, me: String, onClick: () -> Unit) {
    val actor = if (f.actorUid == me) stringResource(R.string.you) else f.actorName
    val to = if (f.toUid == me) stringResource(R.string.feed_you_lower) else f.toName.orEmpty()
    val sentence = when (f.kind) {
        FeedKind.ADDED -> stringResource(R.string.feed_added, actor, f.title)
        FeedKind.EDITED -> stringResource(R.string.feed_edited, actor, f.title)
        FeedKind.DELETED -> stringResource(R.string.feed_deleted, actor, f.title)
        FeedKind.PAYMENT_CONFIRMED -> stringResource(R.string.feed_paid, actor, to)
        // "You paid Bob, waiting to be confirmed" rather than "You say they paid".
        FeedKind.PAYMENT_WAITING -> if (f.actorUid == me) stringResource(R.string.feed_paid, actor, to) else stringResource(R.string.feed_paid_waiting, actor, to)
        FeedKind.PAYMENT_DECLINED -> stringResource(R.string.feed_paid_declined, actor, to)
    }
    val icon = when (f.kind) {
        FeedKind.ADDED -> Icons.AutoMirrored.Outlined.ReceiptLong
        FeedKind.EDITED -> Icons.Outlined.Edit
        FeedKind.DELETED -> Icons.Outlined.DeleteOutline
        FeedKind.PAYMENT_CONFIRMED -> Icons.Outlined.Payments
        FeedKind.PAYMENT_WAITING -> Icons.Outlined.HourglassEmpty
        FeedKind.PAYMENT_DECLINED -> Icons.Outlined.CurrencyRupee
    }
    val isPayment = f.kind == FeedKind.PAYMENT_CONFIRMED || f.kind == FeedKind.PAYMENT_WAITING || f.kind == FeedKind.PAYMENT_DECLINED
    val waiting = stringResource(R.string.feed_waiting)
    val repeatTag = stringResource(R.string.repeat_tag)
    val time = relativeTime(f.at)
    val sub = buildString {
        append(f.groupName).append(" · ").append(time)
        if (f.kind == FeedKind.PAYMENT_WAITING) append(" · ").append(waiting)
        if (f.repeating && f.kind == FeedKind.ADDED) append(" · ").append(repeatTag)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconDisc(icon, Xpense.colors.paint(paintNameFor(f.groupId)))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(sentence, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (f.pending) NotSyncedMark()
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(Money.format(f.amountPaise), style = Xpense.type.amountRow)
            val effect = f.myEffect
            if (!isPayment && effect != null && effect != 0L && f.kind != FeedKind.DELETED) {
                Text(
                    if (effect > 0) stringResource(R.string.row_lent, Money.format(effect)) else stringResource(R.string.row_borrowed, Money.format(-effect)),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (effect > 0) Xpense.colors.owed else Xpense.colors.owing,
                )
            }
        }
    }
}

@Composable
private fun relativeTime(at: Instant, now: Instant = Instant.now()): String {
    val d = Duration.between(at, now)
    return when {
        d.toMinutes() < 1 -> stringResource(R.string.time_just_now)
        d.toMinutes() < 60 -> stringResource(R.string.time_minutes, d.toMinutes().toInt())
        d.toHours() < 24 -> stringResource(R.string.time_hours, d.toHours().toInt())
        else -> dayLabel(LocalDate.ofInstant(at, ZoneId.systemDefault()))
    }
}

// ------------------------------------------------------------------ person sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonSheet(p: PersonBalance, onDismiss: () -> Unit, onSettle: (groupId: String) -> Unit, onRemind: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PaintedAvatar(p.avatar, p.name, 56.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        if (p.netPaise > 0) stringResource(R.string.person_owes_you, p.name) else stringResource(R.string.person_you_owe, p.name),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        Money.format(abs(p.netPaise)),
                        style = Xpense.type.boardFigureSmall,
                        color = if (p.netPaise > 0) Xpense.colors.owed else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.person_by_group), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            p.groups.forEach { g ->
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                    PaintChip(g.groupName, Xpense.colors.paint(paintNameFor(g.groupId)), size = 36)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.groupName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BalanceWords(g.paise, textAlign = TextAlign.Start)
                    }
                    OutlinedButton(onClick = { onSettle(g.groupId) }, colors = solidOutlinedButtonColors(), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.person_settle))
                    }
                }
            }
            if (p.netPaise > 0) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onRemind,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    // WhatsApp's own green, darkened to pass 4.5:1 with white text.
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF117A43), contentColor = Color.White),
                ) {
                    Text(stringResource(R.string.remind_whatsapp), style = Xpense.type.plaque)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ shared bits

@Composable
private fun CardMessage(icon: ImageVector, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconDisc(icon, Xpense.colors.paint(PaintName.LEAF), size = 56.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NoGroupsCard(actions: MainActions) {
    ListCard(Modifier.padding(top = 20.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconDisc(Icons.Outlined.Groups, Xpense.colors.paint(PaintName.MARIGOLD), size = 56.dp)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.home_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            PlaqueButton(stringResource(R.string.home_new_group), Icons.Outlined.Add, null, onClick = actions.onNewGroup)
            TextButton(onClick = actions.onJoin, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.home_join), color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun ErrorCard(onRetry: () -> Unit) {
    ListCard(Modifier.padding(top = 20.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            Text(stringResource(R.string.home_error), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.home_error_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
        }
    }
}

@Composable
private fun SkeletonRow() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonLine(0.6f)
            SkeletonLine(0.3f)
        }
    }
}
