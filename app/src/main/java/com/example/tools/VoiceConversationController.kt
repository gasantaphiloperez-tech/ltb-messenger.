package com.example.tools

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.core.AppLanguage
import com.example.ui.components.AiTextNormalizer
import java.util.Locale
import java.util.UUID

private val CODE_FENCE_REGEX = Regex("```[a-zA-Z0-9_+\\-]*")
private val IMAGE_MD_REGEX = Regex("!\\[([^\\]]*)\\]\\([^)]+\\)")
private val LINK_MD_REGEX = Regex("\\[([^\\]]+)\\]\\([^)]+\\)")
private val HEADING_MD_REGEX = Regex("(?m)^\\s{0,3}#{1,6}\\s*")
private val BLOCKQUOTE_MD_REGEX = Regex("(?m)^\\s*>+\\s*")
private val HR_MD_REGEX = Regex("(?m)^\\s*([-*_])(?:\\s*\\1){2,}\\s*$")
private val BULLET_MD_REGEX = Regex("(?m)^\\s*(?:[-*+•]|\\d+[.)])\\s+")
private val ASTERISK_MD_REGEX = Regex("(?<!\\s)\\*+|\\*+(?!\\s)")
private val UNDERLINE_MD_REGEX = Regex("(?<!\\w)_+|_+(?!\\w)")
private val MULTI_SPACE_REGEX = Regex("[ \\t]+")
private val MULTI_PUNCT_SPACE_REGEX = Regex("\\s+([.,!?;:])")

/**
 * Strips Markdown formatting so Android TextToSpeech reads replies naturally.
 */
fun stripMarkdownForSpeech(text: String): String {
    if (text.isBlank()) return ""
    var cleaned = AiTextNormalizer.prepareRawMessage(text, isStreaming = false)
        .replace(CODE_FENCE_REGEX, " ")
        .let { AiTextNormalizer.normalizeProse(it) }
        .replace(HR_MD_REGEX, " ")
        .replace("`", "")
        .replace(IMAGE_MD_REGEX, "$1")
        .replace(LINK_MD_REGEX, "$1")
        .replace(HEADING_MD_REGEX, "")
        .replace(BLOCKQUOTE_MD_REGEX, "")
        .replace(BULLET_MD_REGEX, "")
        .replace("~~", "")
        .replace(ASTERISK_MD_REGEX, "")
        .replace(UNDERLINE_MD_REGEX, "")
        .replace("\r\n", "\n")

    val lines = cleaned.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    cleaned = buildString {
        lines.forEachIndexed { index, line ->
            append(line)
            if (index < lines.lastIndex) {
                val last = line.last()
                if (last in charArrayOf('.', '!', '?', '…', ':', ';')) {
                    append(' ')
                } else {
                    append(". ")
                }
            }
        }
    }
    return cleaned
        .replace(MULTI_SPACE_REGEX, " ")
        .replace(MULTI_PUNCT_SPACE_REGEX, "$1")
        .trim()
}

/**
 * Extracts the next complete speakable sentence from a streaming [fullText] starting at [consumedLength].
 * Returns the cleaned sentence and the updated cursor index inside [fullText], or null if more text is needed.
 */
fun extractNextSpeakableSentence(
    fullText: String,
    consumedLength: Int,
    softChunkLimit: Int = 160
): Pair<String, Int>? {
    var cursor = consumedLength.coerceAtLeast(0)
    while (cursor < fullText.length) {
        while (cursor < fullText.length && fullText[cursor].isWhitespace()) {
            cursor++
        }
        if (cursor >= fullText.length) return null

        val remaining = fullText.substring(cursor)
        var breakOffset = -1

        for (i in remaining.indices) {
            val ch = remaining[i]
            if (ch == '\n') {
                breakOffset = i + 1
                while (breakOffset < remaining.length && remaining[breakOffset] == '\n') {
                    breakOffset++
                }
                break
            }
            if (ch == '.' || ch == '!' || ch == '?' || ch == '…') {
                var end = i + 1
                while (end < remaining.length && remaining[end] in charArrayOf('.', '!', '?', '…')) {
                    end++
                }
                val followedByWhitespace = end < remaining.length && remaining[end].isWhitespace()
                if (followedByWhitespace) {
                    val beforeDot = remaining.substring(0, i).trim()
                    val isNumberedListMarker = ch == '.' && end == i + 1 &&
                        beforeDot.isNotEmpty() && beforeDot.length <= 3 && beforeDot.all { it.isDigit() }
                    if (!isNumberedListMarker) {
                        breakOffset = end
                        break
                    }
                }
            }
        }

        if (breakOffset < 0 && remaining.length >= softChunkLimit) {
            val windowEnd = softChunkLimit.coerceAtMost(remaining.length - 1)
            val minBreak = (softChunkLimit / 2).coerceAtLeast(24)
            var softIdx = -1
            for (i in windowEnd downTo minBreak) {
                val ch = remaining[i]
                if (ch == ',' || ch == ';' || ch == ':') {
                    softIdx = i + 1
                    break
                }
            }
            if (softIdx < 0) {
                for (i in windowEnd downTo minBreak) {
                    if (remaining[i].isWhitespace()) {
                        softIdx = i + 1
                        break
                    }
                }
            }
            if (softIdx > 0) {
                breakOffset = softIdx
            }
        }

        if (breakOffset <= 0) return null

        val rawChunk = remaining.substring(0, breakOffset)
        cursor += breakOffset
        val speakable = stripMarkdownForSpeech(rawChunk)
        if (speakable.isNotBlank()) {
            return speakable to cursor
        }
    }
    return null
}

