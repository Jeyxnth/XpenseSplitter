package com.example.xpensesplitter.data

import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.RecurringExpense
import com.example.xpensesplitter.domain.Repeat
import com.example.xpensesplitter.domain.model.ExpenseDraft
import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Member
import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.ExpenseSnapshot
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import com.example.xpensesplitter.domain.model.UserProfile
import com.example.xpensesplitter.domain.repository.DataError
import com.example.xpensesplitter.domain.repository.Live
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

internal const val SCHEMA_VERSION = 2L

internal object Col {
    const val USERS = "users"
    const val GROUPS = "groups"
    const val EXPENSES = "expenses"
    const val SETTLEMENTS = "settlements"
    const val INVITES = "invites"
    const val ACTIVITY = "activity"
    const val RECURRING = "recurring"
}

// ------------------------------------------------------------------ flows

/**
 * A refused read ends a Firestore listener for good. Right after this phone creates or joins a
 * group, the server can refuse for a moment because that write hasn't reached it yet, so a
 * refusal is retried a few times (about 3 s in all) before it is shown.
 */
private class Refused : Exception()

private fun <T> Flow<Live<T>>.retryRefused(): Flow<Live<T>> =
    retryWhen { cause, attempt ->
        (cause is Refused && attempt < 4).also { if (it) delay(300L * (attempt + 1)) }
    }.catch { e -> if (e is Refused) emit(Live.Failed(DataError.PERMISSION_DENIED)) else throw e }

private fun ProducerScope<*>.refuseOrSend(e: FirebaseFirestoreException, send: () -> Unit) {
    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) close(Refused()) else send()
}

internal fun <T : Any> DocumentReference.live(map: (DocumentSnapshot) -> T?): Flow<Live<T>> = callbackFlow {
    val reg = addSnapshotListener(MetadataChanges.INCLUDE) { snap, e ->
        when {
            e != null -> refuseOrSend(e) { trySend(Live.Failed(e.toDataError())) }
            snap == null -> Unit
            !snap.exists() -> trySend(Live.Failed(DataError.NOT_FOUND))
            else -> {
                val value = map(snap)
                if (value == null) trySend(Live.Failed(DataError.NOT_FOUND))
                else trySend(Live.Ready(value, snap.metadata.isFromCache, snap.metadata.hasPendingWrites()))
            }
        }
    }
    awaitClose { reg.remove() }
}.retryRefused().distinctUntilChanged()

internal fun <T : Any> Query.liveList(map: (DocumentSnapshot) -> T?): Flow<Live<List<T>>> = callbackFlow {
    val reg = addSnapshotListener(MetadataChanges.INCLUDE) { snap, e ->
        when {
            e != null -> refuseOrSend(e) { trySend(Live.Failed(e.toDataError())) }
            snap != null -> trySend(
                Live.Ready(
                    snap.documents.mapNotNull(map),
                    snap.metadata.isFromCache,
                    snap.metadata.hasPendingWrites(),
                ),
            )
        }
    }
    awaitClose { reg.remove() }
}.retryRefused().distinctUntilChanged()

internal fun Throwable.toDataError(): DataError = when (this) {
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> DataError.PERMISSION_DENIED
        FirebaseFirestoreException.Code.NOT_FOUND -> DataError.NOT_FOUND
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> DataError.OFFLINE
        else -> DataError.UNKNOWN
    }
    is FirebaseNetworkException -> DataError.OFFLINE
    else -> DataError.UNKNOWN
}

// ------------------------------------------------------------------ mapping

private fun Any?.asLong(): Long? = (this as? Number)?.toLong()

private fun Any?.asPaiseMap(): Map<String, Long>? {
    val raw = this as? Map<*, *> ?: return null
    val out = LinkedHashMap<String, Long>()
    for ((k, v) in raw) {
        val key = k as? String ?: return null
        val value = v.asLong() ?: return null
        out[key] = value
    }
    return out
}

private fun Timestamp?.toInstant(): Instant? = this?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) }

internal fun LocalDate.toTimestamp(): Timestamp =
    Timestamp(atTime(12, 0).toEpochSecond(ZoneOffset.UTC), 0)

private fun Timestamp.toLocalDate(): LocalDate =
    Instant.ofEpochSecond(seconds).atOffset(ZoneOffset.UTC).toLocalDate()

internal fun DocumentSnapshot.toUserProfile(): UserProfile? {
    val name = getString("name") ?: return null
    return UserProfile(
        uid = id,
        name = name,
        email = getString("email"),
        photoUrl = getString("photoUrl"),
        upiId = getString("upiId"),
        avatar = Avatar.decode(getString("avatar")),
    )
}

/** Returns null for old-format groups (emails as members), which the app ignores. */
internal fun DocumentSnapshot.toGroup(): Group? {
    if ((get("schemaVersion").asLong() ?: 0L) < SCHEMA_VERSION) return null
    val memberIds = (get("memberIds") as? List<*>)?.filterIsInstance<String>() ?: return null
    val rawMembers = get("members") as? Map<*, *> ?: return null
    val members = rawMembers.mapNotNull { (k, v) ->
        val uid = k as? String ?: return@mapNotNull null
        val m = v as? Map<*, *> ?: return@mapNotNull null
        uid to Member(
            uid = uid,
            name = m["name"] as? String ?: "Someone",
            photoUrl = m["photoUrl"] as? String,
            upiId = m["upiId"] as? String,
            isCurrent = uid in memberIds,
            avatar = Avatar.decode(m["avatar"] as? String),
        )
    }.toMap()
    return Group(
        id = id,
        name = getString("name") ?: return null,
        createdBy = getString("createdBy") ?: return null,
        memberIds = memberIds,
        members = members,
        inviteCode = getString("inviteCode") ?: "",
        createdAt = getTimestamp("createdAt").toInstant(),
        deleting = getBoolean("deleting") == true,
        hasPendingWrites = metadata.hasPendingWrites(),
    )
}

