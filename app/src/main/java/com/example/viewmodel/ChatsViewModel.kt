package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.example.data.model.UiState
import com.example.data.repository.MessagingRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatsViewModel(
    private val repository: MessagingRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isCreatingChat = MutableStateFlow(false)
    val isCreatingChat: StateFlow<Boolean> = _isCreatingChat.asStateFlow()

    val rawChatsState: StateFlow<UiState<List<ChatConversation>>> = repository.observeChats(currentUserId)
        .map<List<ChatConversation>, UiState<List<ChatConversation>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load chats"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val chatsState: StateFlow<UiState<List<ChatConversation>>> = rawChatsState
        .combine(_searchQuery) { state, query ->
            val clean = query.trim().lowercase()
            if (clean.isEmpty() || state !is UiState.Success) {
                state
            } else {
                UiState.Success(
                    state.data.filter { chat ->
                        chat.title.lowercase().contains(clean) ||
                            chat.lastMessageText.lowercase().contains(clean) ||
                            chat.memberNames.values.any { it.lowercase().contains(clean) }
                    }
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val discoverableUsers: StateFlow<List<PublicUserProfile>> =
        repository.observeDiscoverableProfiles(currentUserId)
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

    val activeChat: StateFlow<ChatConversation?> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(null)
            else repository.observeChat(chatId, currentUserId).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openChat(chatId: String?) {
        _activeChatId.value = chatId
    }

    fun startDirectChat(
        currentUser: PrivateUserProfile,
        peer: PublicUserProfile,
        onOpened: (String) -> Unit
    ) {
        viewModelScope.launch {
            _actionError.value = null
            _isCreatingChat.value = true
            try {
                repository.createOrOpenDirectChat(currentUser, peer)
                    .onSuccess { chatId ->
                        _activeChatId.value = chatId
                        onOpened(chatId)
                    }
                    .onFailure { _actionError.value = it.localizedMessage ?: "Impossible d'ouvrir la discussion" }
            } finally {
                _isCreatingChat.value = false
            }
        }
    }

    fun createGroupChat(
        currentUser: PrivateUserProfile,
        title: String,
        members: List<PublicUserProfile>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _actionError.value = null
            _isCreatingChat.value = true
            try {
                repository.createGroupChat(currentUser, title, members)
                    .onSuccess { chatId ->
                        _activeChatId.value = chatId
                        onCreated(chatId)
                    }
                    .onFailure { _actionError.value = it.localizedMessage ?: "Impossible de créer le groupe" }
            } finally {
                _isCreatingChat.value = false
            }
        }
    }

    fun sendMessage(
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
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = senderName,
                text = text,
                messageType = messageType,
                attachmentName = attachmentName,
                attachmentMime = attachmentMime,
                attachmentData = attachmentData,
                durationMs = durationMs,
                replyToMessageId = replyToMessageId,
                replyToSenderName = replyToSenderName,
                replyToText = replyToText,
                forwarded = forwarded
            ).onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun toggleReaction(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ) {
        viewModelScope.launch {
            repository.toggleReaction(chatId, messageId, currentReactions, emoji)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun editMessage(
        chatId: String,
        messageId: String,
        newText: String,
        isLatest: Boolean
    ) {
        viewModelScope.launch {
            repository.editMessageText(chatId, messageId, newText, isLatest)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun forwardMessage(
        targetChat: ChatConversation,
        senderName: String,
        original: ChatMessage
    ) {
        viewModelScope.launch {
            repository.forwardMessage(targetChat, senderName, original)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun markMessagesAsRead(chatId: String, messages: List<ChatMessage>, sendReadReceipt: Boolean = true) {
        viewModelScope.launch {
            repository.markMessagesDeliveredAndRead(chatId, messages, currentUserId, sendReadReceipt)
        }
    }

    fun deleteMessageForMe(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForMe(chatId, messageId)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun deleteMessageForEveryone(
        chatId: String,
        messageId: String,
        isLatest: Boolean,
        deletedPreview: String
    ) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(chatId, messageId, isLatest, deletedPreview)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun deleteOwnMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteOwnMessage(chatId, messageId)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun clearError() {
        _actionError.value = null
    }
}
