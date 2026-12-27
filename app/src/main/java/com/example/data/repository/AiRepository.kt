package com.example.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.core.AppLanguage
import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AiMemoryItem
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchResult
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.model.AiStudyMode
import com.example.data.model.AiTaskItem
import com.example.data.model.AiToolCall
import com.example.tools.AiToolEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.Normalizer
import java.util.UUID
import java.util.concurrent.TimeUnit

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
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val relayUrlProvider: () -> String = { BuildConfig.LTB_AI_RELAY_URL },
    private val userApiKeyProvider: () -> String = { "" },
    private val persistedRouteProvider: () -> String = { "" },
    private val onRoutePersisted: (String) -> Unit = {}
) {
    private val relayClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val relayImageClient by lazy {
        relayClient.newBuilder()
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val directGeminiClient by lazy {
        DirectGeminiClient(
            persistedRouteProvider = persistedRouteProvider,
            onRoutePersisted = onRoutePersisted
        )
    }

    private fun resolveUserApiKey(): String? {
        val candidate = normalizeGeminiApiKey(userApiKeyProvider())
        return candidate.takeIf { isValidGeminiApiKeyFormat(it) }
    }

    private fun resolveRelayUrl(): String? {
        val candidate = relayUrlProvider().trim().ifBlank { BuildConfig.LTB_AI_RELAY_URL.trim() }
        return if (candidate.startsWith("https://", ignoreCase = true) && candidate.length > 10) {
            candidate
        } else {
            null
        }
    }

    private data class RelayTextOutcome(
        val text: String,
        val toolCalls: List<AiToolCall> = emptyList()
    )

    private suspend fun callRelayEndpoint(
        relayUrl: String,
        prompt: String,
        attachedImage: Bitmap?,
        audioBase64: String? = null,
        audioMimeType: String? = null,
        enableTools: Boolean = false
    ): RelayTextOutcome {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before using LTB AI.")
        val idToken = user.getIdToken(false).await().token
            ?: throw IllegalStateException("Unable to obtain Firebase Auth ID token.")

        val bodyJson = JSONObject().apply {
            put("prompt", prompt.take(16000))
            if (enableTools) {
                put("enableTools", true)
            }
            if (attachedImage != null) {
                val jpegBytes = withContext(Dispatchers.Default) {
                    val out = ByteArrayOutputStream()
                    attachedImage.compress(Bitmap.CompressFormat.JPEG, 80, out)
                    out.toByteArray()
                }
                put("imageBase64", Base64.encodeToString(jpegBytes, Base64.NO_WRAP))
                put("imageMimeType", "image/jpeg")
            }
            if (!audioBase64.isNullOrBlank()) {
                put("audioBase64", audioBase64)
                put("audioMimeType", audioMimeType?.ifBlank { "audio/mpeg" } ?: "audio/mpeg")
            }
        }

        val requestBody = bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(relayUrl)
            .addHeader("Authorization", "Bearer $idToken")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()

        return withContext(Dispatchers.IO) {
            relayClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
                val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
                if (!response.isSuccessful) {
                    val errMsg = parsed?.optString("error").orEmpty()
                        .ifBlank { "LTB AI relay HTTP ${response.code}" }
                    throw IllegalStateException(errMsg)
                }
                val parsedToolCalls = mutableListOf<AiToolCall>()
                val toolCallsArray = parsed?.optJSONArray("toolCalls")
                if (toolCallsArray != null) {
                    for (i in 0 until toolCallsArray.length()) {
                        val obj = toolCallsArray.optJSONObject(i) ?: continue
                        val name = obj.optString("name").trim()
                        if (name.isEmpty()) continue
                        val argsObj = obj.optJSONObject("args")
                        val argsMap = mutableMapOf<String, String>()
                        if (argsObj != null) {
                            val keys = argsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = argsObj.opt(k)
                                if (v != null && v != JSONObject.NULL) {
                                    argsMap[k] = v.toString()
                                }
                            }
                        }
                        parsedToolCalls.add(AiToolCall(name = name, args = argsMap))
                    }
                }
                val text = parsed?.optString("text").orEmpty().trim()
                if (text.isBlank() && parsedToolCalls.isEmpty()) {
                    throw IllegalStateException("LTB AI relay returned an empty response.")
                }
                RelayTextOutcome(
                    text = text.ifBlank { "Action LTB AI préparée et ajoutée à ton suivi." },
                    toolCalls = parsedToolCalls
                )
            }
        }
    }

    private suspend fun callRelayImageEndpoint(
        relayUrl: String,
        prompt: String,
        attachedImage: Bitmap?
    ): GeneratedImageResult {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before using LTB AI.")
        val idToken = user.getIdToken(false).await().token
            ?: throw IllegalStateException("Unable to obtain Firebase Auth ID token.")

        val bodyJson = JSONObject().apply {
            put("mode", "image")
            put("prompt", prompt.take(4000))
            if (attachedImage != null) {
                val jpegBytes = withContext(Dispatchers.Default) {
                    val out = ByteArrayOutputStream()
                    attachedImage.compress(Bitmap.CompressFormat.JPEG, 80, out)
                    out.toByteArray()
                }
                put("imageBase64", Base64.encodeToString(jpegBytes, Base64.NO_WRAP))
                put("imageMimeType", "image/jpeg")
            }
        }

        val requestBody = bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(relayUrl)
            .addHeader("Authorization", "Bearer $idToken")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()

        return withContext(Dispatchers.IO) {
            relayImageClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
                val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
                if (!response.isSuccessful) {
                    val errMsg = parsed?.optString("error").orEmpty()
                        .ifBlank { "LTB AI image relay HTTP ${response.code}" }
                    throw IllegalStateException(errMsg)
                }
                val b64 = parsed?.optString("imageBase64").orEmpty()
                if (b64.isBlank()) {
                    throw IllegalStateException("LTB AI relay did not return an image.")
                }
                val bmp = runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull() ?: throw IllegalStateException("Unable to decode generated image.")
                GeneratedImageResult(
                    bitmap = bmp,
                    caption = parsed?.optString("text").orEmpty().trim()
                )
            }
        }
    }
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
        preferFast: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        val first = if (preferFast) fallbackModel else primaryModel
        val second = if (preferFast) primaryModel else fallbackModel
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(first) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(second) }
    }

    private fun wrapAiException(e: Exception, language: AppLanguage): Exception {
        val raw = e.localizedMessage ?: e.message ?: "LTB AI error"
        val lower = raw.lowercase()
        return if ("app check" in lower || "token is invalid" in lower) {
            val hint = when (language) {
                AppLanguage.FR -> "Appuyez sur « Activer avec ma clé » ci-dessous (ou Profil → Clé LTB AI) et collez votre clé Google AI Studio (AQ... / AIza...)."
                AppLanguage.EN -> "Tap \"Activate with my key\" below (or Profile → LTB AI Key) and paste your Google AI Studio key (AQ... / AIza...)."
                AppLanguage.ES -> "Toca \"Activar con mi clave\" abajo (o Perfil → Clave LTB AI) y pega tu clave (AQ... / AIza...)."
                AppLanguage.PT -> "Toque em \"Ativar com a minha chave\" abaixo (ou Perfil → Chave LTB AI) e cole a sua chave (AQ... / AIza...)."
                AppLanguage.SG -> "Pusu « Zia clé LTB AI » na gbe ni wala na yâ ti Profil na zia clé ti mo (AQ... / AIza...)."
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

    suspend fun deleteMessage(
        session: AiSession,
        messageId: String,
        remainingLastSnippet: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/ai_messages/$messageId"
        return try {
            val batch = db.batch()
            val msgRef = db.collection("users").document(uid)
                .collection("ai_messages").document(messageId)
            val sessionRef = db.collection("users").document(uid)
                .collection("ai_sessions").document(session.id)
            batch.delete(msgRef)
            batch.update(
                sessionRef,
                mapOf(
                    "lastSnippet" to remainingLastSnippet.replace("\n", " ").take(300),
                    "messageCount" to (session.messageCount - 1L).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMemories(userId: String): Flow<List<AiMemoryItem>> = flow {
        val path = "users/$userId/ai_memories"
        emitAll(
            db.collection("users").document(userId).collection("ai_memories")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AiMemoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<AiMemoryItem> { it.persistence == "persistent" }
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

    suspend fun upsertMemory(
        memoryId: String? = null,
        title: String,
        content: String,
        category: String = "fact",
        persistence: String = "persistent"
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeCategory = if (category in setOf("preference", "fact", "project", "task")) category else "fact"
        val safePersistence = if (persistence in setOf("persistent", "temporary")) persistence else "persistent"
        val safeTitle = title.trim().ifBlank { "Mémoire LTB AI" }.take(100)
        val safeContent = content.trim().take(1000)
        if (safeContent.isEmpty()) return Result.failure(IllegalArgumentException("Memory content cannot be empty"))

        val targetId = memoryId?.takeIf { it.isNotBlank() }
            ?: "mem_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val ref = db.collection("users").document(uid).collection("ai_memories").document(targetId)
        return try {
            if (memoryId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "persistence" to safePersistence,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "persistence" to safePersistence,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (memoryId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("users").document(uid).collection("ai_memories").document(memoryId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    fun observeTasks(userId: String): Flow<List<AiTaskItem>> = flow {
        val path = "users/$userId/ai_tasks"
        emitAll(
            db.collection("users").document(userId).collection("ai_tasks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AiTaskItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun createTask(
        title: String,
        prompt: String,
        taskType: String = "analysis",
        requiresConfirmation: Boolean = false
    ): Result<AiTaskItem> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeType = if (taskType in setOf("pdf", "word", "excel", "research", "analysis")) taskType else "analysis"
        val safeTitle = title.trim().ifBlank { "Tâche LTB AI" }.take(120)
        val safePrompt = prompt.trim().take(4000)
        if (safePrompt.isEmpty()) return Result.failure(IllegalArgumentException("Task prompt cannot be empty"))

        val taskId = "tsk_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val initialStatus = if (requiresConfirmation) "needs_confirmation" else "pending"
        val ref = db.collection("users").document(uid).collection("ai_tasks").document(taskId)
        return try {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "prompt" to safePrompt,
                    "taskType" to safeType,
                    "status" to initialStatus,
                    "progress" to 0,
                    "resultSummary" to "",
                    "requiresConfirmation" to requiresConfirmation,
                    "confirmed" to !requiresConfirmation,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                AiTaskItem(
                    id = taskId,
                    userId = uid,
                    title = safeTitle,
                    prompt = safePrompt,
                    taskType = safeType,
                    status = initialStatus,
                    progress = 0,
                    resultSummary = "",
                    requiresConfirmation = requiresConfirmation,
                    confirmed = !requiresConfirmation
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String? = null,
        status: String? = null,
        progress: Int? = null,
        resultSummary: String? = null,
        outputFileName: String? = null,
        confirmed: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("users").document(uid).collection("ai_tasks").document(taskId)
        val updates = mutableMapOf<String, Any>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        title?.let { updates["title"] = it.trim().ifBlank { "Tâche LTB AI" }.take(120) }
        status?.takeIf { it in setOf("pending", "running", "paused", "completed", "failed", "needs_confirmation") }
            ?.let { updates["status"] = it }
        progress?.let { updates["progress"] = AiToolEngine.validateTaskProgress(it) }
        resultSummary?.let { updates["resultSummary"] = it.take(4000) }
        outputFileName?.takeIf { it.isNotBlank() }?.let { updates["outputFileName"] = it.take(200) }
        confirmed?.let { updates["confirmed"] = it }

        return try {
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("users").document(uid).collection("ai_tasks").document(taskId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun streamAssistantTurn(
        session: AiSession,
        historyMessages: List<AiMessage>,
        userPrompt: String,
        language: AppLanguage,
        studyMode: AiStudyMode = AiStudyMode.COACH,
        learnerLevel: String? = null,
        attachmentType: String = "none",
        attachmentName: String? = null,
        attachedImage: Bitmap? = null,
        documentTextContext: String? = null,
        memoryContext: String = "",
        onToolCalls: (List<AiToolCall>) -> Unit = {},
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

        @Suppress("UNCHECKED_CAST")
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

        // Start Firestore write immediately so the local snapshot updates right away, without stalling AI inference
        val userMsgTask = db.collection("users").document(uid)
            .collection("ai_messages").document(userMsgId)
            .set(userMsgPayload)

        val systemInstruction = DirectGeminiClient.buildTutorSystemInstruction(
            language = language,
            studyMode = studyMode,
            learnerLevel = learnerLevel
        )

        val currentTurnText = buildString {
            if (!documentTextContext.isNullOrBlank()) {
                append("Attached document content (${attachmentName ?: "document"}):\n")
                append(documentTextContext.take(10000))
                append("\n\n")
            }
            append(cleanPrompt.ifBlank { "Analyze the attached content." })
        }

        val historyTurns = historyMessages.takeLast(10).map { msg ->
            ChatTurn(role = msg.role, text = msg.text)
        }

        val promptWithDoc = buildString {
            append(systemInstruction)
            append("\n\n")
            if (memoryContext.isNotBlank()) {
                append(memoryContext.take(2400))
                append("\n\n")
            }
            if (historyTurns.isNotEmpty()) {
                append("Recent conversation context:\n")
                historyTurns.takeLast(8).forEach { msg ->
                    val speaker = if (msg.role == "user") "User" else "LTB AI"
                    append("$speaker: ${msg.text.take(800)}\n")
                }
                append("\n")
            }
            append("User request: ")
            append(currentTurnText)
        }

        val effectiveSystemInstruction = if (memoryContext.isNotBlank()) {
            "$systemInstruction\n\n${memoryContext.take(2400)}"
        } else {
            systemInstruction
        }

        val detectedLocalTools = AiToolEngine.detectLocalToolCalls(cleanPrompt)
        val userApiKey = resolveUserApiKey()
        val relayUrl = resolveRelayUrl()
        val replyText = try {
            coroutineScope {
                val saveUserDeferred = async {
                    try {
                        userMsgTask.await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.CREATE, "users/$uid/ai_messages/$userMsgId")
                    }
                }
                val (generated, remoteToolCalls) = if (userApiKey != null) {
                    directGeminiClient.generate(
                        apiKey = userApiKey,
                        systemInstruction = effectiveSystemInstruction,
                        history = historyTurns,
                        userPrompt = currentTurnText,
                        studyMode = studyMode,
                        attachedImage = attachedImage,
                        allowStreaming = true,
                        onChunk = { partial -> onChunk(partial.take(16000)) }
                    ).trim().take(16000) to emptyList()
                } else if (relayUrl != null) {
                    val outcome = callRelayEndpoint(
                        relayUrl = relayUrl,
                        prompt = promptWithDoc,
                        attachedImage = attachedImage,
                        enableTools = true
                    )
                    val relayed = outcome.text.trim().take(16000)
                    if (relayed.isNotEmpty()) onChunk(relayed)
                    relayed to outcome.toolCalls
                } else {
                    val inputContent = content {
                        if (attachedImage != null) {
                            image(attachedImage)
                        }
                        text(promptWithDoc)
                    }
                    val text = runWithFallback(preferFast = studyMode == AiStudyMode.FAST) { activeModel ->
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
                    text to emptyList()
                }
                val allTools = if (remoteToolCalls.isNotEmpty()) remoteToolCalls else detectedLocalTools
                if (allTools.isNotEmpty()) {
                    onToolCalls(allTools)
                }
                saveUserDeferred.await()
                generated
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
            val batch = db.batch()
            val modelRef = db.collection("users").document(uid)
                .collection("ai_messages").document(modelMsgId)
            val sessionRef = db.collection("users").document(uid)
                .collection("ai_sessions").document(session.id)
            batch.set(modelRef, modelPayload)
            batch.update(
                sessionRef,
                mapOf(
                    "title" to effectiveSessionTitle,
                    "lastSnippet" to replyText.replace("\n", " ").take(300),
                    "messageCount" to (session.messageCount + 2L).coerceAtMost(10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ai_messages/$modelMsgId")
        }

        return Result.success(replyText)
    }

    data class ImageTurnOutcome(
        val userMessageId: String,
        val modelMessageId: String,
        val bitmap: Bitmap,
        val caption: String
    )

    suspend fun generateImageTurn(
        session: AiSession,
        prompt: String,
        language: AppLanguage,
        inputImage: Bitmap? = null,
        inputImageName: String? = null
    ): Result<ImageTurnOutcome> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanPrompt = prompt.trim().take(4000)
        if (cleanPrompt.isEmpty() && inputImage == null) {
            return Result.failure(IllegalArgumentException("Describe the image you want to create."))
        }

        val effectiveSessionTitle = if (session.messageCount == 0L && cleanPrompt.isNotBlank()) {
            cleanPrompt.lineSequence().firstOrNull().orEmpty().take(48).ifBlank { session.title }
        } else {
            session.title
        }

        val userMsgId = "aim_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val modelMsgId = "aim_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val imageFileName = "ltb_img_${System.currentTimeMillis() % 100000}.jpg"

        val generated = try {
            val userApiKey = resolveUserApiKey()
            val relayUrl = resolveRelayUrl()
            when {
                userApiKey != null -> withTimeout(60_000L) {
                    directGeminiClient.generateImage(userApiKey, cleanPrompt, inputImage)
                }
                relayUrl != null -> withTimeout(60_000L) {
                    callRelayImageEndpoint(relayUrl, cleanPrompt, inputImage)
                }
                else -> withTimeout(60_000L) {
                    val response = if (inputImage != null) {
                        imageModel.generateContent(content {
                            image(inputImage)
                            text(cleanPrompt)
                        })
                    } else {
                        imageModel.generateContent(cleanPrompt)
                    }
                    val bmp = response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()?.image
                        ?: throw IllegalStateException("No image was returned by the model.")
                    GeneratedImageResult(bitmap = bmp, caption = response.text.orEmpty().trim())
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            return Result.failure(Exception("La génération d'image a expiré (60 s). Réessayez."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            return Result.failure(wrapAiException(e, language))
        }

        val captionText = generated.caption.ifBlank {
            when (language) {
                AppLanguage.FR -> "Voici l'image générée pour : $cleanPrompt"
                AppLanguage.EN -> "Here is the generated image for: $cleanPrompt"
                AppLanguage.ES -> "Aquí tienes la imagen generada para: $cleanPrompt"
                AppLanguage.PT -> "Aqui está a imagem gerada para: $cleanPrompt"
                AppLanguage.SG -> "Bâa foto so mbi leke ndali ti: $cleanPrompt"
            }
        }.take(4000)

        try {
            @Suppress("UNCHECKED_CAST")
            val userMsgPayload = mapOf(
                "userId" to uid,
                "sessionId" to session.id,
                "sessionTitle" to effectiveSessionTitle,
                "role" to "user",
                "text" to cleanPrompt.ifBlank { "Image" },
                "attachmentName" to inputImageName?.take(200),
                "attachmentType" to "image",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val modelPayload = mapOf(
                "userId" to uid,
                "sessionId" to session.id,
                "sessionTitle" to effectiveSessionTitle,
                "role" to "model",
                "text" to captionText,
                "attachmentName" to imageFileName,
                "attachmentType" to "image",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
                .collection("ai_messages").document(userMsgId)
            val modelRef = db.collection("users").document(uid)
                .collection("ai_messages").document(modelMsgId)
            val sessionRef = db.collection("users").document(uid)
                .collection("ai_sessions").document(session.id)
            batch.set(userRef, userMsgPayload)
            batch.set(modelRef, modelPayload)
            batch.update(
                sessionRef,
                mapOf(
                    "title" to effectiveSessionTitle,
                    "lastSnippet" to captionText.replace("\n", " ").take(300),
                    "messageCount" to (session.messageCount + 2L).coerceAtMost(10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ai_messages/$modelMsgId")
        }

        return Result.success(
            ImageTurnOutcome(
                userMessageId = userMsgId,
                modelMessageId = modelMsgId,
                bitmap = generated.bitmap,
                caption = captionText
            )
        )
    }

    suspend fun generateQuickAiText(
        prompt: String,
        language: AppLanguage,
        attachedImage: Bitmap? = null,
        audioBase64: String? = null,
        audioMimeType: String? = null
    ): Result<String> {
        return try {
            val systemInstruction = DirectGeminiClient.buildTutorSystemInstruction(
                language = language,
                studyMode = AiStudyMode.FAST
            )
            val fullPrompt = "$systemInstruction\n\n$prompt"
            val userApiKey = resolveUserApiKey()
            val relayUrl = resolveRelayUrl()
            val text = if (userApiKey != null) {
                directGeminiClient.generate(
                    apiKey = userApiKey,
                    systemInstruction = systemInstruction,
                    history = emptyList(),
                    userPrompt = prompt,
                    studyMode = AiStudyMode.FAST,
                    attachedImage = attachedImage,
                    audioBase64 = audioBase64,
                    audioMimeType = audioMimeType,
                    allowStreaming = false
                )
            } else if (relayUrl != null) {
                callRelayEndpoint(relayUrl, fullPrompt, attachedImage, audioBase64, audioMimeType).text
            } else {
                val response = runWithFallback(preferFast = true) { activeModel ->
                    if (attachedImage != null || !audioBase64.isNullOrBlank()) {
                        activeModel.generateContent(content {
                            if (attachedImage != null) image(attachedImage)
                            text(fullPrompt)
                        })
                    } else {
                        activeModel.generateContent(fullPrompt)
                    }
                }
                response.text?.trim()
            }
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
