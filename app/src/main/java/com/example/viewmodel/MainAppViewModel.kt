package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.PreferencesManager
import com.example.core.UserAppPreferences
import com.example.data.auth.UserProfileBootstrapRepository
import com.example.data.model.AiStudyMode
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.example.data.model.UiState
import com.example.data.repository.MessagingRepository
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainAppViewModel(
    private val preferencesManager: PreferencesManager,
    private val messagingRepository: MessagingRepository,
    private val bootstrapRepository: UserProfileBootstrapRepository,
    private val currentUserId: String
) : ViewModel() {

    val preferences: StateFlow<UserAppPreferences> = preferencesManager.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserAppPreferences()
        )

    val privateProfile: StateFlow<UiState<PrivateUserProfile?>> =
        messagingRepository.observePrivateProfile(currentUserId)
            .map<PrivateUserProfile?, UiState<PrivateUserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val publicProfile: StateFlow<PublicUserProfile?> =
        messagingRepository.observePublicProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = preferencesManager.preferencesFlow.first()
            bootstrapRepository.ensureUserProfilesExist(
                preferredLanguage = prefs.language.code,
                themeMode = prefs.themeMode.storageKey,
                notificationsEnabled = prefs.notificationsEnabled
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesManager.setLanguage(language)
            val currentPrefs = preferences.value
            messagingRepository.syncUserPreferences(
                userId = currentUserId,
                preferredLanguage = language.code,
                themeMode = currentPrefs.themeMode.storageKey,
                notificationsEnabled = currentPrefs.notificationsEnabled
            )
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(themeMode)
            val currentPrefs = preferences.value
            messagingRepository.syncUserPreferences(
                userId = currentUserId,
                preferredLanguage = currentPrefs.language.code,
                themeMode = themeMode.storageKey,
                notificationsEnabled = currentPrefs.notificationsEnabled
            )
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setNotificationsEnabled(enabled)
            val currentPrefs = preferences.value
            messagingRepository.syncUserPreferences(
                userId = currentUserId,
                preferredLanguage = currentPrefs.language.code,
                themeMode = currentPrefs.themeMode.storageKey,
                notificationsEnabled = enabled
            )
        }
    }

    fun setAiRelayUrl(url: String) {
        viewModelScope.launch {
            preferencesManager.setAiRelayUrl(url)
        }
    }

    fun setAiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesManager.setAiApiKey(apiKey)
        }
    }

    fun setAiStudyMode(mode: AiStudyMode) {
        viewModelScope.launch {
            preferencesManager.setAiStudyMode(mode)
        }
    }

    fun setAiCachedRoute(route: String) {
        viewModelScope.launch {
            preferencesManager.setAiCachedRoute(route)
        }
    }

    fun setSeasonalEffectMode(mode: com.example.data.model.SeasonalEffectMode) {
        viewModelScope.launch {
            preferencesManager.setSeasonalEffectMode(mode)
        }
    }

    fun setAccentPalette(palette: com.example.data.model.AppAccentPalette) {
        viewModelScope.launch {
            preferencesManager.setAccentPalette(palette)
        }
    }

    fun setFontStyle(style: com.example.data.model.AppFontStyle) {
        viewModelScope.launch {
            preferencesManager.setFontStyle(style)
        }
    }

    fun setWallpaperStyle(style: com.example.data.model.AppWallpaperStyle) {
        viewModelScope.launch {
            preferencesManager.setWallpaperStyle(style)
        }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setAnimationsEnabled(enabled)
        }
    }

    fun updateProfile(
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
    ) {
        viewModelScope.launch {
            val result = messagingRepository.updateProfile(
                userId = currentUserId,
                displayName = displayName,
                bio = bio,
                roleLabel = roleLabel,
                photoUrl = photoUrl,
                discoverable = discoverable,
                firstName = firstName,
                lastName = lastName,
                age = age,
                address = address,
                phone = phone,
                className = className,
                studentId = studentId,
                schoolName = schoolName
            )
            _statusMessage.value = result.fold(
                onSuccess = { "OK" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun updatePresence(online: Boolean) {
        viewModelScope.launch {
            messagingRepository.updatePresence(online)
        }
    }

    fun updatePrivacySettings(
        showOnlineStatus: Boolean,
        showLastSeen: Boolean,
        readReceiptsEnabled: Boolean
    ) {
        viewModelScope.launch {
            val result = messagingRepository.updatePrivacySettings(
                userId = currentUserId,
                showOnlineStatus = showOnlineStatus,
                showLastSeen = showLastSeen,
                readReceiptsEnabled = readReceiptsEnabled
            )
            _statusMessage.value = result.fold(
                onSuccess = { "OK" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
