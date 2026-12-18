package com.example.tools

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.io.File

sealed interface VoiceRecordResult {
    data class Success(val base64: String, val durationMs: Long) : VoiceRecordResult
    data object TooShort : VoiceRecordResult
    data object TooLarge : VoiceRecordResult
    data object Error : VoiceRecordResult
}

class VoiceRecorderPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentOutputFile: File? = null
    private var recordStartMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            stopPlayback()
            stopRecordingAndCancel()
            val dir = File(appContext.cacheDir, "voice_notes").apply { mkdirs() }
            val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            currentOutputFile = outFile

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(24000)
                setAudioSamplingRate(16000)
                setMaxDuration(MAX_DURATION_MS)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            recordStartMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            stopRecordingAndCancel()
            false
        }
    }

    fun stopRecording(): VoiceRecordResult {
        val file = currentOutputFile ?: return VoiceRecordResult.Error
        val elapsed = System.currentTimeMillis() - recordStartMs
        val activeRecorder = recorder
        recorder = null
        currentOutputFile = null

        return try {
            if (activeRecorder == null) {
                VoiceRecordResult.Error
            } else if (elapsed < MIN_DURATION_MS) {
                runCatching { activeRecorder.stop() }
                runCatching { activeRecorder.release() }
                VoiceRecordResult.TooShort
            } else {
                val stoppedCleanly = try {
                    activeRecorder.stop()
                    true
                } catch (_: RuntimeException) {
                    false
                } finally {
                    runCatching { activeRecorder.release() }
                }
                if (!stoppedCleanly || !file.exists() || file.length() == 0L) {
                    VoiceRecordResult.TooShort
                } else {
                    val bytes = file.readBytes()
                    if (bytes.size > MAX_AUDIO_BYTES) {
                        VoiceRecordResult.TooLarge
                    } else {
                        val safeDuration = elapsed.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS.toLong())
                        VoiceRecordResult.Success(
                            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                            durationMs = safeDuration
                        )
                    }
                }
            }
        } catch (_: Exception) {
            runCatching { activeRecorder?.release() }
            VoiceRecordResult.Error
        } finally {
            runCatching { file.delete() }
        }
    }

    fun stopRecordingAndCancel() {
        val activeRecorder = recorder
        recorder = null
        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.reset() }
        runCatching { activeRecorder?.release() }
        currentOutputFile?.let { file -> runCatching { file.delete() } }
        currentOutputFile = null
    }

    fun playBase64Audio(
        messageId: String,
        base64Data: String,
        onCompletion: () -> Unit,
        onError: () -> Unit = onCompletion
    ): Boolean {
        return try {
            stopPlayback()
            if (base64Data.isBlank()) {
                mainHandler.post(onError)
                return false
            }
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            if (bytes.isEmpty()) {
                mainHandler.post(onError)
                return false
            }
            val safeId = messageId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "note" }
            val temp = File(appContext.cacheDir, "play_${safeId}.m4a")
            if (temp.exists()) runCatching { temp.delete() }
            temp.writeBytes(bytes)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    mainHandler.post(onCompletion)
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    mainHandler.post(onError)
                    true
                }
                prepare()
                start()
            }
            player = mp
            true
        } catch (_: Exception) {
            stopPlayback()
            mainHandler.post(onError)
            false
        }
    }

    fun stopPlayback() {
        val activePlayer = player
        player = null
        runCatching {
            if (activePlayer?.isPlaying == true) {
                activePlayer.stop()
            }
        }
        runCatching { activePlayer?.reset() }
        runCatching { activePlayer?.release() }
    }

    fun releaseAll() {
        stopRecordingAndCancel()
        stopPlayback()
    }

    private companion object {
        const val MIN_DURATION_MS = 500L
        const val MAX_DURATION_MS = 180_000
        const val MAX_AUDIO_BYTES = 450_000
    }
}
