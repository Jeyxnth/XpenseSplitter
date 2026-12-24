package com.example.xpensesplitter.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.SettingsRepository
import com.example.xpensesplitter.domain.repository.DataError
import com.example.xpensesplitter.domain.repository.WriteFailure
import com.example.xpensesplitter.domain.repository.WriteFailures
import com.example.xpensesplitter.domain.repository.WriteKind
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Collects failures of writes the UI did not wait for, so they can be shown once. */
@Singleton
class WriteFailureBus @Inject constructor() : WriteFailures {
    private val _failures = MutableSharedFlow<WriteFailure>(extraBufferCapacity = 8)
    override val failures: SharedFlow<WriteFailure> = _failures.asSharedFlow()

    fun watch(kind: WriteKind, task: Task<*>) {
        task.addOnFailureListener { e -> _failures.tryEmit(WriteFailure(kind, e.toDataError())) }
    }

    fun report(kind: WriteKind, error: DataError) {
        _failures.tryEmit(WriteFailure(kind, error))
    }
}

@Singleton
class AndroidConnectivityMonitor @Inject constructor(
    @ApplicationContext context: Context,
) : ConnectivityMonitor {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val validated = HashSet<Network>()

    private val _isOnline = MutableStateFlow(currentlyOnline())
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    init {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(
            request,
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    synchronized(validated) {
                        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) validated += network
                        else validated -= network
                        _isOnline.value = validated.isNotEmpty()
                    }
                }

                override fun onLost(network: Network) {
                    synchronized(validated) {
                        validated -= network
                        _isOnline.value = validated.isNotEmpty() || currentlyOnline()
                    }
                }
            },
        )
    }

    private fun currentlyOnline(): Boolean {
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) } ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

private val Context.settings by preferencesDataStore(name = "settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {
    private val themeKey = stringPreferencesKey("theme")

    override val themeMode: Flow<ThemeMode> = context.settings.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.settings.edit { it[themeKey] = mode.name }
    }
}
