package com.example.xpensesplitter.debug

import com.example.xpensesplitter.ui.settle.PayApps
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
import com.example.xpensesplitter.ui.home.MainActions
import com.example.xpensesplitter.ui.home.MainScreen
import com.example.xpensesplitter.ui.home.MainTab
import com.example.xpensesplitter.ui.home.HomeUiState
import com.example.xpensesplitter.ui.profile.ProfileScreen
import com.example.xpensesplitter.ui.profile.ProfileUiState
import com.example.xpensesplitter.ui.theme.XpenseTheme
import com.example.xpensesplitter.ui.settle.ConfirmKind
import com.example.xpensesplitter.ui.settle.SettleUpMapper
import com.example.xpensesplitter.ui.settle.SettleUpScreen

/**
 * Renders screens from synthetic data for design review. Debug builds only.
 *   adb shell am start -n com.example.xpensesplitter/.debug.DesignPreviewActivity \
 *     --es screen home|home_empty|home_loading|group|group_balances|group_alone|profile|settle|settle_noapp|settle_noupi|settle_receive|settle_confirm|settle_qr --es theme light|dark --ez offline true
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
                        MainScreen(state, MainTab.HOME, snackbar, MainActions({}, {}, {}, {}, {}, {}, {}, {}))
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
                            onTheme = { state = state.copy(theme = it) },
                            onSave = { state = state.copy(canSave = false) },
                            onSignOut = {},
                            onPrivacy = {},
                            onLicences = {},
                        )
                    }
                    "settle", "settle_upi", "settle_noapp", "settle_noupi", "settle_receive", "settle_confirm", "settle_qr" -> {
                        val group = if (screen == "settle_noupi") {
                            SampleData.goa.copy(members = SampleData.goa.members.mapValues { (_, m) -> m.copy(upiId = null) })
                        } else SampleData.goa
                        val (me, other) = if (screen == "settle_receive") "u-kabir" to SampleData.ME else SampleData.ME to "u-kabir"
                        var state by remember {
                            mutableStateOf(
                                SettleUpMapper.map(group, SampleData.goaExpenses, SampleData.goaSettlements, me, other).copy(
                                    offline = offline,
                                    confirm = if (screen == "settle_confirm") ConfirmKind.AFTER_UPI else null,
                                ),
                            )
                        }
                        SettleUpScreen(
                            state = state,
                            snackbar = snackbar,
                            payApps = when (screen) {
                                "settle_noapp" -> PayApps.None
                                "settle_upi" -> PayApps(googlePay = false, otherUpi = true)
                                else -> PayApps(googlePay = true, otherUpi = true)
                            },
                            onBack = {},
                            onAmountChange = { state = state.copy(amountText = it, amountError = null) },
                            onPay = { _ -> },
                            onOpenGooglePay = {},
                            onCopyUpi = {},
                            onShowQr = { true },
                            onRemind = {},
                            onRecordOtherWay = {},
                            onConfirm = { state = state.copy(confirm = null) },
                            onDismissConfirm = { state = state.copy(confirm = null) },
                            initialShowQr = screen == "settle_qr",
                        )
                    }
                    else -> {
                        val ui = if (screen == "group_alone") {
                            GroupMapper.map(SampleData.justMe, emptyList(), emptyList(), SampleData.ME, "You", "you")
                        } else {
                            GroupMapper.map(SampleData.goa, SampleData.goaExpenses, SampleData.goaSettlements, SampleData.ME, "You", "you", activity = SampleData.goaActivity)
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
