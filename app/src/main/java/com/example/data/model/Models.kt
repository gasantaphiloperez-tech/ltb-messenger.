package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.TimeZone

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

enum class AiStudyMode(val storageKey: String) {
    FAST("fast"),
    COACH("coach"),
    DETAILED("detailed");

    companion object {
        fun fromKey(key: String?): AiStudyMode =
            entries.firstOrNull { it.storageKey == key } ?: COACH
    }
}

@Keep
@IgnoreExtraProperties
data class PrivateUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val age: Int? = null,
    val address: String = "",
    val phone: String = "",
    val className: String = "",
    val studentId: String = "",
    val schoolName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val bio: String = "",
    val preferredLanguage: String = "fr",
    val themeMode: String = "system",
    val notificationsEnabled: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val searchName: String = "",
    val photoUrl: String? = null,
    val bio: String = "",
    val roleLabel: String = "",
    val className: String = "",
    val schoolName: String = "",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatConversation(
    @DocumentId val id: String = "",
    val title: String = "",
    val group: Boolean = false,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "text",
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentData: String? = null,
    val durationMs: Long? = null,
    val reactions: Map<String, String> = emptyMap(),
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val deletedFor: List<String> = emptyList(),
    val deletedForEveryone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val lastSnippet: String = "",
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sessionTitle: String = "",
    val role: String = "user",
    val text: String = "",
    val attachmentName: String? = null,
    val attachmentType: String = "none",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "fact",
    val persistence: String = "persistent",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiTaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val prompt: String = "",
    val taskType: String = "analysis",
    val status: String = "pending",
    val progress: Int = 0,
    val resultSummary: String = "",
    val outputFileName: String? = null,
    val requiresConfirmation: Boolean = false,
    val confirmed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AiToolCall(
    val name: String,
    val args: Map<String, String> = emptyMap()
)

enum class AiSearchRoleFilter { ALL, USER, MODEL }
enum class AiSearchTypeFilter { ALL, IMAGE, DOCS, MATH }
enum class AiSearchDateFilter { ALL, TODAY, LAST_7_DAYS, LAST_30_DAYS }

data class AiSearchQuery(
    val keywords: String = "",
    val roleFilter: AiSearchRoleFilter = AiSearchRoleFilter.ALL,
    val typeFilter: AiSearchTypeFilter = AiSearchTypeFilter.ALL,
    val dateFilter: AiSearchDateFilter = AiSearchDateFilter.ALL
)

data class AiSearchResult(
    val message: AiMessage,
    val sessionTitle: String,
    val snippet: String,
    val score: Int
)

enum class EuropeanSeason {
    WINTER,
    SPRING,
    SUMMER,
    AUTUMN;

    companion object {
        private val EUROPE_TZ: TimeZone = TimeZone.getTimeZone("Europe/Paris")

        /**
         * Resolves the European meteorological season for a zero-based [Calendar] month (0 = January .. 11 = December).
         */
        fun forMonth(monthZeroBased: Int): EuropeanSeason = when (monthZeroBased) {
            Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY -> WINTER
            Calendar.MARCH, Calendar.APRIL, Calendar.MAY -> SPRING
            Calendar.JUNE, Calendar.JULY, Calendar.AUGUST -> SUMMER
            Calendar.SEPTEMBER, Calendar.OCTOBER, Calendar.NOVEMBER -> AUTUMN
            else -> WINTER
        }

        fun current(nowMs: Long = System.currentTimeMillis()): EuropeanSeason {
            val cal = Calendar.getInstance(EUROPE_TZ).apply { timeInMillis = nowMs }
            return forMonth(cal.get(Calendar.MONTH))
        }
    }
}

enum class SeasonalEffectMode(val storageKey: String) {
    AUTO("auto"),
    WINTER("winter"),
    SPRING("spring"),
    SUMMER("summer"),
    AUTUMN("autumn"),
    OFF("off");

    fun resolve(nowMs: Long = System.currentTimeMillis()): EuropeanSeason? = when (this) {
        AUTO -> EuropeanSeason.current(nowMs)
        WINTER -> EuropeanSeason.WINTER
        SPRING -> EuropeanSeason.SPRING
        SUMMER -> EuropeanSeason.SUMMER
        AUTUMN -> EuropeanSeason.AUTUMN
        OFF -> null
    }

    companion object {
        fun fromKey(key: String?): SeasonalEffectMode =
            entries.firstOrNull { it.storageKey == key } ?: AUTO
    }
}

enum class AppAccentPalette(val storageKey: String) {
    COBALT("cobalt"),
    EMERALD("emerald"),
    INDIGO("indigo"),
    ROSE("rose"),
    AMBER("amber"),
    TEAL("teal"),
    SLATE("slate");

    companion object {
        fun fromKey(key: String?): AppAccentPalette =
            entries.firstOrNull { it.storageKey == key } ?: COBALT
    }
}

enum class AppFontStyle(val storageKey: String) {
    MODERN("modern"),
    ROUNDED("rounded"),
    EDITORIAL("editorial"),
    MINIMAL("minimal"),
    MONO("mono");

    companion object {
        fun fromKey(key: String?): AppFontStyle =
            entries.firstOrNull { it.storageKey == key } ?: MODERN
    }
}

enum class AppWallpaperStyle(val storageKey: String) {
    SEASONAL("seasonal"),
    AURORA("aurora"),
    STARRY_NIGHT("starry_night"),
    GEOMETRIC("geometric"),
    STUDY_GRID("study_grid"),
    SOFT_GRADIENT("soft_gradient"),
    MINIMAL("minimal");

    companion object {
        fun fromKey(key: String?): AppWallpaperStyle =
            entries.firstOrNull { it.storageKey == key } ?: SEASONAL
    }
}

enum class AnnouncementCategory(val storageKey: String) {
    URGENT("URGENT"),
    EXAMS("EXAMENS"),
    SCHEDULE("EMPLOI_DU_TEMPS"),
    ADMIN("ADMINISTRATION"),
    EVENT("EVENEMENT"),
    COURSE("COURS");

    companion object {
        fun fromKey(key: String?): AnnouncementCategory =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ADMIN
    }
}

@Keep
@IgnoreExtraProperties
data class SchoolAnnouncement(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "Élève",
    val title: String = "",
    val body: String = "",
    val category: String = AnnouncementCategory.ADMIN.storageKey,
    val targetClass: String = "Toutes classes",
    val pinned: Boolean = false,
    val verifiedOfficial: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

