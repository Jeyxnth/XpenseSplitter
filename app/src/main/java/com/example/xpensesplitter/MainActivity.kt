package com.example.xpensesplitter

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.xpensesplitter.domain.InviteCodes
import com.example.xpensesplitter.ui.invite.InviteLink
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.Session
import com.example.xpensesplitter.domain.repository.SettingsRepository
import com.example.xpensesplitter.domain.repository.WriteFailures
import com.example.xpensesplitter.ui.auth.AuthRoute
import com.example.xpensesplitter.ui.nav.AppNav
import com.example.xpensesplitter.ui.theme.XpenseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The one Activity. What it shows follows the session: signed out → sign in; signed in → the
 * app, starting on Home. Firebase restores the session from disk, so a signed-in person never
 * sees the sign-in screen flash past.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var writeFailures: WriteFailures

    /** A join code from an invite link, kept until someone is signed in to use it. */
    private var joinCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { auth.session.value == Session.Unknown }
        if (savedInstanceState == null) joinCode = intent.joinCode()
        setContent {
            val theme by settings.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            val session by auth.session.collectAsStateWithLifecycle()
            XpenseTheme(theme) {
                when (val s = session) {
                    Session.Unknown -> Unit
                    Session.SignedOut -> AuthRoute()
                    is Session.SignedIn -> key(s.uid) { AppNav(s.uid, writeFailures, joinCode, onJoinCodeUsed = { joinCode = null }) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.joinCode()?.let { joinCode = it }
    }

    /** xpensesplitter://join/CODE, from a scanned invite QR. */
    private fun Intent.joinCode(): String? =
        data?.takeIf { it.scheme == InviteLink.SCHEME && it.host == "join" }?.lastPathSegment?.let(InviteCodes::normalize)
}
