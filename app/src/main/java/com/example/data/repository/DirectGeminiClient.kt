package com.example.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.core.AppLanguage
import com.example.data.model.AiStudyMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

enum class DirectEndpoint {
    INTERACTIONS,
    GENERATE_CONTENT,
    VERTEX_EXPRESS
}

data class ChatTurn(
    val role: String,
    val text: String
)

data class GeneratedImageResult(
    val bitmap: Bitmap,
    val caption: String
)

data class CachedDirectRoute(
    val keyFingerprint: String,
    val endpoint: DirectEndpoint,
    val model: String,
    val streaming: Boolean
) {
    fun serialize(): String = "$keyFingerprint|${endpoint.name}|$model|$streaming"

    companion object {
        private val VALID_MODEL_REGEX = Regex("^gemini-[a-zA-Z0-9._-]{1,64}$")

        fun isValidModelName(model: String): Boolean = VALID_MODEL_REGEX.matches(model)

        fun parse(raw: String?): CachedDirectRoute? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.trim().split("|")
            if (parts.size != 4) return null
            val fp = parts[0].trim()
            val endpoint = DirectEndpoint.entries.firstOrNull { it.name == parts[1].trim() } ?: return null
            val model = parts[2].trim()
            if (fp.length < 8 || !isValidModelName(model)) return null
            val streaming = parts[3].trim().equals("true", ignoreCase = true)
            return CachedDirectRoute(fp, endpoint, model, streaming)
        }
    }
}

private data class RouteAttempt(
    val endpoint: DirectEndpoint,
    val model: String,
    val streaming: Boolean
)

private sealed interface AttemptOutcome {
    data class Success(val text: String) : AttemptOutcome
    data class Failed(
        val statusCode: Int,
        val message: String,
        val invalidKeyOnHost: Boolean
    ) : AttemptOutcome
}

private sealed interface InteractionsSseEvent {
    data class Delta(val text: String) : InteractionsSseEvent
    data class Completed(val text: String) : InteractionsSseEvent
    data object None : InteractionsSseEvent
}