/**
 * Coordinates Android SpeechRecognizer and TextToSpeech on the main thread for voice messages
 * and hands-free voice call conversations with LTB AI.
 */
class VoiceConversationController(context: Context) {
    private data class PendingUtterance(
        val text: String,
        val flush: Boolean,
        val utteranceId: String,
        val onDone: (() -> Unit)?
    )

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsInitializing = false
    private var ttsReady = false
    private var released = false
    private var currentLocale: Locale = Locale.FRENCH

    private val pendingUtterances = mutableListOf<PendingUtterance>()
    private val activeUtteranceIds = mutableSetOf<String>()
    private val doneCallbacks = mutableMapOf<String, () -> Unit>()

    var onSpeakingStateChanged: ((Boolean) -> Unit)? = null

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun warmUp(language: AppLanguage) {
        runOnMain {
            if (released) return@runOnMain
            currentLocale = localeFor(language)
            ensureTtsInitialized()
        }
    }

    fun startListening(
        language: AppLanguage,
        onReady: () -> Unit = {},
        onRmsChanged: (Float) -> Unit = {},
        onPartial: (String) -> Unit = {},
        onFinal: (String) -> Unit,
        onError: (Int) -> Unit
    ) {
        runOnMain {
            if (released) return@runOnMain
            destroyRecognizerLocked()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onError(SpeechRecognizer.ERROR_CLIENT)
                return@runOnMain
            }
            val recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            } catch (_: Exception) {
                onError(SpeechRecognizer.ERROR_CLIENT)
                return@runOnMain
            }
            speechRecognizer = recognizer
            var lastPartial = ""
            var settled = false

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onReady()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    onRmsChanged(rmsdB)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (settled) return
                    settled = true
                    if (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT && lastPartial.isNotBlank()) {
                        onFinal(lastPartial.trim())
                    } else {
                        onError(error)
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (settled) return
                    settled = true
                    val best = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }
                        ?.trim()
                        .orEmpty()
                    if (best.isNotBlank()) {
                        onFinal(best)
                    } else if (lastPartial.isNotBlank()) {
                        onFinal(lastPartial.trim())
                    } else {
                        onError(SpeechRecognizer.ERROR_NO_MATCH)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (settled) return
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }
                        ?.trim()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        lastPartial = text
                        onPartial(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val tag = languageTagFor(language)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
            }
            try {
                recognizer.startListening(intent)
            } catch (_: Exception) {
                destroyRecognizerLocked()
                onError(SpeechRecognizer.ERROR_CLIENT)
            }
        }
    }

    fun stopListening() {
        runOnMain {
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    fun cancelListening() {
        runOnMain {
            destroyRecognizerLocked()
        }
    }

    fun speak(
        text: String,
        language: AppLanguage,
        flush: Boolean = true,
        alreadyCleaned: Boolean = false,
        onDone: (() -> Unit)? = null
    ) {
        val cleaned = if (alreadyCleaned) text.trim() else stripMarkdownForSpeech(text)
        runOnMain {
            if (released) return@runOnMain
            currentLocale = localeFor(language)
            if (cleaned.isBlank()) {
                if (flush) {
                    clearSpeechQueueLocked()
                }
                onDone?.invoke()
                return@runOnMain
            }
            val segments = splitForTtsLimit(cleaned)
            if (flush) {
                clearSpeechQueueLocked()
            }
            segments.forEachIndexed { index, segment ->
                val isFirst = index == 0
                val isLast = index == segments.lastIndex
                val utteranceId = "ltb_tts_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val item = PendingUtterance(
                    text = segment,
                    flush = flush && isFirst,
                    utteranceId = utteranceId,
                    onDone = if (isLast) onDone else null
                )
                if (ttsReady && tts != null) {
                    enqueueToTtsLocked(item)
                } else {
                    pendingUtterances.add(item)
                    onSpeakingStateChanged?.invoke(true)
                    ensureTtsInitialized()
                }
            }
        }
    }

    fun stopSpeaking() {
        runOnMain {
            clearSpeechQueueLocked()
        }
    }

    fun release() {
        runOnMain {
            released = true
            destroyRecognizerLocked()
            pendingUtterances.clear()
            doneCallbacks.clear()
            activeUtteranceIds.clear()
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ttsReady = false
            ttsInitializing = false
            onSpeakingStateChanged = null
        }
    }

    private fun ensureTtsInitialized() {
        if (ttsReady || ttsInitializing || released) return
        ttsInitializing = true
        try {
            tts = TextToSpeech(appContext) { status ->
                runOnMain {
                    ttsInitializing = false
                    if (released) {
                        runCatching { tts?.shutdown() }
                        tts = null
                        return@runOnMain
                    }
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        tts?.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        tts?.setSpeechRate(1.03f)
                        applyLocaleLocked(currentLocale)
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                runOnMain {
                                    if (!released) {
                                        onSpeakingStateChanged?.invoke(true)
                                    }
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                handleUtteranceFinished(utteranceId)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                handleUtteranceFinished(utteranceId)
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                handleUtteranceFinished(utteranceId)
                            }
                        })
                        val queued = pendingUtterances.toList()
                        pendingUtterances.clear()
                        queued.forEach { enqueueToTtsLocked(it) }
                    } else {
                        val failed = pendingUtterances.toList()
                        pendingUtterances.clear()
                        failed.forEach { it.onDone?.invoke() }
                        onSpeakingStateChanged?.invoke(false)
                    }
                }
            }
        } catch (_: Exception) {
            ttsInitializing = false
            val failed = pendingUtterances.toList()
            pendingUtterances.clear()
            failed.forEach { it.onDone?.invoke() }
            onSpeakingStateChanged?.invoke(false)
        }
    }

    private fun applyLocaleLocked(locale: Locale) {
        val engine = tts ?: return
        val result = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { engine.setLanguage(Locale.getDefault()) }
        }
    }

    private fun enqueueToTtsLocked(item: PendingUtterance) {
        val engine = tts ?: return
        applyLocaleLocked(currentLocale)
        activeUtteranceIds.add(item.utteranceId)
        if (item.onDone != null) {
            doneCallbacks[item.utteranceId] = item.onDone
        }
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val mode = if (item.flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val code = runCatching { engine.speak(item.text, mode, params, item.utteranceId) }
            .getOrDefault(TextToSpeech.ERROR)
        if (code == TextToSpeech.ERROR) {
            handleUtteranceFinished(item.utteranceId)
        } else {
            onSpeakingStateChanged?.invoke(true)
        }
    }

    private fun handleUtteranceFinished(utteranceId: String?) {
        runOnMain {
            if (released) return@runOnMain
            if (utteranceId != null) {
                activeUtteranceIds.remove(utteranceId)
                val callback = doneCallbacks.remove(utteranceId)
                callback?.invoke()
            }
            if (activeUtteranceIds.isEmpty() && pendingUtterances.isEmpty()) {
                onSpeakingStateChanged?.invoke(false)
            }
        }
    }

    private fun clearSpeechQueueLocked() {
        val wasActive = activeUtteranceIds.isNotEmpty() || pendingUtterances.isNotEmpty()
        pendingUtterances.clear()
        doneCallbacks.clear()
        activeUtteranceIds.clear()
        runCatching { tts?.stop() }
        if (wasActive) {
            onSpeakingStateChanged?.invoke(false)
        }
    }

    private fun destroyRecognizerLocked() {
        val active = speechRecognizer
        speechRecognizer = null
        runCatching { active?.cancel() }
        runCatching { active?.destroy() }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun splitForTtsLimit(text: String): List<String> {
        if (text.length <= MAX_TTS_SEGMENT_LEN) return listOf(text)
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            val end = (start + MAX_TTS_SEGMENT_LEN).coerceAtMost(text.length)
            if (end == text.length) {
                result.add(text.substring(start).trim())
                break
            }
            val splitAt = text.lastIndexOf(' ', end).takeIf { it > start + 100 } ?: end
            result.add(text.substring(start, splitAt).trim())
            start = splitAt
            while (start < text.length && text[start].isWhitespace()) start++
        }
        return result.filter { it.isNotEmpty() }
    }

    companion object {
        private const val MAX_TTS_SEGMENT_LEN = 3200

        fun localeFor(language: AppLanguage): Locale = when (language) {
            AppLanguage.FR -> Locale.FRENCH
            AppLanguage.EN -> Locale.US
            AppLanguage.PT -> Locale.forLanguageTag("pt-PT")
            AppLanguage.ES -> Locale.forLanguageTag("es-ES")
            AppLanguage.SG -> Locale.FRENCH
        }

        fun languageTagFor(language: AppLanguage): String = when (language) {
            AppLanguage.FR -> "fr-FR"
            AppLanguage.EN -> "en-US"
            AppLanguage.PT -> "pt-PT"
            AppLanguage.ES -> "es-ES"
            AppLanguage.SG -> "fr-FR"
        }
    }
}
