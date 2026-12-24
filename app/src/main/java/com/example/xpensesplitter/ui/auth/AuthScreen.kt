package com.example.xpensesplitter.ui.auth

import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.res.pluralStringResource
import androidx.credentials.exceptions.NoCredentialException
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xpensesplitter.R
import com.example.xpensesplitter.data.FirebaseAuthRepository
import com.example.xpensesplitter.domain.repository.AuthError
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.Wordmark
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors
import com.example.xpensesplitter.ui.theme.Xpense
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

@Composable
fun AuthRoute() {
    val vm = hiltViewModel<AuthViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AuthScreen(
        state = state,
        onMode = vm::setMode,
        onName = vm::onName,
        onEmail = vm::onEmail,
        onPassword = vm::onPassword,
        onSubmit = vm::submit,
        onGoogle = {
            scope.launch {
                when (val token = googleIdToken(context)) {
                    null -> vm.onGoogleFailed(AuthError.GOOGLE_CANCELLED)
                    "" -> vm.onGoogleFailed(AuthError.GOOGLE_UNAVAILABLE)
                    else -> vm.signInWithGoogle(token)
                }
            }
        },
    )
}

/** Null when the person cancelled, "" when Google sign-in isn't available on this phone. */
private suspend fun googleIdToken(context: Context): String? {
    val clientId = FirebaseAuthRepository.webClientId(context) ?: return ""
    val option = GetSignInWithGoogleOption.Builder(clientId).build()
    return try {
        val result = CredentialManager.create(context)
            .getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
        GoogleIdTokenCredential.createFrom(result.credential.data).idToken
    } catch (_: GetCredentialCancellationException) {
        null
    } catch (_: NoCredentialException) {
        // No Google account on this phone: the same answer as Google sign-in being unavailable.
        ""
    } catch (_: Exception) {
        ""
    }
}

/** Sign in, create an account, or reset a password: one screen, three modes. */
@Composable
fun AuthScreen(
    state: AuthUiState,
    onMode: (AuthMode) -> Unit,
    onName: (String) -> Unit,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onGoogle: () -> Unit,
) {
    val paint = Xpense.colors.home
    val bar = Xpense.colors.bar
    val focus = LocalFocusManager.current
    StatusBarIconsFor(bar.board)
    // Back from "Make an account" or "Reset password" returns to sign in instead of closing the app.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.mode != AuthMode.SIGN_IN,
        onBackCompleted = { onMode(AuthMode.SIGN_IN) },
    )
    Column(
        Modifier
            .fillMaxSize()
            .screenGround()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(Modifier.fillMaxWidth().background(bar.board).statusBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp)) {
            Wordmark(stringResource(R.string.app_name), bar)
        }
        Board(paint) {
            Text(
                stringResource(
                    when (state.mode) {
                        AuthMode.SIGN_IN -> R.string.auth_board_sign_in
                        AuthMode.SIGN_UP -> R.string.auth_board_sign_up
                        AuthMode.RESET -> R.string.auth_board_reset
                    },
                ),
                style = Xpense.type.boardTitle,
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.auth_tagline), style = MaterialTheme.typography.bodyLarge)
        }

        Column(Modifier.padding(16.dp).navigationBarsPadding()) {
            if (state.mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onName,
                    label = { Text(stringResource(R.string.auth_name)) },
                    singleLine = true,
                    isError = state.nameProblem != null,
                    supportingText = state.nameProblem?.let { { Text(stringResource(R.string.auth_name_empty)) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    colors = solidFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = state.email,
                onValueChange = onEmail,
                label = { Text(stringResource(R.string.auth_email)) },
                singleLine = true,
                isError = state.emailProblem != null,
                supportingText = state.emailProblem?.let { { Text(stringResource(R.string.auth_email_invalid)) } },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = if (state.mode == AuthMode.RESET) ImeAction.Done else ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focus.moveFocus(FocusDirection.Down) },
                    onDone = { onSubmit() },
                ),
                colors = solidFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.mode != AuthMode.RESET) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.password,
                    onValueChange = onPassword,
                    label = { Text(stringResource(R.string.auth_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = state.passwordProblem != null,
                    supportingText = when {
                        state.passwordProblem != null && state.mode == AuthMode.SIGN_UP -> { { Text(pluralStringResource(R.plurals.auth_password_short, AuthViewModel.MIN_PASSWORD, AuthViewModel.MIN_PASSWORD)) } }
                        state.passwordProblem != null -> { { Text(stringResource(R.string.auth_password_empty)) } }
                        state.mode == AuthMode.SIGN_UP -> { { Text(pluralStringResource(R.plurals.auth_password_hint, AuthViewModel.MIN_PASSWORD, AuthViewModel.MIN_PASSWORD)) } }
                        else -> null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    colors = solidFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val message = state.error?.let { authErrorText(it) }
                ?: state.resetSentTo?.let { stringResource(R.string.auth_reset_sent, it) }
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onSubmit,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = localContentColor())
                } else {
                    Text(
                        stringResource(
                            when (state.mode) {
                                AuthMode.SIGN_IN -> R.string.auth_sign_in
                                AuthMode.SIGN_UP -> R.string.auth_create
                                AuthMode.RESET -> R.string.auth_send_reset
                            },
                        ),
                    )
                }
            }
            if (state.googleAvailable && state.mode != AuthMode.RESET) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onGoogle,
                    enabled = !state.busy,
                    colors = solidOutlinedButtonColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.auth_google)) }
            }
            Spacer(Modifier.height(8.dp))
            when (state.mode) {
                AuthMode.SIGN_IN -> {
                    TextButton(onClick = { onMode(AuthMode.RESET) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.auth_forgot))
                    }
                    TextButton(onClick = { onMode(AuthMode.SIGN_UP) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.auth_to_sign_up))
                    }
                }
                AuthMode.SIGN_UP, AuthMode.RESET -> TextButton(onClick = { onMode(AuthMode.SIGN_IN) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.auth_to_sign_in))
                }
            }
        }
    }
}

@Composable
private fun localContentColor(): Color = androidx.compose.material3.LocalContentColor.current

@Composable
private fun authErrorText(e: AuthError): String = stringResource(
    when (e) {
        AuthError.INVALID_EMAIL -> R.string.auth_email_invalid
        AuthError.WRONG_CREDENTIALS -> R.string.auth_err_wrong
        AuthError.EMAIL_IN_USE -> R.string.auth_err_in_use
        AuthError.WEAK_PASSWORD -> R.string.auth_err_weak
        AuthError.USER_DISABLED -> R.string.auth_err_disabled
        AuthError.TOO_MANY_ATTEMPTS -> R.string.auth_err_too_many
        AuthError.NETWORK -> R.string.auth_err_network
        AuthError.GOOGLE_CANCELLED -> R.string.auth_err_google_cancelled
        AuthError.GOOGLE_UNAVAILABLE -> R.string.auth_err_google_unavailable
        AuthError.UNKNOWN -> R.string.auth_err_unknown
    },
)
