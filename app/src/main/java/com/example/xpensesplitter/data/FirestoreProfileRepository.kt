package com.example.xpensesplitter.data

import com.example.xpensesplitter.di.ApplicationScope
import com.example.xpensesplitter.domain.Validation
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.UserProfile
import com.example.xpensesplitter.domain.repository.Live
import com.example.xpensesplitter.domain.repository.ProfileRepository
import com.example.xpensesplitter.domain.repository.WriteKind
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreProfileRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val failures: WriteFailureBus,
    @param:ApplicationScope private val scope: CoroutineScope,
) : ProfileRepository {

    override fun observeProfile(uid: String): Flow<Live<UserProfile>> =
        db.collection(Col.USERS).document(uid).live { it.toUserProfile() }

    override fun updateProfile(uid: String, name: String, upiId: String?, avatar: Avatar?) {
        val cleanName = Validation.cleanName(name)
        val cleanUpi = upiId?.trim()?.takeIf { it.isNotEmpty() }
        val user = auth.currentUser
        failures.watch(
            WriteKind.PROFILE,
            db.collection(Col.USERS).document(uid).set(
                mapOf(
                    "name" to cleanName,
                    "email" to user?.email,
                    "photoUrl" to user?.photoUrl?.toString(),
                    "upiId" to cleanUpi,
                    "avatar" to avatar?.encode(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            ),
        )
        user?.updateProfile(userProfileChangeRequest { displayName = cleanName })

        // Update my entry in every group I'm in, so other members see the new name.
        // Reads from the cache so it works offline; the writes queue until online.
        scope.launch {
            val snap = runCatching {
                db.collection(Col.GROUPS).whereArrayContains("memberIds", uid).get(Source.CACHE).await()
            }.getOrNull() ?: runCatching {
                db.collection(Col.GROUPS).whereArrayContains("memberIds", uid).get().await()
            }.getOrNull() ?: return@launch
            snap.documents.filter { it.toGroup() != null }.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        FieldPath.of("members", uid, "name"), cleanName,
                        FieldPath.of("members", uid, "upiId"), cleanUpi,
                        FieldPath.of("members", uid, "avatar"), avatar?.encode(),
                    )
                }
                failures.watch(WriteKind.PROFILE, batch.commit())
            }
        }
    }
}
