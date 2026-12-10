package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.BuildConfig
import com.example.core.AppLanguage
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchResult
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.text.Normalizer
import java.util.UUID

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun wrapAiException(e: Exception, language: AppLanguage): Exception {
        val raw = e.localizedMessage ?: e.message ?: "LTB AI error"
        val lower = raw.lowercase()
        return if (BuildConfig.DEBUG && ("app check" in lower || "token is invalid" in lower)) {
            val hint = when (language) {
                AppLanguage.FR -> "Cet APK Debug n'a pas le jeton App Check de l'émulateur. Compilez l'APK Release (app-release.apk) qui active reCAPTCHA Enterprise automatiquement."
                AppLanguage.EN -> "This Debug APK lacks the emulator App Check token. Build the Release APK (app-release.apk) which enables reCAPTCHA Enterprise automatically."
                AppLanguage.ES -> "Este APK Debug no tiene el token de App Check del emulador. Compila el APK Release (app-release.apk) con reCAPTCHA Enterprise."
                AppLanguage.PT -> "Este APK Debug não tem o token App Check do emulador. Compile o APK Release (app-release.apk) com reCAPTCHA Enterprise."
                AppLanguage.SG -> "APK Debug so ayeke na token ti App Check ape. Sâra APK Release (app-release.apk)."
            }
            Exception("$raw\n\n$hint", e)
        } else {
            e
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before using LTB AI.")
    }

    fun observeSessions(userId: String): Flow<List<AiSession>> = flow {
        val path = "users/$userId/ai_sessions"
        emitAll(
            db.collection("users").document(userId).collection("ai_sessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AiSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<AiSession> { it.pinned }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllMessages(userId: String): Flow<List<AiMessage>> = flow {
        val path = "users/$userId/ai_messages"
        emitAll(
            db.collection("users").document(userId).collection("ai_messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AiMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(title: String): Result<String> {
        var path = "users/ai_sessions"
        return try {
            val uid = requireUserId()
            val sessionId = "ais_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val ref = db.collection("users").document(uid)
                .collection("ai_sessions").document(sessionId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Nouvelle session LTB AI" }.take(120),
                "lastSnippet" to "",
                "messageCount" to 0L,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinSession(session: AiSession): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/ai_sessions/${session.id}"
        return try {
            db.collection("users").document(uid)
                .collection("ai_sessions").document(session.id)
                .update(
                    mapOf(
                        "pinned" to !session.pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String, sessionMessages: List<AiMessage>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/ai_sessions/$sessionId"
        return try {
            for (msg in sessionMessages) {
                db.collection("users").document(uid)
                    .collection("ai_messages").document(msg.id)
                    .delete().await()
            }
            db.collection("users").document(uid)
                .collection("ai_sessions").document(sessionId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun streamAssistantTurn(
        session: AiSession,
        historyMessages: List<AiMessage>,
        userPrompt: String,
        language: AppLanguage,
        attachmentType: String = "none",
        attachmentName: String? = null,
        attachedImage: Bitmap? = null,
        documentTextContext: String? = null,
        onChunk: (String) -> Unit
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanPrompt = userPrompt.trim().take(16000)
        if (cleanPrompt.isEmpty() && attachedImage == null && documentTextContext.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Prompt cannot be empty"))
        }

        val effectiveSessionTitle = if (session.messageCount == 0L && cleanPrompt.isNotBlank()) {
            cleanPrompt.lineSequence().firstOrNull().orEmpty().take(48).ifBlank { session.title }
        } else {
            session.title
        }

        val userMsgId = "aim_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val userDisplayText = buildString {
            if (!attachmentName.isNullOrBlank()) {
                append("[$attachmentName]\n")
            }
            append(cleanPrompt)
        }.take(16000)

        try {
            val userMsgPayload = mapOf(
                "userId" to uid,
                "sessionId" to session.id,
                "sessionTitle" to effectiveSessionTitle,
                "role" to "user",
                "text" to userDisplayText,
                "attachmentName" to attachmentName?.take(200),
                "attachmentType" to attachmentType,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("users").document(uid)
                .collection("ai_messages").document(userMsgId)
                .set(userMsgPayload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/ai_messages/$userMsgId")
            return Result.failure(e)
        }

        val systemInstruction = """
            You are LTB AI, an intelligent, encouraging, pedagogical assistant integrated into LTB Messenger.
            Respond primarily in ${language.aiLanguageName} unless the user explicitly asks to translate into another language.
            Support students and general users clearly: explain lessons step by step, solve math problems showing clear steps,
            summarize documents accurately, correct grammar constructively, and generate structured exam practice when asked.
        """.trimIndent()

        val promptWithDoc = buildString {
            append(systemInstruction)
            append("\n\n")
            if (historyMessages.isNotEmpty()) {
                append("Recent conversation context:\n")
                historyMessages.takeLast(8).forEach { msg ->
                    val speaker = if (msg.role == "user") "User" else "LTB AI"
                    append("$speaker: ${msg.text.take(800)}\n")
                }
                append("\n")
            }
            if (!documentTextContext.isNullOrBlank()) {
                append("Attached document content (${attachmentName ?: "document"}):\n")
                append(documentTextContext.take(10000))
                append("\n\n")
            }
            append("User request: ")
            append(cleanPrompt.ifBlank { "Analyze the attached content." })
        }

        val inputContent = content {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(promptWithDoc)
        }

        val replyText = try {
            runWithFallback { activeModel ->
                val accumulated = StringBuilder()
                activeModel.generateContentStream(inputContent).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString().trim().take(16000)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "LTB AI timed out", e)
            return Result.failure(Exception("LTB AI timed out after fallback attempt. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "LTB AI inference failed", e)
            return Result.failure(wrapAiException(e, language))
        }

        if (replyText.isBlank()) {
            return Result.failure(IllegalStateException("LTB AI returned an empty response."))
        }

        val modelMsgId = "aim_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        try {
            val modelPayload = mapOf(
                "userId" to uid,
                "sessionId" to session.id,
                "sessionTitle" to effectiveSessionTitle,
                "role" to "model",
                "text" to replyText,
                "attachmentType" to if (attachmentType == "math") "math" else "none",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("ai_messages").document(modelMsgId)
                .set(modelPayload).await()

            db.collection("users").document(uid)
                .collection("ai_sessions").document(session.id)
                .update(
                    mapOf(
                        "title" to effectiveSessionTitle,
                        "lastSnippet" to replyText.replace("\n", " ").take(300),
                        "messageCount" to (session.messageCount + 2L).coerceAtMost(10000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ai_messages/$modelMsgId")
        }

        return Result.success(replyText)
    }

    suspend fun generateQuickAiText(
        prompt: String,
        language: AppLanguage,
        attachedImage: Bitmap? = null
    ): Result<String> {
        return try {
            val fullPrompt = "Respond in ${language.aiLanguageName}.\n\n$prompt"
            val response = runWithFallback { activeModel ->
                if (attachedImage != null) {
                    activeModel.generateContent(content {
                        image(attachedImage)
                        text(fullPrompt)
                    })
                } else {
                    activeModel.generateContent(fullPrompt)
                }
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("LTB AI returned an empty response."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quick AI generation timed out", e)
            Result.failure(Exception("LTB AI timed out after fallback attempt."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quick AI generation failed", e)
            Result.failure(wrapAiException(e, language))
        }
    }

    companion object {
        private fun normalizeForSearch(input: String): String {
            val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
            return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
        }

        fun searchHistory(
            allMessages: List<AiMessage>,
            sessions: List<AiSession>,
            query: AiSearchQuery
        ): List<AiSearchResult> {
            val sessionTitles = sessions.associate { it.id to it.title }
            val nowMs = System.currentTimeMillis()
            val cutoffMs = when (query.dateFilter) {
                AiSearchDateFilter.ALL -> 0L
                AiSearchDateFilter.TODAY -> nowMs - 24L * 60L * 60L * 1000L
                AiSearchDateFilter.LAST_7_DAYS -> nowMs - 7L * 24L * 60L * 60L * 1000L
                AiSearchDateFilter.LAST_30_DAYS -> nowMs - 30L * 24L * 60L * 60L * 1000L
            }

            val rawTerms = query.keywords.trim()
                .split(Regex("\\s+"))
                .map { normalizeForSearch(it) }
                .filter { it.isNotBlank() }

            return allMessages.mapNotNull { msg ->
                when (query.roleFilter) {
                    AiSearchRoleFilter.USER -> if (msg.role != "user") return@mapNotNull null
                    AiSearchRoleFilter.MODEL -> if (msg.role != "model") return@mapNotNull null
                    AiSearchRoleFilter.ALL -> Unit
                }

                when (query.typeFilter) {
                    AiSearchTypeFilter.IMAGE -> if (msg.attachmentType != "image") return@mapNotNull null
                    AiSearchTypeFilter.DOCS -> if (msg.attachmentType != "pdf" && msg.attachmentType != "document") return@mapNotNull null
                    AiSearchTypeFilter.MATH -> {
                        val isMath = msg.attachmentType == "math" ||
                            msg.text.contains("=") ||
                            msg.text.contains("```") ||
                            msg.text.contains("√")
                        if (!isMath) return@mapNotNull null
                    }
                    AiSearchTypeFilter.ALL -> Unit
                }

                if (cutoffMs > 0L) {
                    val msgMs = msg.createdAt?.toDate()?.time ?: nowMs
                    if (msgMs < cutoffMs) return@mapNotNull null
                }

                val sessionTitle = sessionTitles[msg.sessionId] ?: msg.sessionTitle
                val normalizedBody = normalizeForSearch(msg.text)
                val normalizedTitle = normalizeForSearch(sessionTitle)
                val normalizedAttach = normalizeForSearch(msg.attachmentName.orEmpty())

                var score = 1
                if (rawTerms.isNotEmpty()) {
                    for (term in rawTerms) {
                        val inBody = normalizedBody.contains(term)
                        val inTitle = normalizedTitle.contains(term)
                        val inAttach = normalizedAttach.contains(term)
                        if (!inBody && !inTitle && !inAttach) {
                            return@mapNotNull null
                        }
                        if (inTitle) score += 3
                        if (inAttach) score += 2
                        if (inBody) score += 2
                    }
                }

                val snippet = extractSnippet(msg.text, query.keywords.trim())
                AiSearchResult(
                    message = msg,
                    sessionTitle = sessionTitle.ifBlank { "LTB AI" },
                    snippet = snippet,
                    score = score
                )
            }.sortedWith(
                compareByDescending<AiSearchResult> { it.score }
                    .thenByDescending { it.message.createdAt ?: Timestamp(0, 0) }
            )
        }

        private fun extractSnippet(text: String, keywords: String): String {
            val clean = text.replace("\n", " ").trim()
            if (clean.length <= 160) return clean
            val firstTerm = keywords.split(Regex("\\s+")).firstOrNull { it.isNotBlank() }
                ?: return clean.take(160) + "…"
            val idx = normalizeForSearch(clean).indexOf(normalizeForSearch(firstTerm))
            if (idx < 0) return clean.take(160) + "…"
            val start = (idx - 45).coerceAtLeast(0)
            val end = (start + 160).coerceAtMost(clean.length)
            return buildString {
                if (start > 0) append("…")
                append(clean.substring(start, end))
                if (end < clean.length) append("…")
            }
        }
    }
}
