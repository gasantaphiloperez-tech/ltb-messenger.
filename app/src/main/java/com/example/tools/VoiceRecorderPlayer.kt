package com.example.tools

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import java.io.File

class VoiceRecorderPlayer(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentOutputFile: File? = null
    private var recordStartMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            stopRecordingAndCancel()
            val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
            val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            currentOutputFile = outFile

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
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

    fun stopRecordingAndGetBase64(): Pair<String, Long>? {
        val file = currentOutputFile ?: return null
        val duration = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(500L)
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            if (!file.exists() || file.length() == 0L) return null
            val bytes = file.readBytes()
            if (bytes.size > 450_000) return null
            Base64.encodeToString(bytes, Base64.NO_WRAP) to duration
        } catch (_: Exception) {
            stopRecordingAndCancel()
            null
        }
    }

    fun stopRecordingAndCancel() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentOutputFile?.delete()
        currentOutputFile = null
    }

    fun playBase64Audio(
        messageId: String,
        base64Data: String,
        onCompletion: () -> Unit
    ): Boolean {
        return try {
            stopPlayback()
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val temp = File(context.cacheDir, "play_${messageId}.m4a")
            temp.writeBytes(bytes)
            val mp = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onCompletion()
                }
                prepare()
                start()
            }
            player = mp
            true
        } catch (_: Exception) {
            stopPlayback()
            onCompletion()
            false
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun releaseAll() {
        stopRecordingAndCancel()
        stopPlayback()
    }
}
