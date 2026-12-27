package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.NotificationHelper
import com.example.data.model.AiMemoryItem
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchResult
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.model.AiStreamState
import com.example.data.model.AiStudyMode
import com.example.data.model.AiTaskItem
import com.example.data.model.AiToolCall
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.tools.AiImageStorage
import com.example.tools.AiToolEngine
import com.example.tools.DocumentGenerators
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AiAssistantViewModel(
    private val repository: AiRepository,
    private val currentUserId: String
) : ViewModel() {

    val sessionsState: StateFlow<UiState<List<AiSession>>> = repository.observeSessions(currentUserId)
        .map<List<AiSession>, UiState<List<AiSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load AI sessions"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val allMessagesFlow = repository.observeAllMessages(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _selectedSessionId = MutableStateFlow<String?>(null)
    val selectedSessionId: StateFlow<String?> = _selectedSessionId.asStateFlow()

    private val _highlightedMessageId = MutableStateFlow<String?>(null)
    val highlightedMessageId: StateFlow<String?> = _highlightedMessageId.asStateFlow()

    private val _streamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val streamState: StateFlow<AiStreamState> = _streamState.asStateFlow()

    private val _searchQuery = MutableStateFlow(AiSearchQuery())
    val searchQuery: StateFlow<AiSearchQuery> = _searchQuery.asStateFlow()

    private val _toolOutputState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val toolOutputState: StateFlow<AiStreamState> = _toolOutputState.asStateFlow()

    private val _localImages = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val localImages: StateFlow<Map<String, Bitmap>> = _localImages.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    val memoriesState: StateFlow<UiState<List<AiMemoryItem>>> = repository.observeMemories(currentUserId)
        .map<List<AiMemoryItem>, UiState<List<AiMemoryItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Impossible de charger la mémoire"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val tasksState: StateFlow<UiState<List<AiTaskItem>>> = repository.observeTasks(currentUserId)
        .map<List<AiTaskItem>, UiState<List<AiTaskItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Impossible de charger les tâches"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _lastToolBanner = MutableStateFlow<String?>(null)
    val lastToolBanner: StateFlow<String?> = _lastToolBanner.asStateFlow()

    private val activeTaskJobs = mutableMapOf<String, Job>()
    private var activeTurnJob: Job? = null

    val currentSession: StateFlow<AiSession?> = combine(
        sessionsState,
        _selectedSessionId
    ) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    val currentSessionMessages: StateFlow<List<AiMessage>> = combine(
        allMessagesFlow,
        currentSession
    ) { messages, session ->
        if (session == null) emptyList()
        else messages.filter { it.sessionId == session.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val searchResults: StateFlow<List<AiSearchResult>> = combine(
        allMessagesFlow,
        sessionsState,
        _searchQuery
    ) { messages, sessState, query ->
        val sessions = (sessState as? UiState.Success)?.data.orEmpty()
        AiRepository.searchHistory(messages, sessions, query)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    fun selectSession(sessionId: String, highlightMessageId: String? = null) {
        _selectedSessionId.value = sessionId
        _highlightedMessageId.value = highlightMessageId
    }

    fun clearHighlight() {
        _highlightedMessageId.value = null
    }

    fun createNewSession(defaultTitle: String = "LTB AI") {
        viewModelScope.launch {
            repository.createSession(defaultTitle)
                .onSuccess { newId ->
                    _selectedSessionId.value = newId
                    _highlightedMessageId.value = null
                    _streamState.value = AiStreamState.Idle
                }
        }
    }

    fun togglePin(session: AiSession) {
        viewModelScope.launch {
            repository.togglePinSession(session)
        }
    }

    fun deleteSession(session: AiSession, context: Context? = null) {
        viewModelScope.launch {
            val msgs = allMessagesFlow.value.filter { it.sessionId == session.id }
            repository.deleteSession(session.id, msgs)
            if (context != null) {
                val ids = msgs.map { it.id }.toSet()
                msgs.forEach { AiImageStorage.deleteBitmap(context, it.id) }
                _localImages.value = _localImages.value.filterKeys { it !in ids }
            }
            if (_selectedSessionId.value == session.id) {
                _selectedSessionId.value = null
            }
        }
    }

    fun deleteMessage(message: AiMessage, context: Context? = null) {
        viewModelScope.launch {
            val session = currentSession.value?.takeIf { it.id == message.sessionId }
                ?: (sessionsState.value as? UiState.Success)?.data?.firstOrNull { it.id == message.sessionId }
                ?: return@launch
            val remainingSnippet = allMessagesFlow.value
                .filter { it.sessionId == session.id && it.id != message.id }
                .lastOrNull()
                ?.text
                .orEmpty()
            repository.deleteMessage(session, message.id, remainingSnippet)
            if (context != null) {
                AiImageStorage.deleteBitmap(context, message.id)
                _localImages.value = _localImages.value - message.id
            }
        }
    }

    fun loadCachedImages(context: Context, messages: List<AiMessage>) {
        val currentMap = _localImages.value
        val neededIds = messages
            .filter { it.attachmentType == "image" && it.id !in currentMap }
            .map { it.id }
        if (neededIds.isEmpty()) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            val loaded = AiImageStorage.loadAllBitmapsForMessages(appContext, neededIds)
            if (loaded.isNotEmpty()) {
                _localImages.value = _localImages.value + loaded
            }
        }
    }

    fun cacheUserImage(context: Context, messageId: String, bitmap: Bitmap) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            if (AiImageStorage.saveBitmap(appContext, messageId, bitmap) != null) {
                _localImages.value = _localImages.value + (messageId to bitmap)
            }
        }
    }

    fun updateSearchKeywords(keywords: String) {
        _searchQuery.value = _searchQuery.value.copy(keywords = keywords)
    }

    fun updateRoleFilter(role: AiSearchRoleFilter) {
        _searchQuery.value = _searchQuery.value.copy(roleFilter = role)
    }

    fun updateTypeFilter(type: AiSearchTypeFilter) {
        _searchQuery.value = _searchQuery.value.copy(typeFilter = type)
    }

    fun updateDateFilter(date: AiSearchDateFilter) {
        _searchQuery.value = _searchQuery.value.copy(dateFilter = date)
    }

    fun sendPrompt(
        prompt: String,
        language: AppLanguage,
        attachmentType: String = "none",
        attachmentName: String? = null,
        attachedImage: Bitmap? = null,
        documentTextContext: String? = null,
        studyMode: AiStudyMode = AiStudyMode.COACH,
        learnerLevel: String? = null
    ) {
        activeTurnJob?.cancel()
        activeTurnJob = viewModelScope.launch {
            var session = currentSession.value
            if (session == null) {
                val createdId = repository.createSession(
                    prompt.lineSequence().firstOrNull().orEmpty().take(48).ifBlank { "LTB AI" }
                ).getOrElse { err ->
                    _streamState.value = AiStreamState.Error(err.localizedMessage ?: "Failed to create session")
                    return@launch
                }
                _selectedSessionId.value = createdId
                session = AiSession(id = createdId, userId = currentUserId, title = "LTB AI")
            }

            val history = allMessagesFlow.value.filter { it.sessionId == session.id }
            val currentMemories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
            val memoryContext = AiToolEngine.buildMemoryContextPrompt(currentMemories)
            _streamState.value = AiStreamState.Loading

            val result = repository.streamAssistantTurn(
                session = session,
                historyMessages = history,
                userPrompt = prompt,
                language = language,
                studyMode = studyMode,
                learnerLevel = learnerLevel,
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                attachedImage = attachedImage,
                documentTextContext = documentTextContext,
                memoryContext = memoryContext,
                onToolCalls = { calls -> handleToolCalls(calls) },
                onChunk = { partial ->
                    _streamState.value = AiStreamState.Streaming(partial)
                }
            )

            result.fold(
                onSuccess = { finalText ->
                    _streamState.value = AiStreamState.Success(finalText)
                },
                onFailure = { err ->
                    _streamState.value = AiStreamState.Error(err.localizedMessage ?: "LTB AI error")
                }
            )
        }
    }

    private fun handleToolCalls(calls: List<AiToolCall>) {
        viewModelScope.launch {
            val summaries = mutableListOf<String>()
            calls.forEach { call ->
                when (call.name) {
                    "save_memory" -> {
                        val title = call.args["title"].orEmpty().ifBlank { "Mémoire LTB AI" }
                        val content = call.args["content"].orEmpty()
                        val category = call.args["category"].orEmpty().ifBlank { "fact" }
                        val persistence = call.args["persistence"].orEmpty().ifBlank { "persistent" }
                        if (content.isNotBlank()) {
                            repository.upsertMemory(
                                title = title,
                                content = content,
                                category = category,
                                persistence = persistence
                            ).onSuccess {
                                summaries.add("Mémorisé : $title")
                            }
                        }
                    }
                    "queue_task" -> {
                        val title = call.args["title"].orEmpty().ifBlank { "Tâche LTB AI" }
                        val taskPrompt = call.args["prompt"].orEmpty().ifBlank { title }
                        val taskType = call.args["taskType"].orEmpty().ifBlank { "analysis" }
                        val needsConfirm = call.args["requiresConfirmation"]?.equals("true", ignoreCase = true) == true
                        repository.createTask(
                            title = title,
                            prompt = taskPrompt,
                            taskType = taskType,
                            requiresConfirmation = needsConfirm
                        ).onSuccess {
                            summaries.add("Tâche ajoutée : $title")
                        }
                    }
                    else -> Unit
                }
            }
            if (summaries.isNotEmpty()) {
                _lastToolBanner.value = summaries.joinToString(" • ")
            }
        }
    }

    fun clearToolBanner() {
        _lastToolBanner.value = null
    }

    fun saveMemory(
        title: String,
        content: String,
        category: String = "fact",
        persistence: String = "persistent"
    ) {
        viewModelScope.launch {
            repository.upsertMemory(
                title = title,
                content = content,
                category = category,
                persistence = persistence
            ).onSuccess {
                _lastToolBanner.value = "Mémoire enregistrée : $title"
            }.onFailure { err ->
                _lastToolBanner.value = err.localizedMessage ?: "Erreur d'enregistrement"
            }
        }
    }

    fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: String,
        persistence: String
    ) {
        viewModelScope.launch {
            repository.upsertMemory(
                memoryId = memoryId,
                title = title,
                content = content,
                category = category,
                persistence = persistence
            ).onSuccess {
                _lastToolBanner.value = "Mémoire mise à jour"
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
        }
    }

    fun createTask(
        title: String,
        prompt: String,
        taskType: String,
        requiresConfirmation: Boolean = false
    ) {
        viewModelScope.launch {
            repository.createTask(
                title = title,
                prompt = prompt,
                taskType = taskType,
                requiresConfirmation = requiresConfirmation
            ).onSuccess {
                _lastToolBanner.value = "Tâche créée : ${it.title}"
            }.onFailure { err ->
                _lastToolBanner.value = err.localizedMessage ?: "Impossible de créer la tâche"
            }
        }
    }

    fun confirmTask(taskId: String) {
        viewModelScope.launch {
            repository.updateTask(
                taskId = taskId,
                status = "pending",
                confirmed = true
            )
        }
    }

    fun pauseTask(taskId: String) {
        activeTaskJobs.remove(taskId)?.cancel()
        viewModelScope.launch {
            repository.updateTask(taskId = taskId, status = "paused")
        }
    }

    fun deleteTask(taskId: String) {
        activeTaskJobs.remove(taskId)?.cancel()
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    fun runTask(context: Context, task: AiTaskItem, language: AppLanguage) {
        if (task.requiresConfirmation && !task.confirmed) {
            _lastToolBanner.value = "Confirme d'abord cette tâche avant de la lancer."
            return
        }
        val appContext = context.applicationContext
        activeTaskJobs.remove(task.id)?.cancel()
        val job = viewModelScope.launch {
            try {
                repository.updateTask(
                    taskId = task.id,
                    status = "running",
                    progress = 20,
                    resultSummary = "Préparation et analyse par LTB AI..."
                )
                val formattedPrompt = when (task.taskType) {
                    "excel" -> "Génère un tableau structuré en Markdown (colonnes séparées par |) sans texte inutile autour pour : ${task.prompt}"
                    "pdf", "word" -> "Rédige un document professionnel bien structuré avec titres clairs (##) pour : ${task.prompt}"
                    else -> task.prompt
                }
                val aiOutcome = repository.generateQuickAiText(
                    prompt = formattedPrompt,
                    language = language
                )
                val generatedText = aiOutcome.getOrElse { err ->
                    repository.updateTask(
                        taskId = task.id,
                        status = "failed",
                        resultSummary = err.localizedMessage ?: "Échec de l'exécution"
                    )
                    return@launch
                }

                repository.updateTask(
                    taskId = task.id,
                    progress = 65,
                    resultSummary = "Création du livrable..."
                )

                val outputFileName: String? = withContext(Dispatchers.IO) {
                    runCatching {
                        when (task.taskType) {
                            "pdf" -> DocumentGenerators.generatePdfFile(
                                appContext,
                                task.title,
                                generatedText
                            ).first.name
                            "word" -> DocumentGenerators.generateDocxFile(
                                appContext,
                                task.title,
                                generatedText
                            ).name
                            "excel" -> {
                                val rows = AiToolEngine.parseTableRows(generatedText)
                                    .ifEmpty { listOf(listOf("Élément", "Détail"), listOf(task.title, generatedText.take(240))) }
                                DocumentGenerators.generateXlsxFile(
                                    appContext,
                                    task.title,
                                    rows
                                ).name
                            }
                            else -> null
                        }
                    }.getOrNull()
                }

                val summary = if (outputFileName != null) {
                    "Fichier prêt : $outputFileName\n\n${generatedText.take(1800)}"
                } else {
                    generatedText.take(2400)
                }

                repository.updateTask(
                    taskId = task.id,
                    status = "completed",
                    progress = 100,
                    resultSummary = summary,
                    outputFileName = outputFileName
                )
                _lastToolBanner.value = "Tâche terminée : ${task.title}"
                NotificationHelper.showTaskCompletedNotification(
                    context = appContext,
                    taskTitle = task.title,
                    summary = outputFileName?.let { "Livrable $it prêt à partager." } ?: generatedText.take(120)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                repository.updateTask(
                    taskId = task.id,
                    status = "failed",
                    resultSummary = e.localizedMessage ?: "Erreur interne"
                )
            } finally {
                activeTaskJobs.remove(task.id)
            }
        }
        activeTaskJobs[task.id] = job
    }

    fun runToolAnalysis(
        prompt: String,
        language: AppLanguage,
        attachedImage: Bitmap? = null,
        audioBase64: String? = null,
        audioMimeType: String? = null
    ) {
        viewModelScope.launch {
            _toolOutputState.value = AiStreamState.Loading
            val res = repository.generateQuickAiText(
                prompt = prompt,
                language = language,
                attachedImage = attachedImage,
                audioBase64 = audioBase64,
                audioMimeType = audioMimeType
            )
            _toolOutputState.value = res.fold(
                onSuccess = { AiStreamState.Success(it) },
                onFailure = { AiStreamState.Error(it.localizedMessage ?: "AI tool error") }
            )
        }
    }

    fun resetToolOutput() {
        _toolOutputState.value = AiStreamState.Idle
    }

    fun generateImage(
        context: Context,
        prompt: String,
        language: AppLanguage,
        inputImage: Bitmap? = null,
        inputImageName: String? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return
        val appContext = context.applicationContext
        activeTurnJob?.cancel()
        activeTurnJob = viewModelScope.launch {
            var session = currentSession.value
            if (session == null) {
                val createdId = repository.createSession(
                    cleanPrompt.lineSequence().firstOrNull().orEmpty().take(48).ifBlank { "LTB AI" }
                ).getOrElse { err ->
                    _streamState.value = AiStreamState.Error(err.localizedMessage ?: "Failed to create session")
                    return@launch
                }
                _selectedSessionId.value = createdId
                session = AiSession(id = createdId, userId = currentUserId, title = "LTB AI")
            }

            _isGeneratingImage.value = true
            _streamState.value = AiStreamState.Loading

            try {
                val result = repository.generateImageTurn(
                    session = session,
                    prompt = cleanPrompt,
                    language = language,
                    inputImage = inputImage,
                    inputImageName = inputImageName
                )
                result.fold(
                    onSuccess = { outcome ->
                        val updates = mutableMapOf<String, Bitmap>()
                        if (inputImage != null) {
                            AiImageStorage.saveBitmap(appContext, outcome.userMessageId, inputImage)
                            updates[outcome.userMessageId] = inputImage
                        }
                        AiImageStorage.saveBitmap(appContext, outcome.modelMessageId, outcome.bitmap)
                        updates[outcome.modelMessageId] = outcome.bitmap
                        _localImages.value = _localImages.value + updates
                        _streamState.value = AiStreamState.Success(outcome.caption)
                    },
                    onFailure = { err ->
                        _streamState.value = AiStreamState.Error(err.localizedMessage ?: "Image generation failed")
                    }
                )
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    fun cancelActiveTurn() {
        activeTurnJob?.cancel()
        activeTurnJob = null
        _isGeneratingImage.value = false
        val current = _streamState.value
        if (current is AiStreamState.Loading || current is AiStreamState.Streaming) {
            _streamState.value = AiStreamState.Idle
        }
    }

    fun clearStreamError() {
        if (_streamState.value is AiStreamState.Error) {
            _streamState.value = AiStreamState.Idle
        }
    }

    companion object {
        private val DIAGRAM_KEYWORD_REGEX = Regex(
            """\b(sch[eé]ma|diagramme?|graphique|camembert|histogramme|organigramme|frise|cycle|tableau|chart|diagram|flowchart|timeline|mindmap|mind map|gr[aá]fico|esquema|fluxograma)\b""",
            RegexOption.IGNORE_CASE
        )

        private val IMAGE_GEN_INTENT_REGEX = Regex(
            """(g[eé]n[eè]re[rz]?|cr[eé]e[rz]?|fais|produis|dessine[rz]?|illustre[rz]?|generate|create|draw|make|paint|render|crea|genera|dibuja|cria|gera|desenha)\s+(moi\s+|me\s+)?(une?\s+|l'|un\s+|an?\s+|the\s+|uma?\s+)?(jolie\s+|belle\s+|beau\s+|super\s+|petite?\s+|nouvelle?\s+|vrai[e]?\s+)?(image|photo|illustration|dessin|portrait|logo|affiche|poster|paysage|sc[eè]ne|avatar|fond\s+d'[eé]cran|wallpaper|picture|artwork|painting|drawing|landscape|scene|imagen|ilustraci[oó]n|paisaje|imagem|desenho|cen[aá]rio)\b""",
            RegexOption.IGNORE_CASE
        )

        private val IMAGE_EDIT_INTENT_REGEX = Regex(
            """\b(corrige[rz]?|modifie[rz]?|retouche[rz]?|am[eé]liore[rz]?|restaure[rz]?|nettoie[rz]?|enl[eè]ve[rz]?|supprime[rz]?|remplace[rz]?|change[rz]?|recolore[rz]?|transforme[rz]?|edit|fix|retouch|enhance|remove|replace|restore|clean up|mejora|edita|corrige)\b.*\b(image|photo|fond|arri[eè]re-plan|couleur|lumi[eè]re|visage|texte|dessin|picture|background|color)\b""",
            RegexOption.IGNORE_CASE
        )

        fun isExplicitImageGenerationPrompt(prompt: String, hasAttachedImage: Boolean = false): Boolean {
            val trimmed = prompt.trim()
            if (trimmed.isEmpty()) return false
            if (DIAGRAM_KEYWORD_REGEX.containsMatchIn(trimmed)) return false
            if (IMAGE_GEN_INTENT_REGEX.containsMatchIn(trimmed)) return true
            if (hasAttachedImage && IMAGE_EDIT_INTENT_REGEX.containsMatchIn(trimmed)) return true
            return false
        }
    }
}
