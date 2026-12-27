package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observePrivateProfile(userId: String): Flow<PrivateUserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        PrivateUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicProfile(userId: String): Flow<PublicUserProfile?> = flow {
        val path = "public_profiles/$userId"
        emitAll(
            db.collection("public_profiles").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        PublicUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDiscoverableProfiles(currentUserId: String): Flow<List<PublicUserProfile>> = flow {
        val path = "public_profiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("discoverable", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PublicUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.userId != currentUserId }
                        .sortedBy { it.displayName.lowercase() }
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

    fun observeChats(currentUserId: String): Flow<List<ChatConversation>> = flow {
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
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

    fun observeChat(chatId: String, currentUserId: String): Flow<ChatConversation?> = flow {
        val path = "chats/$chatId"
        emitAll(
            db.collection("chats").document(chatId)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        ChatConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(chatId: String, currentUserId: String): Flow<List<ChatMessage>> = flow {
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { currentUserId !in it.deletedFor }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun createOrOpenDirectChat(
        currentUser: PrivateUserProfile,
        peer: PublicUserProfile
    ): Result<String> {
        var docPath = "chats"
        return try {
            val uid = requireUserId()
            val isSelfChat = peer.userId == uid
            val deterministicId = if (isSelfChat) {
                "notes_${uid.take(64)}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            } else {
                val sortedIds = listOf(uid, peer.userId).sorted()
                "dm_${sortedIds[0].take(48)}_${sortedIds[1].take(48)}"
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            }
            val memberUids = if (isSelfChat) listOf(uid) else listOf(uid, peer.userId).sorted()
            val memberNames = if (isSelfChat) {
                mapOf(uid to currentUser.displayName.ifBlank { "Mes notes" })
            } else {
                mapOf(
                    uid to currentUser.displayName.ifBlank { "Moi" },
                    peer.userId to peer.displayName.ifBlank { "Contact" }
                )
            }
            val chatRef = db.collection("chats").document(deterministicId)
            docPath = chatRef.path
            val existing = runCatching { chatRef.get().await() }.getOrNull()
            if (existing == null || !existing.exists()) {
                val payload = mapOf(
                    "title" to (if (isSelfChat) "Mes notes personnelles" else peer.displayName.ifBlank { "Discussion" }).take(100),
                    "group" to false,
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "memberNames" to memberNames,
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(payload).await()
            }
            Result.success(deterministicId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentUser: PrivateUserProfile,
        groupTitle: String,
        members: List<PublicUserProfile>
    ): Result<String> {
        var docPath = "chats"
        return try {
            val uid = requireUserId()
            val cleanTitle = groupTitle.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Group title must not be empty" }
            val memberUids = (listOf(uid) + members.map { it.userId }).distinct().take(50)
            val memberNames = buildMap {
                put(uid, currentUser.displayName.ifBlank { "Moi" })
                members.forEach { put(it.userId, it.displayName.ifBlank { "Membre" }) }
            }
            val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val chatRef = db.collection("chats").document(chatId)
            docPath = chatRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "group" to true,
                "createdBy" to uid,
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "lastMessageText" to "Groupe créé",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chatRef.set(payload).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatConversation,
        senderName: String,
        text: String,
        messageType: String = "text",
        attachmentName: String? = null,
        attachmentMime: String? = null,
        attachmentData: String? = null,
        durationMs: Long? = null,
        replyToMessageId: String? = null,
        replyToSenderName: String? = null,
        replyToText: String? = null,
        forwarded: Boolean = false
    ): Result<Unit> {
        val chatId = chat.id
        var docPath = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(4000)
            require(cleanText.isNotEmpty() || !attachmentName.isNullOrBlank()) {
                "Message text or attachment required"
            }
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val msgRef = db.collection("chats").document(chatId).collection("messages").document(msgId)
            docPath = msgRef.path

            val payload = mapOf(
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "Utilisateur" }.take(80),
                "text" to cleanText,
                "messageType" to messageType,
                "attachmentName" to attachmentName?.take(200),
                "attachmentMime" to attachmentMime?.take(120),
                "attachmentData" to attachmentData?.take(700000),
                "durationMs" to durationMs?.coerceIn(0L, 600000L),
                "replyToMessageId" to replyToMessageId?.take(128),
                "replyToSenderName" to replyToSenderName?.take(80),
                "replyToText" to replyToText?.take(240),
                "forwarded" to if (forwarded) true else null,
                "memberUids" to chat.memberUids,
                "deliveredTo" to listOf(uid),
                "readBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(payload).await()

            val preview = when (messageType) {
                "voice" -> "🎤 Note vocale"
                "image" -> "📷 Photo${if (cleanText.isNotEmpty()) ": $cleanText" else ""}"
                "video" -> "🎬 Vidéo${if (cleanText.isNotEmpty()) ": $cleanText" else ""}"
                "document" -> "📄 ${attachmentName ?: "Document"}"
                else -> cleanText
            }.take(500)

            db.collection("chats").document(chatId).update(
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ): Result<Unit> {
        val docPath = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val updated = HashMap(currentReactions)
            if (updated[uid] == emoji) {
                updated.remove(uid)
            } else {
                updated[uid] = emoji.take(12)
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "reactions" to updated,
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

    suspend fun editMessageText(
        chatId: String,
        messageId: String,
        newText: String,
        isLatest: Boolean
    ): Result<Unit> {
        val docPath = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            val cleanText = newText.trim().take(4000)
            require(cleanText.isNotEmpty()) { "Edited text cannot be empty" }
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to cleanText,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (isLatest) {
                runCatching {
                    db.collection("chats").document(chatId).update(
                        mapOf(
                            "lastMessageText" to cleanText.take(500),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun forwardMessage(
        targetChat: ChatConversation,
        senderName: String,
        original: ChatMessage
    ): Result<Unit> {
        return sendMessage(
            chat = targetChat,
            senderName = senderName,
            text = original.text,
            messageType = original.messageType,
            attachmentName = original.attachmentName,
            attachmentMime = original.attachmentMime,
            attachmentData = original.attachmentData,
            durationMs = original.durationMs,
            forwarded = true
        )
    }

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Presence update is best-effort
            Result.success(Unit)
        }
    }

    suspend fun updatePrivacySettings(
        userId: String,
        showOnlineStatus: Boolean,
        showLastSeen: Boolean,
        readReceiptsEnabled: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "showOnlineStatus" to showOnlineStatus,
                    "showLastSeen" to showLastSeen,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "showOnlineStatus" to showOnlineStatus,
                    "showLastSeen" to showLastSeen,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun markMessagesDeliveredAndRead(
        chatId: String,
        messages: List<ChatMessage>,
        currentUserId: String,
        sendReadReceipt: Boolean = true
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == currentUserId) { "Signed-in user mismatch" }
            val unread = messages.filter {
                it.senderId != uid &&
                    !it.deletedForEveryone &&
                    uid !in it.deletedFor &&
                    (!it.deliveredTo.contains(uid) || (sendReadReceipt && !it.readBy.contains(uid)))
            }
            if (unread.isEmpty()) return Result.success(Unit)

            for (msg in unread.take(25)) {
                val msgRef = db.collection("chats").document(chatId)
                    .collection("messages").document(msg.id)
                val newDelivered = (msg.deliveredTo + uid).distinct().take(50)
                val updates = mutableMapOf<String, Any>(
                    "deliveredTo" to newDelivered,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (sendReadReceipt) {
                    updates["readBy"] = (msg.readBy + uid).distinct().take(50)
                }
                msgRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForMe(chatId: String, messageId: String): Result<Unit> {
        val docPath = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deletedFor" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(
        chatId: String,
        messageId: String,
        isLatest: Boolean,
        deletedPreview: String
    ): Result<Unit> {
        val docPath = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            val updates = mapOf<String, Any>(
                "text" to "",
                "messageType" to "text",
                "deletedForEveryone" to true,
                "attachmentName" to FieldValue.delete(),
                "attachmentMime" to FieldValue.delete(),
                "attachmentData" to FieldValue.delete(),
                "durationMs" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(updates)
                .await()
            if (isLatest) {
                runCatching {
                    db.collection("chats").document(chatId).update(
                        mapOf(
                            "lastMessageText" to deletedPreview.take(500),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnMessage(chatId: String, messageId: String): Result<Unit> {
        val docPath = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        displayName: String,
        bio: String,
        roleLabel: String,
        photoUrl: String?,
        discoverable: Boolean,
        firstName: String = "",
        lastName: String = "",
        age: Int? = null,
        address: String = "",
        phone: String = "",
        className: String = "",
        studentId: String = "",
        schoolName: String = ""
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user update rejected" }
            val cleanFirst = firstName.trim().take(50)
            val cleanLast = lastName.trim().take(50)
            val derivedDisplay = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
            val cleanName = displayName.trim().ifBlank { derivedDisplay }.take(80)
            require(cleanName.isNotEmpty()) { "Display name required" }
            val cleanBio = bio.trim().take(240)
            val cleanRole = roleLabel.trim().take(60)
            val cleanAddress = address.trim().take(160)
            val cleanPhone = phone.trim().take(32)
            val cleanClass = className.trim().take(60)
            val cleanStudentId = studentId.trim().take(40)
            val cleanSchool = schoolName.trim().take(100)
            val validAge = age?.takeIf { it in 10..120 }

            val privateUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "firstName" to cleanFirst,
                "lastName" to cleanLast,
                "address" to cleanAddress,
                "phone" to cleanPhone,
                "className" to cleanClass,
                "studentId" to cleanStudentId,
                "schoolName" to cleanSchool,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (validAge != null) {
                privateUpdates["age"] = validAge
            } else {
                privateUpdates["age"] = FieldValue.delete()
            }
            if (photoUrl != null) {
                privateUpdates["photoUrl"] = photoUrl.take(500)
            }
            db.collection("users").document(uid).update(privateUpdates).await()

            val publicUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "searchName" to cleanName.lowercase(),
                "bio" to cleanBio,
                "roleLabel" to cleanRole,
                "className" to cleanClass,
                "schoolName" to cleanSchool,
                "discoverable" to discoverable,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoUrl != null) {
                publicUpdates["photoUrl"] = photoUrl.take(500)
            }
            db.collection("public_profiles").document(uid).update(publicUpdates).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun syncUserPreferences(
        userId: String,
        preferredLanguage: String,
        themeMode: String,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to preferredLanguage,
                    "themeMode" to themeMode,
                    "notificationsEnabled" to notificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }
    }
}
