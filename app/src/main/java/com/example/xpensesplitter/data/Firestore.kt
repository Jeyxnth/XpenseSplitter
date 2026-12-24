package com.example.xpensesplitter.data

import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Member
import com.example.xpensesplitter.domain.model.Settlement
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
import kotlinx.coroutines.channels.awaitClose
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
}

// ------------------------------------------------------------------ flows

internal fun <T : Any> DocumentReference.live(map: (DocumentSnapshot) -> T?): Flow<Live<T>> = callbackFlow {
    val reg = addSnapshotListener(MetadataChanges.INCLUDE) { snap, e ->
        when {
            e != null -> trySend(Live.Failed(e.toDataError()))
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
}.distinctUntilChanged()

internal fun <T : Any> Query.liveList(map: (DocumentSnapshot) -> T?): Flow<Live<List<T>>> = callbackFlow {
    val reg = addSnapshotListener(MetadataChanges.INCLUDE) { snap, e ->
        when {
            e != null -> trySend(Live.Failed(e.toDataError()))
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
}.distinctUntilChanged()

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
        hasPendingWrites = metadata.hasPendingWrites(),
    )
}

internal fun DocumentSnapshot.toExpense(): Expense? {
    val amount = get("amountPaise").asLong() ?: return null
    return Expense(
        id = id,
        title = getString("title") ?: return null,
        amountPaise = amount,
        paidBy = get("paidBy").asPaiseMap() ?: return null,
        shares = get("shares").asPaiseMap() ?: return null,
        splitType = runCatching { SplitType.valueOf(getString("splitType") ?: "EQUAL") }.getOrDefault(SplitType.EQUAL),
        category = Category.fromKey(getString("category")),
        note = getString("note"),
        date = getTimestamp("date")?.toLocalDate() ?: LocalDate.now(),
        createdBy = getString("createdBy") ?: return null,
        // Pending server timestamps read as null; estimate so new items sort to the top.
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).toInstant(),
        hasPendingWrites = metadata.hasPendingWrites(),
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
)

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
