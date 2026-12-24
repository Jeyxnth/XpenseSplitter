package com.example.xpensesplitter.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.ui.group.GroupMapper
import com.example.xpensesplitter.ui.group.GroupScreen
import com.example.xpensesplitter.ui.group.GroupScreenState
import com.example.xpensesplitter.ui.home.HomeContent
import com.example.xpensesplitter.ui.home.HomeScreen
import com.example.xpensesplitter.ui.home.HomeUiState
import com.example.xpensesplitter.ui.profile.ProfileScreen
import com.example.xpensesplitter.ui.profile.ProfileUiState
import com.example.xpensesplitter.ui.theme.XpenseTheme

/**
 * Renders screens from synthetic data for design review. Debug builds only.
 *   adb shell am start -n com.example.xpensesplitter/.debug.DesignPreviewActivity \
 *     --es screen home|home_empty|home_loading|group|group_balances|group_alone|profile --es theme light|dark --ez offline true
 */
class DesignPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val screen = intent.getStringExtra("screen") ?: "home"
        val theme = when (intent.getStringExtra("theme")) {
            "dark" -> ThemeMode.DARK
            "light" -> ThemeMode.LIGHT
            else -> ThemeMode.SYSTEM
        }
        val offline = intent.getBooleanExtra("offline", false)
        setContent {
            XpenseTheme(theme) {
                val snackbar = remember { SnackbarHostState() }
                when (screen) {
                    "home", "home_empty", "home_loading" -> {
                        val groups = SampleData.homeGroups()
                        val state = when (screen) {
                            "home_empty" -> HomeUiState(HomeContent.Ready(emptyList()), 0, offline, "Priya", SampleData.myAvatar)
                            "home_loading" -> HomeUiState(HomeContent.Loading, 0, offline, "Priya", SampleData.myAvatar)
                            else -> HomeUiState(HomeContent.Ready(groups), groups.sumOf { it.myBalancePaise }, offline, "Priya", SampleData.myAvatar)
                        }
                        HomeScreen(state, snackbar, {}, {}, {}, {}, {})
                    }
                    "profile" -> {
                        var state by remember {
                            mutableStateOf(
                                ProfileUiState(
                                    name = "Priya Sharma",
                                    email = "priya@example.com",
                                    upiId = "priya.s@okhdfcbank",
                                    avatar = SampleData.myAvatar,
                                    offline = offline,
                                ),
                            )
                        }
                        ProfileScreen(
                            state = state,
                            snackbar = snackbar,
                            onBack = {},
                            onNameChange = { state = state.copy(name = it, canSave = true) },
                            onUpiChange = { state = state.copy(upiId = it, canSave = true) },
                            onColour = { state = state.copy(avatar = state.avatar.copy(colour = it), canSave = true) },
                            onMotif = { state = state.copy(avatar = state.avatar.copy(motif = it), canSave = true) },
                            onTheme = { state = state.copy(theme = it) },
                            onSave = { state = state.copy(canSave = false) },
                            onSignOut = {},
                        )
                    }
                    else -> {
                        val ui = if (screen == "group_alone") {
                            GroupMapper.map(SampleData.justMe, emptyList(), emptyList(), SampleData.ME, "You", "you")
                        } else {
                            GroupMapper.map(SampleData.goa, SampleData.goaExpenses, SampleData.goaSettlements, SampleData.ME, "You", "you")
                        }
                        GroupScreen(
                            state = GroupScreenState.Ready(ui),
                            offline = offline,
                            snackbar = snackbar,
                            onBack = {}, onAddExpense = {}, onOpenExpense = {}, onSettleUp = {}, onPayment = {},
                            onInvite = {}, onSettings = {}, onRetry = {},
                            startOnBalances = screen == "group_balances",
                        )
                    }
                }
            }
        }
    }
}
