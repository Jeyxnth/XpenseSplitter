package com.example.xpensesplitter.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.ui.group.GroupMapper
import com.example.xpensesplitter.ui.group.GroupScreen
import com.example.xpensesplitter.ui.group.GroupScreenState
import com.example.xpensesplitter.ui.home.HomeContent
import com.example.xpensesplitter.ui.home.HomeScreen
import com.example.xpensesplitter.ui.home.HomeUiState
import com.example.xpensesplitter.ui.theme.XpenseTheme

/**
 * Renders screens from synthetic data for design review. Debug builds only.
 *   adb shell am start -n com.example.xpensesplitter/.debug.DesignPreviewActivity \
 *     --es screen home|home_empty|home_loading|group|group_balances|group_alone --es theme light|dark --ez offline true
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
                            "home_empty" -> HomeUiState(HomeContent.Ready(emptyList()), 0, offline, "Priya")
                            "home_loading" -> HomeUiState(HomeContent.Loading, 0, offline, "Priya")
                            else -> HomeUiState(HomeContent.Ready(groups), groups.sumOf { it.myBalancePaise }, offline, "Priya")
                        }
                        HomeScreen(state, snackbar, {}, {}, {}, {}, {})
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
