package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchResult
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.model.AiStreamState
import com.example.data.model.AiStudyMode
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

    fun deleteSession(session: AiSession) {
        viewModelScope.launch {
            val msgs = allMessagesFlow.value.filter { it.sessionId == session.id }
            repository.deleteSession(session.id, msgs)
            if (_selectedSessionId.value == session.id) {
                _selectedSessionId.value = null
            }
        }
    }

    fun deleteMessage(message: AiMessage) {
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

    fun runToolAnalysis(
        prompt: String,
        language: AppLanguage,
        attachedImage: Bitmap? = null
    ) {
        viewModelScope.launch {
            _toolOutputState.value = AiStreamState.Loading
            val res = repository.generateQuickAiText(prompt, language, attachedImage)
            _toolOutputState.value = res.fold(
                onSuccess = { AiStreamState.Success(it) },
                onFailure = { AiStreamState.Error(it.localizedMessage ?: "AI tool error") }
            )
        }
    }

    fun resetToolOutput() {
        _toolOutputState.value = AiStreamState.Idle
    }

    fun cancelActiveTurn() {
        activeTurnJob?.cancel()
        activeTurnJob = null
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
}
