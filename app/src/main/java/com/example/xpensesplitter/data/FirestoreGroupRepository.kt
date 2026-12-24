package com.example.xpensesplitter.data

import com.example.xpensesplitter.domain.InviteCodes
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.InvitePreview
import com.example.xpensesplitter.domain.repository.ConnectivityMonitor
import com.example.xpensesplitter.domain.repository.DataError
import com.example.xpensesplitter.domain.repository.GroupRepository
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.Outcome
import com.example.xpensesplitter.domain.repository.WriteKind
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreGroupRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val connectivity: ConnectivityMonitor,
    private val failures: WriteFailureBus,
) : GroupRepository {

    private val groups get() = db.collection(Col.GROUPS)

    override fun observeGroups(uid: String): Flow<Live<List<Group>>> =
        groups.whereArrayContains("memberIds", uid)
            .liveList { it.toGroup() }
            .map { live ->
                if (live is Live.Ready) live.copy(value = live.value.sortedBy { it.name.lowercase() }) else live
            }

    override fun observeGroup(groupId: String): Flow<Live<Group>> =
        groups.document(groupId).live { it.toGroup() }

    override fun createGroup(
        uid: String,
        creatorName: String,
        creatorPhotoUrl: String?,
        creatorUpi: String?,
        creatorAvatar: Avatar?,
        name: String,
    ): String {
        val ref = groups.document()
        val code = InviteCodes.generate()
        val cleanName = Validation.cleanName(name)
        val batch = db.batch()
        batch.set(
            ref,
            mapOf(
                "name" to cleanName,
                "createdBy" to uid,
                "memberIds" to listOf(uid),
                "members" to mapOf(uid to memberEntry(creatorName, creatorPhotoUrl, creatorUpi, creatorAvatar)),
                "inviteCode" to code,
                "createdAt" to FieldValue.serverTimestamp(),
                "schemaVersion" to SCHEMA_VERSION,
            ),
        )
        batch.set(
            db.collection(Col.INVITES).document(code),
            mapOf("groupId" to ref.id, "groupName" to cleanName, "createdBy" to uid),
        )
        failures.watch(WriteKind.GROUP, batch.commit())
        return ref.id
    }

    override suspend fun previewInvite(code: String): Outcome<InvitePreview> {
        if (!connectivity.isOnline.value) return Outcome.Failure(DataError.OFFLINE)
        return try {
            val snap = withTimeout(NETWORK_TIMEOUT_MS) {
                db.collection(Col.INVITES).document(code).get(Source.SERVER).await()
            }
            val groupId = snap.getString("groupId")
            if (!snap.exists() || groupId == null) {
                Outcome.Failure(DataError.NOT_FOUND)
            } else {
                Outcome.Success(InvitePreview(code, groupId, snap.getString("groupName") ?: ""))
            }
        } catch (e: Exception) {
            Outcome.Failure(if (e is kotlinx.coroutines.TimeoutCancellationException) DataError.OFFLINE else e.toDataError())
        }
    }

    override suspend fun joinGroup(
        uid: String,
        name: String,
        photoUrl: String?,
        upiId: String?,
        avatar: Avatar?,
        invite: InvitePreview,
    ): Outcome<String> {
        if (!connectivity.isOnline.value) return Outcome.Failure(DataError.OFFLINE)
        val ref = groups.document(invite.groupId)
        return try {
            withTimeout(NETWORK_TIMEOUT_MS) {
                // Atomic: arrayUnion and a single map field, so simultaneous joins can't overwrite each other.
                ref.update(
                    FieldPath.of("memberIds"), FieldValue.arrayUnion(uid),
                    FieldPath.of("members", uid), memberEntry(name, photoUrl, upiId, avatar, joinedVia = invite.code),
                ).await()
            }
            Outcome.Success(invite.groupId)
        } catch (e: Exception) {
            val err = if (e is kotlinx.coroutines.TimeoutCancellationException) DataError.OFFLINE else e.toDataError()
            // A member's write fails the "non-member" join rule; tell them they're already in.
            if (err == DataError.PERMISSION_DENIED && isMember(invite.groupId, uid)) {
                Outcome.Failure(DataError.ALREADY_MEMBER)
            } else {
                Outcome.Failure(err)
            }
        }
    }

    private suspend fun isMember(groupId: String, uid: String): Boolean = try {
        val snap = groups.document(groupId).get(Source.SERVER).await()
        (snap.get("memberIds") as? List<*>)?.contains(uid) == true
    } catch (_: Exception) {
        false
    }

    override fun renameGroup(group: Group, newName: String) {
        val clean = Validation.cleanName(newName)
        val batch = db.batch()
        batch.update(groups.document(group.id), "name", clean)
        if (group.inviteCode.isNotEmpty()) {
            batch.update(db.collection(Col.INVITES).document(group.inviteCode), "groupName", clean)
        }
        failures.watch(WriteKind.GROUP, batch.commit())
    }

    override fun leaveGroup(groupId: String, uid: String) {
        failures.watch(WriteKind.GROUP, groups.document(groupId).update("memberIds", FieldValue.arrayRemove(uid)))
    }

    override fun removeMember(groupId: String, uid: String) {
        failures.watch(WriteKind.GROUP, groups.document(groupId).update("memberIds", FieldValue.arrayRemove(uid)))
    }

    override suspend fun deleteGroup(group: Group): Outcome<Unit> {
        if (!connectivity.isOnline.value) return Outcome.Failure(DataError.OFFLINE)
        val ref = groups.document(group.id)
        return try {
            // Children first, group last: if this stops halfway the group still exists
            // and the creator can run it again. Each pass re-reads from the server.
            // Marking it first lets the rules allow clearing the activity log and
            // deleting expenses without logging each one. Safe to repeat on a retry.
            ref.update("deleting", true).await()
            deleteAll(ref.collection(Col.EXPENSES))
            deleteAll(ref.collection(Col.SETTLEMENTS))
            deleteAll(ref.collection(Col.ACTIVITY))
            deleteAll(ref.collection(Col.RECURRING))
            if (group.inviteCode.isNotEmpty()) {
                val invite = db.collection(Col.INVITES).document(group.inviteCode)
                if (invite.get(Source.SERVER).await().exists()) invite.delete().await()
            }
            ref.delete().await()
            Outcome.Success(Unit)
        } catch (e: Exception) {
            Outcome.Failure(e.toDataError())
        }
    }

    private suspend fun deleteAll(collection: com.google.firebase.firestore.CollectionReference) {
        while (true) {
            val page = collection.limit(BATCH_LIMIT.toLong()).get(Source.SERVER).await()
            if (page.isEmpty) return
            val batch = db.batch()
            page.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    private companion object {
        /** Firestore allows 500 writes per batch; stay well inside it. */
        const val BATCH_LIMIT = 400
        const val NETWORK_TIMEOUT_MS = 15_000L
    }
}
