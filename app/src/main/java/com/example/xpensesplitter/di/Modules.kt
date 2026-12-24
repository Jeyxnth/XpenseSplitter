package com.example.xpensesplitter.di

import com.example.xpensesplitter.BuildConfig
import com.example.xpensesplitter.data.AndroidConnectivityMonitor
import com.example.xpensesplitter.data.DataStoreSettingsRepository
import com.example.xpensesplitter.data.FirebaseAuthRepository
import com.example.xpensesplitter.data.FirestoreExpenseRepository
import com.example.xpensesplitter.data.FirestoreGroupRepository
import com.example.xpensesplitter.data.FirestoreProfileRepository
import com.example.xpensesplitter.data.WriteFailureBus
import com.example.xpensesplitter.domain.repository.AuthRepository
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.ExpenseRepository
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.ProfileRepository
import com.example.xpensesplitter.domain.repository.SettingsRepository
import com.example.xpensesplitter.domain.repository.WriteFailures
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun auth(): FirebaseAuth = FirebaseAuth.getInstance().apply {
        if (BuildConfig.USE_FIREBASE_EMULATORS) useEmulator(BuildConfig.EMULATOR_HOST, 9099)
    }

    @Provides
    @Singleton
    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        if (BuildConfig.USE_FIREBASE_EMULATORS) useEmulator(BuildConfig.EMULATOR_HOST, 8080)
        // Offline cache on disk (the default, stated explicitly).
        firestoreSettings = firestoreSettings {
            setLocalCacheSettings(persistentCacheSettings { })
        }
    }

    @Provides
    @Singleton
    @ApplicationScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun auth(impl: FirebaseAuthRepository): AuthRepository
    @Binds abstract fun groups(impl: FirestoreGroupRepository): GroupRepository
    @Binds abstract fun expenses(impl: FirestoreExpenseRepository): ExpenseRepository
    @Binds abstract fun profile(impl: FirestoreProfileRepository): ProfileRepository
    @Binds abstract fun settings(impl: DataStoreSettingsRepository): SettingsRepository
    @Binds abstract fun connectivity(impl: AndroidConnectivityMonitor): ConnectivityMonitor
    @Binds abstract fun writeFailures(impl: WriteFailureBus): WriteFailures
}
