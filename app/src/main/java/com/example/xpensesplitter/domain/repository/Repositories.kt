package com.example.xpensesplitter.domain.repository

import com.example.xpensesplitter.domain.RecurringExpense
import com.example.xpensesplitter.domain.Repeat
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.ExpenseDraft
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.InvitePreview
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

// ------------------------------------------------------------------ results

sealed interface Session {
    data object Unknown : Session
    data object SignedOut : Session
    data class SignedIn(val uid: String, val name: String, val email: String?, val photoUrl: String?) : Session
}

enum class AuthError {
    INVALID_EMAIL,
    WRONG_CREDENTIALS,
    EMAIL_IN_USE,
    WEAK_PASSWORD,
    USER_DISABLED,
    TOO_MANY_ATTEMPTS,
    NETWORK,
    GOOGLE_CANCELLED,
    GOOGLE_UNAVAILABLE,
    UNKNOWN,
}

sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: DataError) : Outcome<Nothing>
}

enum class DataError {
    OFFLINE,
    NOT_FOUND,
    PERMISSION_DENIED,
    ALREADY_MEMBER,
    BALANCE_NOT_ZERO,
    UNKNOWN,
}

/** A live value from the local cache or the server. */
sealed interface Live<out T> {
    data object Loading : Live<Nothing>
    data class Ready<T>(val value: T, val fromCache: Boolean, val hasPendingWrites: Boolean) : Live<T>
    data class Failed(val error: DataError) : Live<Nothing>
}

/** A background write that the server rejected after the UI moved on. */
data class WriteFailure(val what: WriteKind, val error: DataError)

enum class WriteKind { EXPENSE, SETTLEMENT, GROUP, PROFILE }

// ------------------------------------------------------------------ repositories

interface AuthRepository {
    val session: StateFlow<Session>
    val isGoogleSignInConfigured: Boolean
    suspend fun signIn(email: String, password: String): AuthError?
    suspend fun signUp(name: String, email: String, password: String): AuthError?
    suspend fun sendPasswordReset(email: String): AuthError?
    suspend fun signInWithGoogleIdToken(idToken: String): AuthError?
    fun signOut()
}

interface ProfileRepository {
    fun observeProfile(uid: String): Flow<Live<UserProfile>>
    /** Saves locally right away and syncs; also updates the user's entry in each current group. */
    fun updateProfile(uid: String, name: String, upiId: String?, avatar: Avatar?)
}

interface GroupRepository {
    fun observeGroups(uid: String): Flow<Live<List<Group>>>
    fun observeGroup(groupId: String): Flow<Live<Group>>

    /** Works offline. Returns the new group id. */
    fun createGroup(uid: String, creatorName: String, creatorPhotoUrl: String?, creatorUpi: String?, creatorAvatar: Avatar?, name: String): String

    /** Needs a connection. */
    suspend fun previewInvite(code: String): Outcome<InvitePreview>

    /** Needs a connection. */
    suspend fun joinGroup(uid: String, name: String, photoUrl: String?, upiId: String?, avatar: Avatar?, invite: InvitePreview): Outcome<String>

    fun renameGroup(group: Group, newName: String)
    fun leaveGroup(groupId: String, uid: String)
    fun removeMember(groupId: String, uid: String)

    /** Deletes expenses, settlements and the invite in batches, then the group. Needs a connection. Safe to retry. */
    suspend fun deleteGroup(group: Group): Outcome<Unit>
}

interface ExpenseRepository {
    companion object {
        /** How long a deleted expense can be brought back; the Undo snackbar shows for exactly this long. */
        const val UNDO_WINDOW_MS = 10_000L
    }

    fun observeExpenses(groupId: String): Flow<Live<List<Expense>>>
    fun observeSettlements(groupId: String): Flow<Live<List<Settlement>>>

    /**
     * Queued locally; never waits for the server. Returns the id. With a [repeat], the same
     * batch sets up the repeating expense, and later copies are added by [addDueCopies].
     */
    fun addExpense(groupId: String, uid: String, draft: ExpenseDraft, repeat: Repeat = Repeat.NEVER): String

    fun observeRecurring(groupId: String): Flow<Live<List<RecurringExpense>>>

    /** Stops future copies. Copies already added stay. */
    fun stopRecurring(groupId: String, recurringId: String)

    /**
     * Adds every copy that is due by [today] for the group's repeating expenses, each in a
     * transaction so two phones can't add the same copy. Needs a connection; returns how
     * many were added, or null when the server couldn't be reached. Skips one whose payer
     * or sharers are no longer all in the group.
     */
    suspend fun addDueCopies(groupId: String, uid: String, memberIds: Set<String>, today: java.time.LocalDate): Int?
    /** Queued with an entry in the activity log recording what changed and who changed it. */
    fun updateExpense(groupId: String, uid: String, expenseId: String, draft: ExpenseDraft)

    /** Hides the expense now and deletes it after the undo window unless [undoDelete] is called. */
    fun scheduleDelete(groupId: String, uid: String, expenseId: String)
    fun undoDelete(expenseId: String)
    val pendingDeletes: StateFlow<Set<String>>

    /**
     * Records a payment. When [uid] is the payer it waits for the receiver to confirm; when
     * [uid] is the receiver it counts at once.
     */
    fun recordSettlement(groupId: String, uid: String, fromUid: String, toUid: String, amountPaise: Long): String

    /** The receiver's answer to a pending payment. */
    fun respondToSettlement(groupId: String, settlementId: String, confirmed: Boolean)

    /** Only the payer can remove a payment. */
    fun deleteSettlement(groupId: String, settlementId: String)

    /** Every expense edit and delete in the group, newest first. */
    fun observeActivity(groupId: String): Flow<Live<List<ExpenseActivity>>>
}

interface SettingsRepository {
    val themeMode: Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
}

interface ConnectivityMonitor {
    val isOnline: StateFlow<Boolean>
}

interface WriteFailures {
    val failures: SharedFlow<WriteFailure>
}