internal fun DocumentSnapshot.toExpense(): Expense? {
    val amount = get("amountPaise").asLong() ?: return null
    val paidBy = get("paidBy").asPaiseMap() ?: return null
    val shares = get("shares").asPaiseMap() ?: return null
    // An expense whose numbers don't add up is left out rather than miscounted.
    if (!Validation.isConsistentExpense(amount, paidBy, shares)) return null
    return Expense(
        id = id,
        title = getString("title") ?: return null,
        amountPaise = amount,
        paidBy = paidBy,
        shares = shares,
        splitType = runCatching { SplitType.valueOf(getString("splitType") ?: "EQUAL") }.getOrDefault(SplitType.EQUAL),
        category = Category.fromKey(getString("category")),
        note = getString("note"),
        date = getTimestamp("date")?.toLocalDate() ?: LocalDate.now(),
        createdBy = getString("createdBy") ?: return null,
        // Pending server timestamps read as null; estimate so new items sort to the top.
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
        hasPendingWrites = metadata.hasPendingWrites(),
        editCount = (get("editCount").asLong() ?: 0L).toInt(),
        recurringId = getString("recurringId"),
    )
}

internal fun DocumentSnapshot.toRecurring(): RecurringExpense? {
    val amount = get("amountPaise").asLong() ?: return null
    val paidBy = get("paidBy").asPaiseMap() ?: return null
    val shares = get("shares").asPaiseMap() ?: return null
    if (!Validation.isConsistentExpense(amount, paidBy, shares)) return null
    val repeat = runCatching { Repeat.valueOf(getString("repeat") ?: "") }.getOrNull()?.takeIf { it != Repeat.NEVER } ?: return null
    val next = getTimestamp("nextDate")?.toLocalDate() ?: return null
    return RecurringExpense(
        id = id,
        draft = ExpenseDraft(
            title = getString("title") ?: return null,
            amountPaise = amount,
            paidBy = paidBy,
            shares = shares,
            splitType = runCatching { SplitType.valueOf(getString("splitType") ?: "EQUAL") }.getOrDefault(SplitType.EQUAL),
            category = Category.fromKey(getString("category")),
            note = getString("note"),
            date = next,
        ),
        repeat = repeat,
        anchorDay = (get("anchorDay").asLong() ?: next.dayOfMonth.toLong()).toInt().coerceIn(1, 31),
        nextDate = next,
        createdBy = getString("createdBy") ?: return null,
    )
}

internal fun DocumentSnapshot.toSettlement(): Settlement? = Settlement(
    id = id,
    fromUid = getString("fromUid") ?: return null,
    toUid = getString("toUid") ?: return null,
    amountPaise = get("amountPaise").asLong() ?: return null,
    createdBy = getString("createdBy") ?: return null,
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
    hasPendingWrites = metadata.hasPendingWrites(),
    // No status means it predates confirmations and was recorded as final.
    status = when (getString("status")) {
        "pending" -> SettlementStatus.PENDING
        "declined" -> SettlementStatus.DECLINED
        else -> SettlementStatus.CONFIRMED
    },
    respondedAt = getTimestamp("respondedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
)

/**
 * The activity-log snapshot of an expense document, field for field as firestore.rules'
 * snap() builds it. Raw values are passed through untouched so the server's equality check holds.
 */
internal fun DocumentSnapshot.rawExpenseSnapshot(): Map<String, Any?> = mapOf(
    "title" to get("title"),
    "amountPaise" to get("amountPaise"),
    "paidBy" to get("paidBy"),
    "shares" to get("shares"),
    "splitType" to get("splitType"),
    "category" to get("category"),
    "note" to get("note"),
    "date" to get("date"),
)

private fun Map<*, *>.toExpenseSnapshot(): ExpenseSnapshot? = ExpenseSnapshot(
    title = this["title"] as? String ?: return null,
    amountPaise = this["amountPaise"].asLong() ?: return null,
    paidBy = this["paidBy"].asPaiseMap() ?: return null,
    shares = this["shares"].asPaiseMap() ?: return null,
    splitType = this["splitType"] as? String ?: "EQUAL",
    category = this["category"] as? String,
    note = this["note"] as? String,
    date = (this["date"] as? Timestamp)?.toLocalDate() ?: return null,
)

internal fun DocumentSnapshot.toActivity(): ExpenseActivity? {
    val type = when (getString("type")) {
        "edit" -> ActivityType.EDIT
        "delete" -> ActivityType.DELETE
        else -> return null
    }
    return ExpenseActivity(
        id = id,
        type = type,
        expenseId = getString("expenseId") ?: return null,
        byUid = getString("by") ?: return null,
        at = getTimestamp("at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
        before = (get("before") as? Map<*, *>)?.toExpenseSnapshot() ?: return null,
        after = (get("after") as? Map<*, *>)?.toExpenseSnapshot(),
    )
}

internal fun memberEntry(
    name: String,
    photoUrl: String?,
    upiId: String?,
    avatar: Avatar?,
    joinedVia: String? = null,
): Map<String, Any?> =
    buildMap {
        put("name", name)
        put("photoUrl", photoUrl)
        put("upiId", upiId)
        put("avatar", avatar?.encode())
        if (joinedVia != null) put("joinedVia", joinedVia)
    }
