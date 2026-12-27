package com.example.core

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ChatConversation
import com.example.data.model.SchoolAnnouncement

data class IncomingNotificationCheck(
    val updatedSignatures: Map<String, String>,
    val chatsToNotify: List<ChatConversation>
)

data class IncomingAnnouncementCheck(
    val updatedIds: Set<String>,
    val announcementsToNotify: List<SchoolAnnouncement>
)

object NotificationHelper {
    // Versioned channel ID ensures phones recreate the channel with explicit ring sound & vibration
    private const val CHANNEL_ID = "ltb_messages_ring_v2"
    private const val SCHOOL_CHANNEL_ID = "ltb_school_alerts_v1"
    const val EXTRA_OPEN_CHAT_ID = "open_chat_id"
    const val EXTRA_OPEN_ANNOUNCEMENTS = "open_announcements"

    private val RING_VIBRATION_PATTERN = longArrayOf(0L, 260L, 120L, 260L, 120L, 380L)

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val msgChannel = NotificationChannel(
                CHANNEL_ID,
                "LTB Messages (Sonnerie temps réel)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Fait sonner et vibrer le téléphone dès l'arrivée d'un message LTB Messenger"
                enableVibration(true)
                vibrationPattern = RING_VIBRATION_PATTERN
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                setSound(soundUri, audioAttrs)
                setShowBadge(true)
            }
            manager.createNotificationChannel(msgChannel)

            val schoolChannel = NotificationChannel(
                SCHOOL_CHANNEL_ID,
                "Infos Lycée Technique de Bangui",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertes officielles et annonces urgentes du Lycée Technique de Bangui"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 200L, 100L, 200L)
                enableLights(true)
                setSound(soundUri, audioAttrs)
                setShowBadge(true)
            }
            manager.createNotificationChannel(schoolChannel)
        }
    }

    fun playIncomingSoundAndVibrate(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        if (ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone?.isLooping = false
                }
                ringtone?.play()
            }
        }

        if (ringerMode == AudioManager.RINGER_MODE_NORMAL || ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createWaveform(RING_VIBRATION_PATTERN, -1)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(VibrationEffect.createWaveform(RING_VIBRATION_PATTERN, -1))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(RING_VIBRATION_PATTERN, -1)
                    }
                }
            }
        }
    }

    fun buildChatMessageSignature(chat: ChatConversation): String {
        val seconds = chat.lastMessageAt?.seconds ?: 0L
        return "${chat.lastMessageSenderId}|$seconds|${chat.lastMessageText}"
    }

    fun detectNewIncomingChats(
        previousSignatures: Map<String, String>?,
        chats: List<ChatConversation>,
        currentUserId: String,
        suppressedChatId: String?
    ): IncomingNotificationCheck {
        val updated = LinkedHashMap<String, String>(chats.size)
        for (chat in chats) {
            if (chat.id.isNotBlank()) {
                updated[chat.id] = buildChatMessageSignature(chat)
            }
        }
        // First snapshot after sign-in/launch only seeds the baseline so old chats do not trigger alerts.
        if (previousSignatures == null) {
            return IncomingNotificationCheck(updatedSignatures = updated, chatsToNotify = emptyList())
        }

        val toNotify = chats.filter { chat ->
            val newSig = updated[chat.id] ?: return@filter false
            val prevSig = previousSignatures[chat.id]
            newSig != prevSig &&
                chat.lastMessageSenderId.isNotBlank() &&
                chat.lastMessageSenderId != currentUserId &&
                (chat.lastMessageText.isNotBlank() || chat.lastMessageAt != null) &&
                chat.id != suppressedChatId
        }
        return IncomingNotificationCheck(updatedSignatures = updated, chatsToNotify = toNotify)
    }

    fun detectNewAnnouncements(
        previousIds: Set<String>?,
        announcements: List<SchoolAnnouncement>,
        currentUserId: String
    ): IncomingAnnouncementCheck {
        val updated = announcements.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
        if (previousIds == null) {
            return IncomingAnnouncementCheck(updatedIds = updated, announcementsToNotify = emptyList())
        }
        val toNotify = announcements.filter { ann ->
            ann.id.isNotBlank() &&
                ann.id !in previousIds &&
                ann.authorId != currentUserId &&
                (ann.verifiedOfficial || ann.category.equals("URGENT", ignoreCase = true) || ann.pinned)
        }
        return IncomingAnnouncementCheck(updatedIds = updated, announcementsToNotify = toNotify)
    }

    fun showIncomingMessageNotification(
        context: Context,
        senderName: String,
        messagePreview: String,
        chatId: String,
        ringImmediately: Boolean = true
    ) {
        if (ringImmediately) {
            playIncomingSoundAndVibrate(context)
        }
        if (!hasNotificationPermission(context)) return

        ensureChannel(context)

        val safeTitle = senderName.trim().ifBlank { "LTB Messenger" }
        val safePreview = messagePreview.trim().ifBlank { "Nouveau message" }
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setContentTitle(safeTitle)
            .setContentText(safePreview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safePreview))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setVibrate(RING_VIBRATION_PATTERN)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                chatId,
                System.currentTimeMillis().toInt(),
                notification
            )
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showAnnouncementNotification(
        context: Context,
        announcement: SchoolAnnouncement
    ) {
        playIncomingSoundAndVibrate(context)
        if (!hasNotificationPermission(context)) return

        ensureChannel(context)
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_ANNOUNCEMENTS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            announcement.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefix = if (announcement.verifiedOfficial) "Officiel LTB • " else "LTB Bangui • "
        val notification = NotificationCompat.Builder(context, SCHOOL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setContentTitle(prefix + announcement.title)
            .setContentText(announcement.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(announcement.body))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0L, 200L, 100L, 200L))
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                announcement.id.hashCode(),
                notification
            )
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showTaskCompletedNotification(
        context: Context,
        taskTitle: String,
        summary: String
    ) {
        playIncomingSoundAndVibrate(context)
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            taskTitle.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setContentTitle("LTB AI • Tâche terminée")
            .setContentText("$taskTitle — ${summary.take(120)}")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$taskTitle\n$summary"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0L, 180L, 90L, 180L))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(
                "ai_task_${System.currentTimeMillis()}",
                taskTitle.hashCode(),
                notification
            )
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun sendTestRingNotification(context: Context) {
        showIncomingMessageNotification(
            context = context,
            senderName = "LTB Messenger • Test",
            messagePreview = "Ton téléphone sonne et vibre bien en temps réel dès qu'un message arrive !",
            chatId = "ltb_test_ring",
            ringImmediately = true
        )
    }
}
