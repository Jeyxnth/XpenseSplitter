package com.example.xpensesplitter.ui.profile

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.AvatarColour
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.domain.model.UserProfile
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.ProfileRepository
import com.example.xpensesplitter.domain.repository.Session
import com.example.xpensesplitter.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the person has typed or picked but not saved yet; null means "as saved". */
private data class ProfileForm(
    val name: String? = null,
    val upiId: String? = null,
    val colour: AvatarColour? = null,
    val nameError: String? = null,
    val upiError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    connectivity: ConnectivityMonitor,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val form = MutableStateFlow(ProfileForm())
    private val _saved = Channel<Unit>(Channel.CONFLATED)
    val saved = _saved.receiveAsFlow()

    private val session = auth.session.map { it as? Session.SignedIn }

    private val profile: StateFlow<UserProfile?> = session.flatMapLatest { s ->
        if (s == null) flowOf(null) else profiles.observeProfile(s.uid).map { (it as? Live.Ready)?.value }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<ProfileUiState> =
        combine(session, profile, form, settings.themeMode, connectivity.isOnline) { s, p, f, theme, online ->
            val savedName = p?.name ?: s?.name.orEmpty()
            val savedUpi = p?.upiId.orEmpty()
            val savedAvatar = p?.avatar ?: Avatar.defaultFor(s?.uid.orEmpty())
            val name = f.name ?: savedName
            val upi = f.upiId ?: savedUpi
            val avatar = f.colour?.let(::Avatar) ?: savedAvatar
            ProfileUiState(
                name = name,
                email = p?.email ?: s?.email,
                upiId = upi,
                avatar = avatar,
                theme = theme,
                nameError = f.nameError,
                upiError = f.upiError,
                canSave = name != savedName || upi.trim() != savedUpi || avatar != savedAvatar,
                offline = !online,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    /**
     * What the text fields show, held in Compose state so each keystroke lands on the text the
     * person just saw. Going round the combined flow first scrambles fast typing.
     */
    var nameField by mutableStateOf<String?>(null)
        private set
    var upiField by mutableStateOf<String?>(null)
        private set

    fun onName(v: String) {
        val clean = v.take(Validation.NAME_MAX)
        nameField = clean
        form.update { it.copy(name = clean, nameError = null) }
    }

    fun onUpi(v: String) {
        val clean = v.trim().take(320)
        upiField = clean
        form.update { it.copy(upiId = clean, upiError = null) }
    }
    fun onColour(c: AvatarColour) = form.update { it.copy(colour = c) }
    fun onTheme(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun save() {
        val s = auth.session.value as? Session.SignedIn ?: return
        val st = state.value
        val name = Validation.cleanName(nameField ?: st.name)
        val upi = (upiField ?: st.upiId).trim()
        val nameError = if (name.isEmpty()) context.getString(R.string.profile_name_empty) else null
        val upiError = if (upi.isNotEmpty() && !Validation.isValidUpi(upi)) context.getString(R.string.profile_upi_invalid) else null
        if (nameError != null || upiError != null) {
            form.update { it.copy(nameError = nameError, upiError = upiError) }
            return
        }
        // Saved locally at once and synced later; also refreshes my entry in each group.
        profiles.updateProfile(s.uid, name, upi.ifEmpty { null }, st.avatar)
        form.value = ProfileForm()
        nameField = null
        upiField = null
        _saved.trySend(Unit)
    }

    fun signOut() = auth.signOut()
}
