package com.example.tools

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.util.Locale

data class InspectedAudioResult(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val bitrateBps: Long,
    val audioBase64: String? = null,
    val tooLargeForInlineUpload: Boolean = false
)

object EnvironmentMediaHelper {
    // Kept under Cloudflare Worker 4.2M base64 char limit (~2.9 MB raw binary -> ~3.9M base64 chars)
    private const val MAX_INLINE_AUDIO_BYTES = 2_900_000L

    private val SUPPORTED_AUDIO_MIMES = setOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/mp4",
        "audio/m4a",
        "audio/x-m4a",
        "audio/wav",
        "audio/x-wav",
        "audio/ogg",
        "audio/aac",
        "audio/flac",
        "audio/webm"
    )

    fun inspectAudioUri(context: Context, uri: Uri): InspectedAudioResult? {
        return try {
            var name = "audio_${System.currentTimeMillis() % 10000}.mp3"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val rawMime = context.contentResolver.getType(uri)?.trim()?.lowercase().orEmpty()
            val normalizedMime = resolveAudioMime(rawMime, name)

            var title = ""
            var artist = ""
            var album = ""
            var durationMs = 0L
            var bitrateBps = 0L
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty().trim()
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                // Keep defaults when codec metadata is unavailable
            } finally {
                runCatching { retriever.release() }
            }

            var audioBase64: String? = null
            var tooLarge = sizeBytes > MAX_INLINE_AUDIO_BYTES
            if (!tooLarge) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0L
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_INLINE_AUDIO_BYTES) {
                            tooLarge = true
                            break
                        }
                        out.write(buffer, 0, read)
                    }
                    if (tooLarge) null else out.toByteArray()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    sizeBytes = bytes.size.toLong()
                    audioBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
            }

            InspectedAudioResult(
                fileName = name,
                mimeType = normalizedMime,
                sizeBytes = sizeBytes,
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                bitrateBps = bitrateBps,
                audioBase64 = audioBase64,
                tooLargeForInlineUpload = tooLarge
            )
        } catch (_: Exception) {
            null
        }
    }

    fun resolveAudioMime(rawMime: String, fileName: String): String {
        if (rawMime in SUPPORTED_AUDIO_MIMES) return rawMime
        val lower = fileName.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".mp3") -> "audio/mpeg"
            lower.endsWith(".m4a") || lower.endsWith(".mp4") -> "audio/mp4"
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".ogg") || lower.endsWith(".opus") -> "audio/ogg"
            lower.endsWith(".aac") -> "audio/aac"
            lower.endsWith(".flac") -> "audio/flac"
            lower.endsWith(".webm") -> "audio/webm"
            else -> "audio/mpeg"
        }
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> "0 KB"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