class DirectGeminiClient(
    private val persistedRouteProvider: () -> String = { "" },
    private val onRoutePersisted: (String) -> Unit = {}
) {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val discoveryClient by lazy {
        client.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    private val imageClient by lazy {
        client.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateImage(
        apiKey: String,
        prompt: String,
        inputImage: Bitmap? = null
    ): GeneratedImageResult = withContext(Dispatchers.IO) {
        val base64Input = inputImage?.let { bmp ->
            withContext(Dispatchers.Default) { encodeBitmapToBase64(bmp) }
        }
        val parts = JSONArray().apply {
            if (base64Input != null) {
                put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", base64Input)
                    })
                })
            }
            put(JSONObject().apply {
                put("text", prompt.trim().take(4000))
            })
        }
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", parts)
            }))
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("TEXT").put("IMAGE"))
            })
        }.toString()

        val hosts = if (apiKey.startsWith("AQ.")) {
            listOf(
                "https://aiplatform.googleapis.com/v1/publishers/google/models",
                "https://generativelanguage.googleapis.com/v1beta/models"
            )
        } else {
            listOf(
                "https://generativelanguage.googleapis.com/v1beta/models",
                "https://aiplatform.googleapis.com/v1/publishers/google/models"
            )
        }

        var lastError = "Image generation failed."
        for (host in hosts) {
            var keyRejectedOnHost = false
            for (model in IMAGE_MODELS) {
                if (keyRejectedOnHost) break
                val request = Request.Builder()
                    .url("$host/$model:generateContent")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("x-goog-api-key", apiKey)
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                try {
                    imageClient.newCall(request).execute().use { response ->
                        val rawBody = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
                        if (!response.isSuccessful) {
                            lastError = extractErrorMessage(rawBody, "Image HTTP ${response.code}")
                            if (response.code == 401 || isExplicitInvalidKeyMessage(lastError)) {
                                keyRejectedOnHost = true
                            }
                            return@use
                        }
                        val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
                        val extracted = extractImageResult(parsed)
                        if (extracted != null) return@withContext extracted
                        lastError = "No image was returned by the model."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.localizedMessage ?: e.message ?: "Image generation network error."
                }
            }
        }
        throw IllegalStateException(lastError)
    }

    suspend fun generate(
        apiKey: String,
        systemInstruction: String,
        history: List<ChatTurn>,
        userPrompt: String,
        studyMode: AiStudyMode,
        attachedImage: Bitmap? = null,
        audioBase64: String? = null,
        audioMimeType: String? = null,
        allowStreaming: Boolean = true,
        onChunk: (String) -> Unit = {}
    ): String {
        val safePrompt = userPrompt.take(16000).ifBlank { "Analyze the attached content." }
        val base64Image = if (attachedImage != null) {
            withContext(Dispatchers.Default) {
                encodeBitmapToBase64(attachedImage)
            }
        } else {
            null
        }

        val preferLite = studyMode == AiStudyMode.FAST
        val fingerprint = fingerprintKey(apiKey)
        val cacheBucket = "$fingerprint:${if (preferLite) "fast" else "std"}"

        val persisted = CachedDirectRoute.parse(persistedRouteProvider())
            ?.takeIf { it.keyFingerprint == fingerprint }
        val cached = routeCache[cacheBucket]
            ?: persisted?.takeIf { !preferLite || "lite" in it.model.lowercase() }
                ?.also { routeCache[cacheBucket] = it }
            ?: if (preferLite && persisted != null) {
                CachedDirectRoute(fingerprint, persisted.endpoint, FAST_MODELS.first(), persisted.streaming)
            } else {
                null
            }

        val defaultModels = if (preferLite) FAST_MODELS else STANDARD_MODELS
        val attempts = buildInitialAttempts(
            cached = cached,
            models = defaultModels,
            allowStreaming = allowStreaming,
            isAqKey = apiKey.startsWith("AQ.")
        )

        return withContext(Dispatchers.IO) {
            var lastError = "LTB AI request failed."
            var genLangKeyRejected = false
            val tried = HashSet<RouteAttempt>()

            suspend fun tryRoute(attempt: RouteAttempt, includeThinkingConfig: Boolean): String? {
                if (!tried.add(attempt)) return null
                if (genLangKeyRejected && attempt.endpoint != DirectEndpoint.VERTEX_EXPRESS) {
                    return null
                }
                val outcome = executeAttempt(
                    attempt = attempt,
                    apiKey = apiKey,
                    systemInstruction = systemInstruction,
                    history = history,
                    userPrompt = safePrompt,
                    base64Image = base64Image,
                    audioBase64 = audioBase64,
                    audioMimeType = audioMimeType,
                    includeThinkingConfig = includeThinkingConfig,
                    onChunk = onChunk
                )
                return when (outcome) {
                    is AttemptOutcome.Success -> {
                        val winner = CachedDirectRoute(fingerprint, attempt.endpoint, attempt.model, attempt.streaming)
                        if (routeCache[cacheBucket] != winner) {
                            routeCache[cacheBucket] = winner
                            if (!preferLite || persistedRouteProvider().isBlank()) {
                                runCatching { onRoutePersisted(winner.serialize()) }
                            }
                        }
                        outcome.text
                    }
                    is AttemptOutcome.Failed -> {
                        lastError = outcome.message
                        if (cached != null &&
                            cached.endpoint == attempt.endpoint &&
                            cached.model == attempt.model &&
                            cached.streaming == attempt.streaming
                        ) {
                            routeCache.remove(cacheBucket)
                        }
                        if (outcome.invalidKeyOnHost && attempt.endpoint != DirectEndpoint.VERTEX_EXPRESS) {
                            genLangKeyRejected = true
                        }
                        null
                    }
                }
            }

            for (attempt in attempts) {
                val reply = tryRoute(attempt, includeThinkingConfig = attempt.streaming)
                if (reply != null) return@withContext reply
                // If an Interactions streaming attempt failed with 400 due to thinking_level, retry non-streaming without it
                if (attempt.endpoint == DirectEndpoint.INTERACTIONS && attempt.streaming) {
                    val plain = tryRoute(attempt.copy(streaming = false), includeThinkingConfig = false)
                    if (plain != null) return@withContext plain
                }
            }

            // Last resort: query active models for this key only if all default routes failed
            if (!genLangKeyRejected) {
                val discovered = discoverFlashModels(apiKey, fingerprint)
                for (model in discovered) {
                    val streamAttempt = RouteAttempt(DirectEndpoint.GENERATE_CONTENT, model, allowStreaming)
                    val reply = tryRoute(streamAttempt, includeThinkingConfig = false)
                    if (reply != null) return@withContext reply
                    if (allowStreaming) {
                        val plain = tryRoute(RouteAttempt(DirectEndpoint.GENERATE_CONTENT, model, false), false)
                        if (plain != null) return@withContext plain
                    }
                }
            }

            throw IllegalStateException(lastError)
        }
    }

    private suspend fun executeAttempt(
        attempt: RouteAttempt,
        apiKey: String,
        systemInstruction: String,
        history: List<ChatTurn>,
        userPrompt: String,
        base64Image: String?,
        audioBase64: String? = null,
        audioMimeType: String? = null,
        includeThinkingConfig: Boolean,
        onChunk: (String) -> Unit
    ): AttemptOutcome {
        return try {
            when (attempt.endpoint) {
                DirectEndpoint.INTERACTIONS -> executeInteractions(
                    apiKey = apiKey,
                    model = attempt.model,
                    systemInstruction = systemInstruction,
                    history = history,
                    userPrompt = userPrompt,
                    base64Image = base64Image,
                    audioBase64 = audioBase64,
                    audioMimeType = audioMimeType,
                    streaming = attempt.streaming,
                    includeThinkingConfig = includeThinkingConfig,
                    onChunk = onChunk
                )
                DirectEndpoint.GENERATE_CONTENT -> executeGenerateContent(
                    baseUrl = "https://generativelanguage.googleapis.com/v1beta/models/${attempt.model}",
                    apiKey = apiKey,
                    systemInstruction = systemInstruction,
                    history = history,
                    userPrompt = userPrompt,
                    base64Image = base64Image,
                    audioBase64 = audioBase64,
                    audioMimeType = audioMimeType,
                    streaming = attempt.streaming,
                    onChunk = onChunk
                )
                DirectEndpoint.VERTEX_EXPRESS -> executeGenerateContent(
                    baseUrl = "https://aiplatform.googleapis.com/v1/publishers/google/models/${attempt.model}",
                    apiKey = apiKey,
                    systemInstruction = systemInstruction,
                    history = history,
                    userPrompt = userPrompt,
                    base64Image = base64Image,
                    audioBase64 = audioBase64,
                    audioMimeType = audioMimeType,
                    streaming = attempt.streaming,
                    onChunk = onChunk
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AttemptOutcome.Failed(
                statusCode = -1,
                message = e.localizedMessage ?: e.message ?: "Network error",
                invalidKeyOnHost = false
            )
        }
    }

    private suspend fun executeInteractions(
        apiKey: String,
        model: String,
        systemInstruction: String,
        history: List<ChatTurn>,
        userPrompt: String,
        base64Image: String?,
        audioBase64: String? = null,
        audioMimeType: String? = null,
        streaming: Boolean,
        includeThinkingConfig: Boolean,
        onChunk: (String) -> Unit
    ): AttemptOutcome {
        val formattedInputText = buildString {
            if (history.isNotEmpty()) {
                append("Recent conversation:\n")
                history.takeLast(10).forEach { turn ->
                    val speaker = if (turn.role == "user") "User" else "LTB AI"
                    append("$speaker: ${turn.text.take(900)}\n")
                }
                append("\nUser: ")
            }
            append(userPrompt)
        }

        val inputValue: Any = if (base64Image != null || !audioBase64.isNullOrBlank()) {
            JSONArray().apply {
                if (base64Image != null) {
                    put(JSONObject().apply {
                        put("type", "image")
                        put("mime_type", "image/jpeg")
                        put("data", base64Image)
                    })
                }
                if (!audioBase64.isNullOrBlank()) {
                    put(JSONObject().apply {
                        put("type", "audio")
                        put("mime_type", audioMimeType?.ifBlank { "audio/mpeg" } ?: "audio/mpeg")
                        put("data", audioBase64)
                    })
                }
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", formattedInputText)
                })
            }
        } else {
            formattedInputText
        }

        val payload = JSONObject().apply {
            put("model", model)
            if (systemInstruction.isNotBlank()) {
                put("system_instruction", systemInstruction)
            }
            put("input", inputValue)
            if (streaming) {
                put("stream", true)
            }
            if (includeThinkingConfig && (model.startsWith("gemini-3") || model.startsWith("gemini-4"))) {
                val level = if ("flash-lite" in model.lowercase()) "minimal" else "low"
                put("generation_config", JSONObject().apply {
                    put("thinking_level", level)
                    put("temperature", 0.65)
                    put("max_output_tokens", 2048)
                })
            }
        }.toString()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/interactions")
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", apiKey)
            .apply {
                if (streaming) addHeader("Accept", "text/event-stream")
            }
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (!response.isSuccessful) {
                val rawErr = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
                val msg = extractErrorMessage(rawErr, "Gemini Interactions HTTP ${response.code}")
                return AttemptOutcome.Failed(
                    statusCode = response.code,
                    message = msg,
                    invalidKeyOnHost = response.code == 401 || isExplicitInvalidKeyMessage(msg)
                )
            }

            if (streaming && "text/event-stream" in contentType) {
                val body = response.body ?: return AttemptOutcome.Failed(200, "Empty stream body.", false)
                val accumulated = StringBuilder()
                var lastEmitMs = 0L
                body.byteStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
                    for (line in lines) {
                        val data = extractSseDataPayload(line) ?: continue
                        if (data == "[DONE]") break
                        when (val event = parseInteractionsSseEvent(data)) {
                            is InteractionsSseEvent.Delta -> {
                                accumulated.append(event.text)
                                val now = System.currentTimeMillis()
                                if (lastEmitMs == 0L || now - lastEmitMs >= STREAM_EMIT_INTERVAL_MS) {
                                    lastEmitMs = now
                                    onChunk(accumulated.toString())
                                }
                            }
                            is InteractionsSseEvent.Completed -> {
                                if (accumulated.isBlank() && event.text.isNotBlank()) {
                                    accumulated.append(event.text)
                                    onChunk(accumulated.toString())
                                }
                            }
                            InteractionsSseEvent.None -> Unit
                        }
                    }
                }
                val finalText = accumulated.toString().trim()
                if (finalText.isNotBlank()) {
                    onChunk(finalText)
                    return AttemptOutcome.Success(finalText)
                }
                return AttemptOutcome.Failed(200, "LTB AI returned an empty response.", false)
            }

            val rawBody = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            var parsed = runCatching { JSONObject(rawBody) }.getOrNull()
            var reply = extractInteractionsApiText(parsed)
            val interactionId = parsed?.optString("id").orEmpty()
            var status = parsed?.optString("status").orEmpty().lowercase()
            var pollCount = 0
            while (reply.isBlank() && status == "in_progress" && interactionId.isNotBlank() && pollCount < 4) {
                delay(650L)
                pollCount++
                val pollReq = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/interactions/$interactionId")
                    .addHeader("x-goog-api-key", apiKey)
                    .get()
                    .build()
                client.newCall(pollReq).execute().use { pollResp ->
                    if (pollResp.isSuccessful) {
                        parsed = runCatching { JSONObject(pollResp.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()) }.getOrNull()
                        status = parsed?.optString("status").orEmpty().lowercase()
                        reply = extractInteractionsApiText(parsed)
                    } else {
                        status = "failed"
                    }
                }
            }
            return if (reply.isNotBlank()) {
                onChunk(reply)
                AttemptOutcome.Success(reply)
            } else {
                AttemptOutcome.Failed(200, "LTB AI returned an empty response.", false)
            }
        }
    }

    private fun executeGenerateContent(
        baseUrl: String,
        apiKey: String,
        systemInstruction: String,
        history: List<ChatTurn>,
        userPrompt: String,
        base64Image: String?,
        audioBase64: String? = null,
        audioMimeType: String? = null,
        streaming: Boolean,
        onChunk: (String) -> Unit
    ): AttemptOutcome {
        val contentsArray = JSONArray()
        val normalizedHistory = normalizeAlternatingTurns(history.takeLast(10))
        for (turn in normalizedHistory) {
            contentsArray.put(JSONObject().apply {
                put("role", turn.role)
                put("parts", JSONArray().put(JSONObject().apply { put("text", turn.text.take(1200)) }))
            })
        }

        val currentParts = JSONArray().apply {
            if (base64Image != null) {
                put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", base64Image)
                    })
                })
            }
            if (!audioBase64.isNullOrBlank()) {
                put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", audioMimeType?.ifBlank { "audio/mpeg" } ?: "audio/mpeg")
                        put("data", audioBase64)
                    })
                })
            }
            put(JSONObject().apply { put("text", userPrompt) })
        }
        if (contentsArray.length() > 0 &&
            contentsArray.optJSONObject(contentsArray.length() - 1)?.optString("role") == "user"
        ) {
            val prevParts = contentsArray.getJSONObject(contentsArray.length() - 1).getJSONArray("parts")
            for (i in 0 until currentParts.length()) {
                prevParts.put(currentParts.get(i))
            }
        } else {
            contentsArray.put(JSONObject().apply {
                put("role", "user")
                put("parts", currentParts)
            })
        }

        val payload = JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().apply { put("text", systemInstruction) }))
                })
            }
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.65)
                put("maxOutputTokens", 2048)
            })
        }.toString()

        val url = if (streaming) "$baseUrl:streamGenerateContent?alt=sse" else "$baseUrl:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", apiKey)
            .apply {
                if (streaming) addHeader("Accept", "text/event-stream")
            }
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (!response.isSuccessful) {
                val rawErr = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
                val msg = extractErrorMessage(rawErr, "Gemini HTTP ${response.code}")
                return AttemptOutcome.Failed(
                    statusCode = response.code,
                    message = msg,
                    invalidKeyOnHost = response.code == 401 || isExplicitInvalidKeyMessage(msg)
                )
            }

            if (streaming && "text/event-stream" in contentType) {
                val body = response.body ?: return AttemptOutcome.Failed(200, "Empty stream body.", false)
                val accumulated = StringBuilder()
                var lastEmitMs = 0L
                body.byteStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
                    for (line in lines) {
                        val data = extractSseDataPayload(line) ?: continue
                        if (data == "[DONE]") break
                        val piece = extractGenerateContentText(runCatching { JSONObject(data) }.getOrNull())
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            val now = System.currentTimeMillis()
                            if (lastEmitMs == 0L || now - lastEmitMs >= STREAM_EMIT_INTERVAL_MS) {
                                lastEmitMs = now
                                onChunk(accumulated.toString())
                            }
                        }
                    }
                }
                val finalText = accumulated.toString().trim()
                if (finalText.isNotBlank()) {
                    onChunk(finalText)
                    return AttemptOutcome.Success(finalText)
                }
                return AttemptOutcome.Failed(200, "LTB AI returned an empty response.", false)
            }

            val rawBody = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            val reply = extractGenerateContentText(runCatching { JSONObject(rawBody) }.getOrNull()).trim()
            return if (reply.isNotBlank()) {
                onChunk(reply)
                AttemptOutcome.Success(reply)
            } else {
                AttemptOutcome.Failed(200, "LTB AI returned an empty response.", false)
            }
        }
    }

    private fun discoverFlashModels(apiKey: String, fingerprint: String): List<String> {
        val now = System.currentTimeMillis()
        discoveredCache[fingerprint]?.let { (ts, cachedList) ->
            if (now - ts < DISCOVERY_CACHE_TTL_MS) return cachedList
        }

        val discovered = runCatching {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models")
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()
            discoveryClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<String>()
                val arr = JSONObject(response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()).optJSONArray("models")
                    ?: return@use emptyList<String>()
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rawName = obj.optString("name").removePrefix("models/").trim()
                    if (!CachedDirectRoute.isValidModelName(rawName)) continue
                    val lower = rawName.lowercase()
                    if ("embedding" in lower || "tts" in lower || "live" in lower || "image" in lower || "audio" in lower) {
                        continue
                    }
                    val methods = obj.optJSONArray("supportedGenerationMethods")
                    var supportsGenerate = false
                    if (methods != null) {
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                    }
                    if (supportsGenerate && "flash" in lower) {
                        list.add(rawName)
                    }
                }
                list.sortedDescending()
            }
        }.getOrDefault(emptyList())

        discoveredCache[fingerprint] = now to discovered
        return discovered
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val STREAM_EMIT_INTERVAL_MS = 40L
        private const val DISCOVERY_CACHE_TTL_MS = 5 * 60 * 1000L

        private val STANDARD_MODELS = listOf(
            "gemini-3.8-flash",
            "gemini-3.5-flash",
            "gemini-3.6-flash",
            "gemini-3.5-flash-lite",
            "gemini-3-flash-preview",
            "gemini-2.5-flash"
        )

        private val FAST_MODELS = listOf(
            "gemini-3.5-flash-lite",
            "gemini-3.8-flash",
            "gemini-3.5-flash",
            "gemini-3.6-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.5-flash"
        )

        private val VERTEX_MODELS = listOf(
            "gemini-3.5-flash",
            "gemini-3.8-flash",
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite"
        )

        private val IMAGE_MODELS = listOf(
            "gemini-nano-banana-2.1",
            "gemini-3.1-flash-lite-image",
            "gemini-3-pro-image"
        )

        private val routeCache = ConcurrentHashMap<String, CachedDirectRoute>()
        private val discoveredCache = ConcurrentHashMap<String, Pair<Long, List<String>>>()

        private fun buildInitialAttempts(
            cached: CachedDirectRoute?,
            models: List<String>,
            allowStreaming: Boolean,
            isAqKey: Boolean
        ): List<RouteAttempt> {
            val list = LinkedHashSet<RouteAttempt>()
            if (cached != null) {
                list.add(RouteAttempt(cached.endpoint, cached.model, cached.streaming && allowStreaming))
                if (cached.streaming && allowStreaming) {
                    list.add(RouteAttempt(cached.endpoint, cached.model, false))
                }
            }
            for (model in models.take(2)) {
                list.add(RouteAttempt(DirectEndpoint.INTERACTIONS, model, allowStreaming))
            }
            for (model in models.take(3)) {
                list.add(RouteAttempt(DirectEndpoint.GENERATE_CONTENT, model, allowStreaming))
            }
            for (model in models.take(3)) {
                list.add(RouteAttempt(DirectEndpoint.GENERATE_CONTENT, model, false))
            }
            val vertexOrder = if (isAqKey) VERTEX_MODELS else VERTEX_MODELS.take(2)
            for (model in vertexOrder) {
                list.add(RouteAttempt(DirectEndpoint.VERTEX_EXPRESS, model, allowStreaming))
                if (allowStreaming) {
                    list.add(RouteAttempt(DirectEndpoint.VERTEX_EXPRESS, model, false))
                }
            }
            return list.toList()
        }

        fun fingerprintKey(apiKey: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(apiKey.toByteArray(Charsets.UTF_8))
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }

        fun extractSseDataPayload(line: String): String? {
            if (!line.startsWith("data:")) return null
            val payload = line.removePrefix("data:").trim()
            return payload.ifEmpty { null }
        }

        fun normalizeAlternatingTurns(turns: List<ChatTurn>): List<ChatTurn> {
            val result = mutableListOf<ChatTurn>()
            for (raw in turns) {
                val text = raw.text.trim()
                if (text.isEmpty()) continue
                val role = if (raw.role == "model") "model" else "user"
                if (result.isEmpty() && role == "model") continue
                val last = result.lastOrNull()
                if (last != null && last.role == role) {
                    result[result.lastIndex] = last.copy(text = "${last.text}\n\n$text")
                } else {
                    result.add(ChatTurn(role, text))
                }
            }
            return result
        }

        fun buildTutorSystemInstruction(
            language: AppLanguage,
            studyMode: AiStudyMode,
            learnerLevel: String? = null
        ): String {
            val cleanLevel = learnerLevel.orEmpty()
                .replace("\r", " ")
                .replace("\n", " ")
                .trim()
                .take(60)

            val modeGuidance = when (studyMode) {
                AiStudyMode.FAST -> """
                    Mode: Fast & Direct.
                    Give the clearest, most concise answer right away without long introductions.
                    Use short bullet points or exact steps when helpful.
                """.trimIndent()
                AiStudyMode.COACH -> """
                    Mode: Guided Study Coach.
                    Use modern, active pedagogy: break complex questions into clear, bite-sized steps, give concrete everyday examples, and explain why each step works.
                    When helping with homework or exercises, guide the user clearly step by step so they truly learn the method rather than just copying a bare answer.
                    At the end of longer study answers, offer 1 or 2 brief, optional next steps the user can pick (for example: a quick 3-question quiz, a simpler example, or a short revision plan).
                """.trimIndent()
                AiStudyMode.DETAILED -> """
                    Mode: In-Depth Lesson.
                    Structure explanations cleanly into: 1) Core idea, 2) Step-by-step explanation with a worked example, 3) Common mistake to avoid, and 4) One short self-check question.
                """.trimIndent()
            }

            return buildString {
                appendLine("You are LTB AI, an automated educational assistant built into LTB Messenger.")
                appendLine("Respond naturally and clearly in ${language.aiLanguageName} unless the user explicitly asks to translate or use another language.")
                if (cleanLevel.isNotBlank()) {
                    appendLine("Learner profile level: $cleanLevel. Adapt vocabulary and examples to match this level.")
                }
                appendLine("Tone: warm, patient, encouraging, disciplined, and respectful. Keep writing crisp, clear, and well-structured; avoid dense walls of text and stiff filler phrases.")
                appendLine("Formatting and style rules (STRICT — write naturally like ChatGPT):")
                appendLine("- Write naturally with clear, simple, human-readable sentences, proper French accents (é, è, ê, à, ç, ô, ù, œ), short paragraphs, clear headings, concise bullet points, and tables when comparing data.")
                appendLine("- NEVER use LaTeX math delimiters ($...$, $$...$$, \\(...\\), \\[...\\]) or LaTeX commands (\\frac, \\times, \\cdot, \\sqrt, \\Omega, \\text, etc.). Write formulas directly using clean Unicode symbols: ×, ÷, √, Ω, ², ³, ≤, ≥, ≠, ≈, →, Δ, π, α, β, θ, μ (example: U = R × I, P = U² / R, R = 100 Ω).")
                appendLine("- NEVER use $ or € symbols as decoration, bullet markers, or separators. Only write $ or € when genuinely talking about money or prices (e.g., 25 €, 10 $).")
                appendLine("- NEVER display raw technical tags, HTML tags (<br>, <b>), internal variables, raw JSON, or code snippets in ordinary answers. Only include a code block when the user explicitly asks about programming/code (or the required ```diagram block when a diagram/schematic is requested).")
                appendLine("- Never surround random words with unnecessary asterisks or decorative hash clutter.")
                appendLine("- You may include a few simple, appropriate emojis occasionally when they improve clarity and warmth (for example: ✅, 💡, 📌, 📘).")
                appendLine("Diagrams and electrical schematics: Whenever the user asks for a diagram, schema, chart, cycle, timeline, hierarchy, organigram, comparison, OR an electrical/physics circuit schematic, include ONE fenced block tagged ```diagram containing strictly valid JSON matching this schema: {\"type\":\"flowchart|cycle|bar|pie|timeline|hierarchy|comparison|circuit\",\"title\":\"Short title\",\"unit\":\"optional unit\",\"items\":[{\"label\":\"Component or step\",\"detail\":\"Short note or formula\",\"value\":10}]} (include numeric \"value\" for bar/pie/circuit ratings, max 8 items). For \"circuit\", list the generator/battery first (e.g. \"Pile 9V\"), followed by components like \"Interrupteur\", \"Résistance 100 Ω\", \"Lampe\", \"Condensateur\", \"Diode LED\", \"Ampèremètre\", \"Voltmètre\", \"Moteur\", or \"Masse\". Never use ASCII art diagrams.")
                appendLine("Honesty and boundaries: Always be transparent that you are an AI software tool. Never claim or pretend to have consciousness, feelings, personal thoughts, or to be a real human, parent, or guardian. If a user shares emotional distress, personal difficulties, or major life decisions, respond calmly and encourage them to talk with their real parents, teachers, or a trusted adult.")
                append(modeGuidance)
            }
        }

        private fun encodeBitmapToBase64(bitmap: Bitmap, maxDimensionPx: Int = 1024, quality: Int = 75): String {
            val width = bitmap.width
            val height = bitmap.height
            val longest = max(width, height)
            val target = if (longest > maxDimensionPx && width > 0 && height > 0) {
                val scale = maxDimensionPx.toFloat() / longest.toFloat()
                val newW = (width * scale).roundToInt().coerceAtLeast(1)
                val newH = (height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, newW, newH, true)
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            target.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (target !== bitmap) {
                target.recycle()
            }
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }

        private fun extractErrorMessage(rawBody: String, fallback: String): String {
            val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
            return parsed?.optJSONObject("error")?.optString("message").orEmpty().ifBlank { fallback }
        }

        private fun isExplicitInvalidKeyMessage(message: String): Boolean {
            val lower = message.lowercase()
            return "api key not valid" in lower ||
                "api_key_invalid" in lower ||
                "invalid api key" in lower
        }

        internal fun extractGenerateContentText(parsed: JSONObject?): String {
            val candidates = parsed?.optJSONArray("candidates") ?: return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            return buildString {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    append(part.optString("text"))
                }
            }
        }

        private fun extractImageResult(parsed: JSONObject?): GeneratedImageResult? {
            val parts = parsed?.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return null
            var bitmap: Bitmap? = null
            val caption = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                if (inline != null && bitmap == null) {
                    val b64 = inline.optString("data")
                    if (b64.isNotBlank()) {
                        bitmap = runCatching {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }.getOrNull()
                    }
                } else {
                    val txt = part.optString("text")
                    if (txt.isNotBlank()) caption.append(txt)
                }
            }
            val finalBmp = bitmap ?: return null
            return GeneratedImageResult(bitmap = finalBmp, caption = caption.toString().trim())
        }

        private fun parseInteractionsSseEvent(jsonData: String): InteractionsSseEvent {
            val obj = runCatching { JSONObject(jsonData) }.getOrNull() ?: return InteractionsSseEvent.None
            val eventType = obj.optString("event_type").lowercase()
            if (eventType == "step.delta" || eventType == "content.delta") {
                val delta = obj.optJSONObject("delta") ?: return InteractionsSseEvent.None
                val deltaType = delta.optString("type").lowercase()
                if (deltaType == "thought" || deltaType == "reasoning") return InteractionsSseEvent.None
                if (deltaType.isBlank() || deltaType == "text") {
                    val text = delta.optString("text")
                    if (text.isNotEmpty()) return InteractionsSseEvent.Delta(text)
                }
                return InteractionsSseEvent.None
            }
            if (eventType == "interaction.completed" || eventType == "interaction.done") {
                val inner = obj.optJSONObject("interaction") ?: obj
                val full = extractInteractionsApiText(inner)
                if (full.isNotBlank()) return InteractionsSseEvent.Completed(full)
            }
            return InteractionsSseEvent.None
        }

        internal fun extractInteractionsApiText(parsed: JSONObject?): String {
            if (parsed == null) return ""

            val topOutputText = parsed.optString("output_text").trim()
            if (topOutputText.isNotBlank()) return topOutputText

            val outputs = parsed.optJSONArray("outputs")
            if (outputs != null) {
                val fromOutputs = buildString {
                    for (i in 0 until outputs.length()) {
                        val item = outputs.optJSONObject(i) ?: continue
                        val itemType = item.optString("type").lowercase()
                        if (itemType == "thought" || itemType == "reasoning") continue
                        if (itemType.isBlank() || itemType == "text") {
                            val txt = item.optString("text")
                            if (txt.isNotBlank()) append(txt)
                        }
                        val nested = item.optJSONArray("content")
                        if (nested != null) {
                            for (j in 0 until nested.length()) {
                                val block = nested.optJSONObject(j) ?: continue
                                val bType = block.optString("type").lowercase()
                                if (bType.isBlank() || bType == "text") {
                                    append(block.optString("text"))
                                }
                            }
                        }
                    }
                }.trim()
                if (fromOutputs.isNotBlank()) return fromOutputs
            }

            val steps = parsed.optJSONArray("steps")
            if (steps != null) {
                val fromSteps = buildString {
                    for (i in 0 until steps.length()) {
                        val step = steps.optJSONObject(i) ?: continue
                        val role = step.optString("role").lowercase()
                        val stepType = step.optString("type").lowercase()
                        if (role == "user" || stepType == "user_input" || stepType == "thought") continue
                        val contentArr = step.optJSONArray("content")
                        if (contentArr != null) {
                            for (j in 0 until contentArr.length()) {
                                val block = contentArr.optJSONObject(j) ?: continue
                                val bType = block.optString("type").lowercase()
                                if (bType.isBlank() || bType == "text") {
                                    append(block.optString("text"))
                                }
                            }
                        } else {
                            val directText = step.optString("text")
                            if (directText.isNotBlank()) append(directText)
                        }
                    }
                }.trim()
                if (fromSteps.isNotBlank()) return fromSteps
            }

            return ""
        }
    }
}
