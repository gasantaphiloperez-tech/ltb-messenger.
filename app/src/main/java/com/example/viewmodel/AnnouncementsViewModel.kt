package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnnouncementCategory
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.UiState
import com.example.data.repository.AnnouncementsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AnnouncementsViewModel(
    private val repository: AnnouncementsRepository,
    private val currentUserId: String
) : ViewModel() {

    val announcementsState: StateFlow<UiState<List<SchoolAnnouncement>>> =
        repository.observeAnnouncements(currentUserId)
            .map<List<SchoolAnnouncement>, UiState<List<SchoolAnnouncement>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).message ?: "Impossible de charger les infos LTB"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun publishAnnouncement(
        authorName: String,
        authorRole: String,
        title: String,
        body: String,
        category: AnnouncementCategory,
        targetClass: String,
        pinned: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            val result = repository.publishAnnouncement(
                authorName = authorName,
                authorRole = authorRole,
                title = title,
                body = body,
                category = category,
                targetClass = targetClass,
                pinned = pinned
            )
            _isPublishing.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "Information publiée !"
                    onSuccess()
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Erreur lors de la publication"
                }
            )
        }
    }

    fun togglePin(announcementId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.togglePin(announcementId, pinned).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Action impossible"
            }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(announcementId).fold(
                onSuccess = { _actionMessage.value = "Information supprimée" },
                onFailure = { _actionMessage.value = it.localizedMessage ?: "Suppression impossible" }
            )
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}
