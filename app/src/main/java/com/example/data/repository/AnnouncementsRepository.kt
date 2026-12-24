package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AnnouncementCategory
import com.example.data.model.SchoolAnnouncement
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AnnouncementsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing announcements.")
    }

    fun observeAnnouncements(currentUserId: String): Flow<List<SchoolAnnouncement>> = flow {
        val path = "announcements"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SchoolAnnouncement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<SchoolAnnouncement> { it.pinned }
                            .thenByDescending { it.verifiedOfficial }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishAnnouncement(
        authorName: String,
        authorRole: String,
        title: String,
        body: String,
        category: AnnouncementCategory,
        targetClass: String,
        pinned: Boolean
    ): Result<String> {
        val path = "announcements"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(3000)
            require(cleanTitle.isNotEmpty()) { "Titre obligatoire." }
            require(cleanBody.isNotEmpty()) { "Contenu obligatoire." }

            val cleanAuthorName = authorName.trim().ifBlank { "Membre LTB" }.take(80)
            val cleanAuthorRole = authorRole.trim().ifBlank { "Élève" }.take(40)
            val cleanTargetClass = targetClass.trim().ifBlank { "Toutes classes" }.take(60)
            val docId = "ann_${UUID.randomUUID().toString().replace("-", "").take(20)}"

            // verifiedOfficial is always false on client create so only Firebase Admin/Console can certify official school notices
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to cleanAuthorName,
                "authorRole" to cleanAuthorRole,
                "title" to cleanTitle,
                "body" to cleanBody,
                "category" to category.storageKey,
                "targetClass" to cleanTargetClass,
                "pinned" to pinned,
                "verifiedOfficial" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(path).document(docId).set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePin(announcementId: String, pinned: Boolean): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
