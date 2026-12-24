package com.example.xpensesplitter.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.repository.AuthError
import com.example.xpensesplitter.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthMode { SIGN_IN, SIGN_UP, RESET }

enum class FieldProblem { NAME_EMPTY, EMAIL_INVALID, PASSWORD_SHORT }

data class AuthUiState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val nameProblem: FieldProblem? = null,
    val emailProblem: FieldProblem? = null,
    val passwordProblem: FieldProblem? = null,
    val error: AuthError? = null,
    val busy: Boolean = false,
    /** Set after a reset email goes out, to the address it went to. */
    val resetSentTo: String? = null,
    val googleAvailable: Boolean = false,
)

@HiltViewModel
class AuthViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState(googleAvailable = auth.isGoogleSignInConfigured))
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun setMode(mode: AuthMode) = _state.update {
        it.copy(mode = mode, error = null, nameProblem = null, emailProblem = null, passwordProblem = null, resetSentTo = null)
    }

    fun onName(v: String) = _state.update { it.copy(name = v.take(Validation.NAME_MAX), nameProblem = null, error = null) }
    fun onEmail(v: String) = _state.update { it.copy(email = v.trim().take(320), emailProblem = null, error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v.take(128), passwordProblem = null, error = null) }

    fun submit() {
        val s = _state.value
        if (s.busy) return
        val nameProblem = if (s.mode == AuthMode.SIGN_UP && Validation.cleanName(s.name).isEmpty()) FieldProblem.NAME_EMPTY else null
        val emailProblem = if (!Validation.isPlausibleEmail(s.email)) FieldProblem.EMAIL_INVALID else null
        val passwordProblem = when {
            s.mode == AuthMode.RESET -> null
            s.mode == AuthMode.SIGN_UP && s.password.length < MIN_PASSWORD -> FieldProblem.PASSWORD_SHORT
            s.mode == AuthMode.SIGN_IN && s.password.isEmpty() -> FieldProblem.PASSWORD_SHORT
            else -> null
        }
        if (nameProblem != null || emailProblem != null || passwordProblem != null) {
            _state.update { it.copy(nameProblem = nameProblem, emailProblem = emailProblem, passwordProblem = passwordProblem) }
            return
        }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = when (s.mode) {
                AuthMode.SIGN_IN -> auth.signIn(s.email, s.password)
                AuthMode.SIGN_UP -> auth.signUp(s.name, s.email, s.password)
                AuthMode.RESET -> auth.sendPasswordReset(s.email)
            }
            _state.update {
                it.copy(
                    busy = false,
                    error = error,
                    resetSentTo = if (s.mode == AuthMode.RESET && error == null) s.email else null,
                    password = if (error == null) "" else it.password,
                )
            }
        }
    }

    fun signInWithGoogle(idToken: String) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = auth.signInWithGoogleIdToken(idToken)
            _state.update { it.copy(busy = false, error = error) }
        }
    }

    fun onGoogleFailed(error: AuthError) = _state.update { it.copy(busy = false, error = error) }

    companion object {
        /** Firebase's own minimum. */
        const val MIN_PASSWORD = 6
    }
}
