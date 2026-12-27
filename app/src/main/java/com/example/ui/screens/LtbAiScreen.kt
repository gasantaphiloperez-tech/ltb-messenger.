package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchDateFilter
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSearchResult
import com.example.data.model.AiSearchRoleFilter
import com.example.data.model.AiSearchTypeFilter
import com.example.data.model.AiSession
import com.example.data.model.AiStreamState
import com.example.data.model.AiStudyMode
import com.example.data.model.SeasonalEffectMode
import com.example.data.model.UiState
import com.example.tools.AiImageStorage
import com.example.tools.DocumentGenerators
import com.example.tools.VoiceConversationController
import com.example.tools.extractNextSpeakableSentence
import com.example.tools.stripMarkdownForSpeech
import com.example.ui.components.HighlightedText
import com.example.ui.components.LtbAiVoiceCallOverlay
import com.example.ui.components.LtbBrandMark
import com.example.ui.components.LtbPillBadge
import com.example.ui.components.MessageActionsDialog
import com.example.ui.components.RichAiMessageContent
import com.example.ui.components.SeasonalChatBackdrop
import com.example.ui.components.SeasonalComposerBox
import com.example.ui.components.VoiceCallPhase
import com.example.ui.components.cleanMarkdownForCopy
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.readClipboardText
import com.example.viewmodel.AiAssistantViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private enum class PendingAiAudioAction { DICTATE, VOICE_CALL }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun LtbAiScreen(
    sessionsState: UiState<List<AiSession>>,
    currentSession: AiSession?,
    messages: List<AiMessage>,
    streamState: AiStreamState,
    highlightedMessageId: String?,
    searchQuery: AiSearchQuery,
    searchResults: List<AiSearchResult>,
    initialOpenSearch: Boolean = false,
    onSelectSession: (String, String?) -> Unit,
    onClearHighlight: () -> Unit,
    onCreateNewSession: (String) -> Unit,
    onTogglePin: (AiSession) -> Unit,
    onDeleteSession: (AiSession) -> Unit,
    onSendPrompt: (
        prompt: String,
        language: AppLanguage,
        attachmentType: String,
        attachmentName: String?,
        attachedImage: Bitmap?,
        docContext: String?
    ) -> Unit,
    onSearchKeywordsChange: (String) -> Unit,
    onSearchRoleFilterChange: (AiSearchRoleFilter) -> Unit,
    onSearchTypeFilterChange: (AiSearchTypeFilter) -> Unit,
    onSearchDateFilterChange: (AiSearchDateFilter) -> Unit,
    onOpenTool: (AppToolRoute) -> Unit,
    hasUserApiKey: Boolean = false,
    onSaveAiApiKey: (String) -> Unit = {},
    studyMode: AiStudyMode = AiStudyMode.COACH,
    onStudyModeChange: (AiStudyMode) -> Unit = {},
    seasonalEffectMode: SeasonalEffectMode = SeasonalEffectMode.AUTO,
    onDeleteMessage: (AiMessage) -> Unit = {},
    onCancelTurn: () -> Unit = {},
    onSendVoicePrompt: (prompt: String, language: AppLanguage) -> Unit = { p, l ->
        onSendPrompt(p, l, "none", null, null, null)
    },
    localImages: Map<String, Bitmap> = emptyMap(),
    isGeneratingImage: Boolean = false,
    onGenerateImage: (prompt: String, language: AppLanguage, inputImage: Bitmap?, inputImageName: String?) -> Unit = { _, _, _, _ -> },
    onLoadLocalImages: (List<AiMessage>) -> Unit = {},
    onOpenMemoryAndTasks: () -> Unit = {},
    toolBanner: String? = null,
    onClearToolBanner: () -> Unit = {}
) {
    val activeSeason = remember(seasonalEffectMode) { seasonalEffectMode.resolve() }
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val currentStrings by rememberUpdatedState(strings)
    val currentLanguage by rememberUpdatedState(language)
    val currentOnSendPrompt by rememberUpdatedState(onSendPrompt)
    val currentOnSendVoicePrompt by rememberUpdatedState(onSendVoicePrompt)

    var promptInput by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedImageName by remember { mutableStateOf<String?>(null) }
    var attachedDocName by remember { mutableStateOf<String?>(null) }
    var attachedDocText by remember { mutableStateOf<String?>(null) }
    var attachedDocType by remember { mutableStateOf("none") }
    var imageGenMode by remember { mutableStateOf(false) }
    var isComposerFocused by remember { mutableStateOf(false) }

    var showSearchPanel by remember(initialOpenSearch) { mutableStateOf(initialOpenSearch) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var showAttachDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var revealKeyDraft by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<AiMessage?>(null) }

    // Voice conversation & TTS state
    val voiceController = remember(context) { VoiceConversationController(context) }
    var isDictating by remember { mutableStateOf(false) }
    var isVoiceCallActive by remember { mutableStateOf(false) }
    var voiceCallPhase by remember { mutableStateOf(VoiceCallPhase.IDLE) }
    var voiceCallMuted by remember { mutableStateOf(false) }
    var voiceCallRms by remember { mutableStateOf(0f) }
    var voiceCallUserText by remember { mutableStateOf("") }
    var voiceCallAiText by remember { mutableStateOf("") }
    var voiceCallError by remember { mutableStateOf<String?>(null) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var isTtsSpeaking by remember { mutableStateOf(false) }
    var pendingAudioAction by remember { mutableStateOf<PendingAiAudioAction?>(null) }

    // Monotonic tracking prevents speaking stale Success replies or reopening mic after hang-up
    var awaitingVoiceTurnReply by remember { mutableStateOf(false) }
    var voiceTurnStartedGenerating by remember { mutableStateOf(false) }
    var consumedSpeechLen by remember { mutableStateOf(0) }
    var queuedAnySpeechForTurn by remember { mutableStateOf(false) }
    var activeCallSessionId by remember { mutableStateOf(0) }
    var pendingCallResumeToken by remember { mutableStateOf<Int?>(null) }
    var consecutiveNoMatch by remember { mutableStateOf(0) }

    DisposableEffect(voiceController) {
        voiceController.onSpeakingStateChanged = { speaking ->
            isTtsSpeaking = speaking
            if (!speaking) {
                speakingMessageId = null
            }
        }
        onDispose { voiceController.release() }
    }

    fun beginVoiceCallListening(sessionToken: Int) {
        if (!isVoiceCallActive || voiceCallMuted || sessionToken != activeCallSessionId) return
        voiceController.stopSpeaking()
        speakingMessageId = null
        voiceCallError = null
        voiceCallPhase = VoiceCallPhase.LISTENING
        voiceCallRms = 0f
        voiceController.startListening(
            language = currentLanguage,
            onReady = {
                if (isVoiceCallActive && sessionToken == activeCallSessionId) {
                    voiceCallPhase = VoiceCallPhase.LISTENING
                }
            },
            onRmsChanged = { rms ->
                if (isVoiceCallActive && sessionToken == activeCallSessionId) {
                    voiceCallRms = rms
                }
            },
            onPartial = { partial ->
                if (isVoiceCallActive && sessionToken == activeCallSessionId) {
                    consecutiveNoMatch = 0
                    voiceCallUserText = partial
                }
            },
            onFinal = { spoken ->
                if (!isVoiceCallActive || sessionToken != activeCallSessionId) return@startListening
                consecutiveNoMatch = 0
                voiceCallUserText = spoken
                voiceCallAiText = ""
                voiceCallRms = 0f
                voiceCallPhase = VoiceCallPhase.THINKING
                awaitingVoiceTurnReply = true
                voiceTurnStartedGenerating = false
                consumedSpeechLen = 0
                queuedAnySpeechForTurn = false
                pendingCallResumeToken = null
                onClearHighlight()
                currentOnSendVoicePrompt(spoken, currentLanguage)
            },
            onError = { code ->
                if (!isVoiceCallActive || sessionToken != activeCallSessionId) return@startListening
                voiceCallRms = 0f
                if (voiceCallMuted) {
                    voiceCallPhase = VoiceCallPhase.MUTED
                } else if (
                    (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                    consecutiveNoMatch < 2
                ) {
                    consecutiveNoMatch++
                    coroutineScope.launch {
                        delay(400L)
                        if (isVoiceCallActive && !voiceCallMuted && sessionToken == activeCallSessionId && voiceCallPhase == VoiceCallPhase.LISTENING) {
                            beginVoiceCallListening(sessionToken)
                        }
                    }
                } else if (code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    voiceCallError = currentStrings.voicePermissionRequired
                    voiceCallPhase = VoiceCallPhase.ERROR
                } else {
                    voiceCallError = null
                    voiceCallPhase = VoiceCallPhase.IDLE
                }
            }
        )
    }

    fun startVoiceCall() {
        if (!voiceController.isRecognitionAvailable()) {
            Toast.makeText(context, currentStrings.voiceCallUnavailable, Toast.LENGTH_LONG).show()
            return
        }
        isDictating = false
        voiceController.warmUp(currentLanguage)
        activeCallSessionId++
        val token = activeCallSessionId
        isVoiceCallActive = true
        voiceCallMuted = false
        voiceCallUserText = ""
        voiceCallAiText = ""
        voiceCallError = null
        voiceCallRms = 0f
        consecutiveNoMatch = 0
        awaitingVoiceTurnReply = false
        voiceTurnStartedGenerating = false
        pendingCallResumeToken = null
        beginVoiceCallListening(token)
    }

    fun endVoiceCall() {
        activeCallSessionId++
        isVoiceCallActive = false
        voiceCallMuted = false
        voiceCallPhase = VoiceCallPhase.IDLE
        voiceCallRms = 0f
        voiceCallError = null
        awaitingVoiceTurnReply = false
        voiceTurnStartedGenerating = false
        pendingCallResumeToken = null
        voiceController.cancelListening()
        voiceController.stopSpeaking()
        onCancelTurn()
    }

    fun startSingleVoiceMessage() {
        if (!voiceController.isRecognitionAvailable()) {
            Toast.makeText(context, currentStrings.voiceCallUnavailable, Toast.LENGTH_LONG).show()
            return
        }
        voiceController.stopSpeaking()
        speakingMessageId = null
        voiceController.warmUp(currentLanguage)
        isDictating = true
        voiceController.startListening(
            language = currentLanguage,
            onPartial = { partial ->
                if (isDictating) promptInput = partial
            },
            onFinal = { spoken ->
                isDictating = false
                promptInput = ""
                attachedBitmap = null
                attachedImageName = null
                attachedDocName = null
                attachedDocText = null
                attachedDocType = "none"
                awaitingVoiceTurnReply = true
                voiceTurnStartedGenerating = false
                consumedSpeechLen = 0
                queuedAnySpeechForTurn = false
                pendingCallResumeToken = null
                onClearHighlight()
                currentOnSendPrompt(spoken, currentLanguage, "none", null, null, null)
            },
            onError = { code ->
                isDictating = false
                val msg = if (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    currentStrings.voiceRecordTooShort
                } else {
                    currentStrings.voiceRecordError
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAudioAction
        pendingAudioAction = null
        if (granted) {
            when (action) {
                PendingAiAudioAction.DICTATE -> startSingleVoiceMessage()
                PendingAiAudioAction.VOICE_CALL -> startVoiceCall()
                null -> Unit
            }
        } else {
            Toast.makeText(context, currentStrings.voicePermissionRequired, Toast.LENGTH_SHORT).show()
        }
    }

    fun requestAudioAndRun(action: PendingAiAudioAction) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            when (action) {
                PendingAiAudioAction.DICTATE -> startSingleVoiceMessage()
                PendingAiAudioAction.VOICE_CALL -> startVoiceCall()
            }
        } else {
            pendingAudioAction = action
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Stream sentences directly into TTS for voice messages and hands-free voice call
    LaunchedEffect(streamState, awaitingVoiceTurnReply) {
        if (!awaitingVoiceTurnReply) return@LaunchedEffect
        when (streamState) {
            is AiStreamState.Loading -> {
                voiceTurnStartedGenerating = true
                if (isVoiceCallActive) voiceCallPhase = VoiceCallPhase.THINKING
            }
            is AiStreamState.Streaming -> {
                voiceTurnStartedGenerating = true
                if (isVoiceCallActive) voiceCallAiText = streamState.text
                while (true) {
                    val extracted = extractNextSpeakableSentence(streamState.text, consumedSpeechLen) ?: break
                    val (sentence, nextCursor) = extracted
                    consumedSpeechLen = nextCursor
                    val shouldFlush = !queuedAnySpeechForTurn
                    queuedAnySpeechForTurn = true
                    if (isVoiceCallActive) voiceCallPhase = VoiceCallPhase.SPEAKING
                    voiceController.speak(
                        text = sentence,
                        language = currentLanguage,
                        flush = shouldFlush,
                        alreadyCleaned = true
                    )
                }
            }
            is AiStreamState.Success -> {
                if (!voiceTurnStartedGenerating) return@LaunchedEffect
                awaitingVoiceTurnReply = false
                voiceTurnStartedGenerating = false
                val inCall = isVoiceCallActive
                val token = activeCallSessionId
                if (inCall) voiceCallAiText = streamState.text
                val safeCursor = consumedSpeechLen.coerceIn(0, streamState.text.length)
                val cleanedTail = stripMarkdownForSpeech(streamState.text.substring(safeCursor))
                val scheduleResume: () -> Unit = {
                    if (inCall && isVoiceCallActive && token == activeCallSessionId) {
                        if (voiceCallMuted) {
                            voiceCallPhase = VoiceCallPhase.MUTED
                        } else {
                            coroutineScope.launch {
                                delay(420L)
                                if (isVoiceCallActive && !voiceCallMuted && token == activeCallSessionId) {
                                    beginVoiceCallListening(token)
                                }
                            }
                        }
                    }
                }
                if (cleanedTail.isNotBlank()) {
                    val shouldFlush = !queuedAnySpeechForTurn
                    queuedAnySpeechForTurn = true
                    if (inCall) voiceCallPhase = VoiceCallPhase.SPEAKING
                    voiceController.speak(
                        text = cleanedTail,
                        language = currentLanguage,
                        flush = shouldFlush,
                        alreadyCleaned = true,
                        onDone = scheduleResume
                    )
                } else if (queuedAnySpeechForTurn && inCall) {
                    pendingCallResumeToken = token
                } else {
                    scheduleResume()
                }
            }
            is AiStreamState.Error -> {
                if (!voiceTurnStartedGenerating) return@LaunchedEffect
                awaitingVoiceTurnReply = false
                voiceTurnStartedGenerating = false
                if (isVoiceCallActive) {
                    voiceCallError = streamState.message
                    voiceCallPhase = VoiceCallPhase.ERROR
                }
            }
            AiStreamState.Idle -> Unit
        }
    }

    LaunchedEffect(isTtsSpeaking, pendingCallResumeToken, isVoiceCallActive, voiceCallMuted, activeCallSessionId) {
        val token = pendingCallResumeToken
        if (!isTtsSpeaking && token != null && isVoiceCallActive && token == activeCallSessionId) {
            pendingCallResumeToken = null
            if (voiceCallMuted) {
                voiceCallPhase = VoiceCallPhase.MUTED
            } else {
                delay(420L)
                if (isVoiceCallActive && !voiceCallMuted && token == activeCallSessionId) {
                    beginVoiceCallListening(token)
                }
            }
        }
    }

    val listState = rememberLazyListState()

    BackHandler(enabled = showSearchPanel) {
        showSearchPanel = false
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = DocumentGenerators.decodeUriToBitmap(context, uri)
            if (bmp != null) {
                attachedBitmap = bmp
                attachedImageName = "image_${System.currentTimeMillis() % 10000}.jpg"
                attachedDocType = "image"
            }
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val parsed = DocumentGenerators.parseDocumentUri(context, uri)
            attachedDocName = parsed.fileName
            attachedDocText = parsed.extractedText
            attachedDocType = if (parsed.fileName.lowercase().endsWith(".pdf")) "pdf" else "document"
            if (parsed.firstPagePreview != null && attachedBitmap == null) {
                attachedBitmap = parsed.firstPagePreview
            }
        }
    }

    LaunchedEffect(messages) {
        onLoadLocalImages(messages)
    }

    // Jump-to-message scroll when navigating from Advanced Search
    LaunchedEffect(highlightedMessageId, messages) {
        if (!highlightedMessageId.isNullOrBlank() && messages.isNotEmpty()) {
            val idx = messages.indexOfFirst { it.id == highlightedMessageId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx)
            }
        }
    }

    // Auto-scroll on new messages, streaming, or errors without fighting user scrolling
    LaunchedEffect(messages.size, streamState) {
        if (highlightedMessageId == null) {
            val hasTrailingStatus = streamState !is AiStreamState.Idle && streamState !is AiStreamState.Success
            val targetIdx = if (hasTrailingStatus) messages.size else (messages.size - 1).coerceAtLeast(0)
            if (messages.isNotEmpty() || hasTrailingStatus) {
                if (streamState is AiStreamState.Streaming) {
                    val layoutInfo = listState.layoutInfo
                    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                    if (lastVisible == null || lastVisible.index == targetIdx - 1) {
                        listState.scrollToItem(targetIdx)
                    } else if (lastVisible.index >= targetIdx) {
                        val overflow = (lastVisible.offset + lastVisible.size) - layoutInfo.viewportEndOffset
                        if (overflow in 1..400) {
                            listState.scrollBy(overflow.toFloat())
                        }
                    }
                } else {
                    listState.animateScrollToItem(targetIdx)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize()
        ) {
            // Header Bar
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LtbBrandMark(size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSession?.title ?: strings.aiTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.aiSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { showSearchPanel = !showSearchPanel },
                        modifier = Modifier.testTag("ai_advanced_search_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ManageSearch,
                            contentDescription = strings.aiSearchButton,
                            tint = if (showSearchPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showSessionsSheet = true },
                        modifier = Modifier.testTag("ai_history_btn")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = strings.aiSessionsDrawer)
                    }
                    IconButton(
                        onClick = onOpenMemoryAndTasks,
                        modifier = Modifier.testTag("ai_memory_tasks_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = "Mémoire et tâches LTB AI"
                        )
                    }
                    IconButton(
                        onClick = { showToolsDialog = true },
                        modifier = Modifier.testTag("ai_tools_menu_btn")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = strings.aiToolsTitle)
                    }
                    IconButton(
                        onClick = { onCreateNewSession(strings.aiNewSession) },
                        modifier = Modifier.testTag("ai_new_session_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.aiNewSession)
                    }
                }
            }

            // Dismissible confirmation banner when a function-calling tool saves memory or queues a task
            AnimatedVisibility(visible = !toolBanner.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = toolBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenMemoryAndTasks) {
                            Text("Voir")
                        }
                        IconButton(onClick = onClearToolBanner) {
                            Icon(Icons.Filled.Close, contentDescription = "Fermer", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Expandable Advanced Search Panel
            AnimatedVisibility(visible = showSearchPanel) {
                AiAdvancedSearchPanel(
                    query = searchQuery,
                    results = searchResults,
                    onKeywordsChange = onSearchKeywordsChange,
                    onRoleChange = onSearchRoleFilterChange,
                    onTypeChange = onSearchTypeFilterChange,
                    onDateChange = onSearchDateFilterChange,
                    onClose = { showSearchPanel = false },
                    onSelectResult = { result ->
                        showSearchPanel = false
                        onSelectSession(result.message.sessionId, result.message.id)
                    }
                )
            }

            if (!showSearchPanel) {
                // Study Mode Selector
                LazyRow(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AiStudyMode.entries) { mode ->
                        val (label, icon) = when (mode) {
                            AiStudyMode.FAST -> strings.aiModeFast to Icons.Filled.Bolt
                            AiStudyMode.COACH -> strings.aiModeCoach to Icons.Filled.School
                            AiStudyMode.DETAILED -> strings.aiModeDetailed to Icons.Filled.MenuBook
                        }
                        FilterChip(
                            selected = studyMode == mode,
                            onClick = { onStudyModeChange(mode) },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("ai_mode_${mode.storageKey}")
                        )
                    }
                }

                // Quick Academic Prompts
                val quickPrompts = listOf(
                    strings.aiPromptExplainLesson to "${strings.aiPromptExplainLesson}: ",
                    strings.aiPromptHomework to "${strings.aiPromptHomework}: ",
                    strings.aiPromptMath to "${strings.aiPromptMath}: ",
                    strings.aiPromptTranslate to "${strings.aiPromptTranslate} (Français / Sango / English / Português / Español): ",
                    strings.aiPromptCorrectText to "${strings.aiPromptCorrectText}: ",
                    strings.aiPromptExamPrep to "${strings.aiPromptExamPrep}: "
                )

                LazyRow(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "quick_gen_image") {
                        FilterChip(
                            selected = imageGenMode,
                            onClick = { imageGenMode = !imageGenMode },
                            label = {
                                Text(if (attachedBitmap != null) "Corriger image" else "Créer une image")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("ai_image_mode_chip")
                        )
                    }
                    item(key = "quick_gen_circuit") {
                        AssistChip(
                            onClick = {
                                imageGenMode = false
                                promptInput = "Fais-moi un schéma électrique complet avec légende et valeurs pour : "
                            },
                            label = { Text("Schéma électrique") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("ai_circuit_chip")
                        )
                    }
                    item(key = "quick_gen_diagram") {
                        AssistChip(
                            onClick = {
                                imageGenMode = false
                                promptInput = "Fais-moi un schéma clair sur : "
                            },
                            label = { Text("Créer un schéma") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AccountTree,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("ai_diagram_chip")
                        )
                    }
                    items(quickPrompts) { (label, prefix) ->
                        AssistChip(
                            onClick = {
                                imageGenMode = false
                                promptInput = prefix
                            },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }

                if (!com.example.BuildConfig.DEBUG &&
                    !hasUserApiKey &&
                    com.example.BuildConfig.LTB_AI_RELAY_URL.isBlank()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.aiKeyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { showApiKeyDialog = true },
                                modifier = Modifier.testTag("ai_banner_activate_key_btn")
                            ) {
                                Text(strings.aiActivateShort)
                            }
                        }
                    }
                }

                // Messages List
                Box(modifier = Modifier.weight(1f)) {
                    SeasonalChatBackdrop(season = activeSeason, subtle = true)
                    if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            LtbBrandMark(size = 64.dp)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = strings.aiTitle,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.aiAskPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isUser = msg.role == "user"
                                val isHighlighted = msg.id == highlightedMessageId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    val msgBitmap = localImages[msg.id]
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = when {
                                            isHighlighted -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.96f)
                                            isUser -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f)
                                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                                        },
                                        tonalElevation = if (isUser) 0.dp else 1.dp,
                                        modifier = Modifier
                                            .widthIn(max = 340.dp)
                                            .then(
                                                if (isHighlighted) {
                                                    Modifier.border(
                                                        2.dp,
                                                        MaterialTheme.colorScheme.tertiary,
                                                        RoundedCornerShape(18.dp)
                                                    )
                                                } else Modifier
                                            )
                                            .combinedClickable(
                                                onClick = { if (isHighlighted) onClearHighlight() },
                                                onLongClick = { selectedMessage = msg }
                                            )
                                            .testTag("ai_msg_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = if (isUser && msgBitmap == null) 12.dp else 4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isUser) "Vous" else strings.aiTitle,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (!msg.attachmentName.isNullOrBlank()) {
                                                    LtbPillBadge(label = msg.attachmentName)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            if (msgBitmap != null) {
                                                Image(
                                                    bitmap = msgBitmap.asImageBitmap(),
                                                    contentDescription = msg.attachmentName ?: "Image LTB AI",
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 120.dp, max = 320.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                            }
                                            if (isUser) {
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            } else if (msg.text.isNotBlank()) {
                                                RichAiMessageContent(
                                                    text = msg.text,
                                                    isStreaming = false,
                                                    copiedLabel = strings.copiedMessage
                                                )
                                            }
                                            if (msgBitmap != null && isUser) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            AiImageStorage.shareImage(context, msg.id, msgBitmap, msg.attachmentName ?: "LTB AI Image")
                                                        },
                                                        modifier = Modifier.testTag("ai_msg_share_${msg.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Share,
                                                            contentDescription = "Partager",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (!isUser && (msg.text.isNotBlank() || msgBitmap != null)) {
                                                val isSpeakingMsg = speakingMessageId == msg.id
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (msg.text.isNotBlank()) {
                                                        IconButton(
                                                            onClick = {
                                                                copyTextToClipboard(context, cleanMarkdownForCopy(msg.text))
                                                                Toast.makeText(context, strings.copiedMessage, Toast.LENGTH_SHORT).show()
                                                            },
                                                            modifier = Modifier.testTag("ai_msg_copy_${msg.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.ContentCopy,
                                                                contentDescription = strings.copyAction,
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                if (isSpeakingMsg) {
                                                                    voiceController.stopSpeaking()
                                                                    speakingMessageId = null
                                                                } else {
                                                                    speakingMessageId = msg.id
                                                                    voiceController.speak(msg.text, language, flush = true)
                                                                }
                                                            },
                                                            modifier = Modifier.testTag("ai_msg_listen_${msg.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = if (isSpeakingMsg) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                                                contentDescription = if (isSpeakingMsg) strings.stopListeningAction else strings.listenAction,
                                                                tint = if (isSpeakingMsg) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                    if (msgBitmap != null) {
                                                        IconButton(
                                                            onClick = {
                                                                AiImageStorage.shareImage(context, msg.id, msgBitmap, msg.attachmentName ?: "LTB AI Image")
                                                            },
                                                            modifier = Modifier.testTag("ai_msg_share_${msg.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Share,
                                                                contentDescription = "Partager",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            if (isSpeakingMsg) {
                                                                voiceController.stopSpeaking()
                                                                speakingMessageId = null
                                                            }
                                                            onDeleteMessage(msg)
                                                        },
                                                        modifier = Modifier.testTag("ai_msg_delete_${msg.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.DeleteOutline,
                                                            contentDescription = strings.deleteAction,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (streamState is AiStreamState.Loading) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                        modifier = Modifier.widthIn(max = 310.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (isGeneratingImage) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Image,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Text(
                                                    text = if (isGeneratingImage) "Création de l'image en cours (30–60 s)..." else strings.aiThinking,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            } else if (streamState is AiStreamState.Streaming) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                        modifier = Modifier.widthIn(max = 340.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = strings.aiTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            RichAiMessageContent(
                                                text = streamState.text,
                                                isStreaming = true,
                                                copiedLabel = strings.copiedMessage
                                            )
                                        }
                                    }
                                }
                            } else if (streamState is AiStreamState.Error) {
                                item {
                                    val needsKeyActivation = !hasUserApiKey && (
                                        streamState.message.contains("app check", ignoreCase = true) ||
                                            streamState.message.contains("token is invalid", ignoreCase = true) ||
                                            streamState.message.contains("AIza") ||
                                            streamState.message.contains("AQ.")
                                        )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = streamState.message,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (needsKeyActivation) {
                                                Button(
                                                    onClick = { showApiKeyDialog = true },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("ai_activate_key_btn")
                                                ) {
                                                    Text(strings.aiKeyActivateButton)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Attachment preview bar
                if (attachedBitmap != null || !attachedDocName.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attachedBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = attachedImageName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Text(
                            text = attachedDocName ?: attachedImageName ?: "Attachment",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = {
                                attachedBitmap = null
                                attachedImageName = null
                                attachedDocName = null
                                attachedDocText = null
                                attachedDocType = "none"
                            }
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = strings.cancelAction)
                        }
                    }
                }

                // Input Bar with seasonal European ambient animation & idle winter ice cover
                val isBusy = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming || isGeneratingImage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    SeasonalComposerBox(
                        season = activeSeason,
                        isActive = isComposerFocused || promptInput.isNotBlank() || isBusy || isDictating,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showAttachDialog = true },
                                modifier = Modifier.testTag("ai_attach_btn")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = strings.attachMenuTitle)
                            }
                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                placeholder = {
                                    Text(
                                        text = when {
                                            isDictating -> strings.voiceListeningHint
                                            imageGenMode && attachedBitmap != null -> "Décris la correction sur l'image..."
                                            imageGenMode -> "Décris l'image à créer..."
                                            else -> strings.aiAskPlaceholder
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    disabledBorderColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { isComposerFocused = it.isFocused }
                                    .testTag("ai_prompt_input")
                            )
                            IconButton(
                                onClick = {
                                    if (isDictating) {
                                        isDictating = false
                                        voiceController.stopListening()
                                    } else {
                                        requestAudioAndRun(PendingAiAudioAction.DICTATE)
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isDictating) MaterialTheme.colorScheme.errorContainer
                                        else Color.Transparent
                                    )
                                    .testTag("ai_voice_input_btn")
                            ) {
                                Icon(
                                    imageVector = if (isDictating) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = if (isDictating) strings.voiceTapToStop else strings.voiceMessageAction,
                                    tint = if (isDictating) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            val hasContentToSend = promptInput.isNotBlank() || attachedBitmap != null || !attachedDocText.isNullOrBlank()
                            if (hasContentToSend || isBusy) {
                                IconButton(
                                    onClick = {
                                        if (isDictating) {
                                            isDictating = false
                                            voiceController.cancelListening()
                                        }
                                        awaitingVoiceTurnReply = false
                                        voiceTurnStartedGenerating = false
                                        val textToSend = promptInput
                                        val bmpToSend = attachedBitmap
                                        val docText = attachedDocText
                                        val docName = attachedDocName ?: attachedImageName
                                        val docType = attachedDocType
                                        val shouldGenerateImage = (
                                            imageGenMode ||
                                                AiAssistantViewModel.isExplicitImageGenerationPrompt(
                                                    textToSend,
                                                    hasAttachedImage = bmpToSend != null
                                                )
                                            ) && docText.isNullOrBlank() && textToSend.isNotBlank()
                                        promptInput = ""
                                        attachedBitmap = null
                                        attachedImageName = null
                                        attachedDocName = null
                                        attachedDocText = null
                                        attachedDocType = "none"
                                        imageGenMode = false
                                        onClearHighlight()
                                        if (shouldGenerateImage) {
                                            onGenerateImage(textToSend, language, bmpToSend, docName)
                                        } else {
                                            onSendPrompt(textToSend, language, docType, docName, bmpToSend, docText)
                                        }
                                    },
                                    enabled = !isBusy && hasContentToSend,
                                    modifier = Modifier.testTag("ai_send_btn")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            contentDescription = strings.aiTitle,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else {
                                IconButton(
                                    onClick = { requestAudioAndRun(PendingAiAudioAction.VOICE_CALL) },
                                    modifier = Modifier.testTag("ai_voice_call_btn")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = strings.voiceCallTitle,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSessionsSheet) {
        val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
        ModalBottomSheet(onDismissRequest = { showSessionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.aiSessionsDrawer, style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = {
                            showSessionsSheet = false
                            onCreateNewSession(strings.aiNewSession)
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.aiNewSession)
                    }
                }

                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions, key = { it.id }) { sess ->
                        val isSelected = sess.id == currentSession?.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showSessionsSheet = false
                                    onSelectSession(sess.id, null)
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sess.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (sess.lastSnippet.isNotBlank()) {
                                        Text(
                                            text = sess.lastSnippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = { onTogglePin(sess) }) {
                                    Icon(
                                        Icons.Filled.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (sess.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteSession(sess) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.deleteAction)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showToolsDialog) {
        val toolItems = listOf(
            AppToolRoute.CALCULATOR to strings.toolCalculator,
            AppToolRoute.WORD_GEN to strings.toolWordGen,
            AppToolRoute.PDF_GEN to strings.toolPdfGen,
            AppToolRoute.DOC_READER to strings.toolDocReader,
            AppToolRoute.APK_BUILDER to strings.toolApkBuilder
        )
        AlertDialog(
            onDismissRequest = { showToolsDialog = false },
            title = { Text(strings.aiToolsTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    toolItems.forEach { (route, label) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showToolsDialog = false
                                    onOpenTool(route)
                                }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showToolsDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showApiKeyDialog) {
        val trimmedKey = normalizeGeminiApiKey(apiKeyDraft)
        val isValid = isValidGeminiApiKeyFormat(trimmedKey)
        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            title = { Text(strings.aiKeySectionTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.aiKeyHint, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text(strings.aiKeyLabel) },
                        singleLine = true,
                        visualTransformation = if (revealKeyDraft) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { revealKeyDraft = !revealKeyDraft }) {
                                Icon(
                                    imageVector = if (revealKeyDraft) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = strings.aiKeyLabel
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_dialog_key_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAiApiKey(trimmedKey)
                        showApiKeyDialog = false
                        apiKeyDraft = ""
                        Toast.makeText(context, strings.aiKeySavedMessage, Toast.LENGTH_SHORT).show()
                    },
                    enabled = isValid,
                    modifier = Modifier.testTag("ai_dialog_key_save_btn")
                ) {
                    Text(strings.saveProfile)
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showAttachDialog) {
        AlertDialog(
            onDismissRequest = { showAttachDialog = false },
            title = { Text(strings.attachMenuTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showAttachDialog = false
                            val pasted = readClipboardText(context)
                            if (pasted != null) {
                                promptInput = if (promptInput.isBlank()) pasted else "$promptInput$pasted"
                            } else {
                                Toast.makeText(context, strings.clipboardEmpty, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_paste_btn")
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.pasteAction)
                    }
                    Button(
                        onClick = {
                            showAttachDialog = false
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_attach_image_btn")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.aiAttachImage)
                    }
                    Button(
                        onClick = {
                            showAttachDialog = false
                            docPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/plain"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_attach_doc_btn")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.aiAttachPdfDoc)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAttachDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    val targetMsg = selectedMessage
    if (targetMsg != null) {
        val hasText = targetMsg.text.isNotBlank()
        val isSpeakingTarget = speakingMessageId == targetMsg.id
        MessageActionsDialog(
            title = strings.messageActionsTitle,
            messageText = targetMsg.text,
            selectTextHint = strings.selectTextHint,
            isSpeaking = isSpeakingTarget,
            copyLabel = strings.copyAction,
            listenLabel = strings.listenAction,
            stopListeningLabel = strings.stopListeningAction,
            deleteForMeLabel = strings.deleteForMe,
            deleteForEveryoneLabel = null,
            cancelLabel = strings.cancelAction,
            onCopy = if (hasText) {
                {
                    val cleaned = if (targetMsg.role == "user") targetMsg.text else cleanMarkdownForCopy(targetMsg.text)
                    copyTextToClipboard(context, cleaned)
                    Toast.makeText(context, strings.copiedMessage, Toast.LENGTH_SHORT).show()
                    selectedMessage = null
                }
            } else null,
            onToggleListen = if (hasText) {
                {
                    if (isSpeakingTarget) {
                        voiceController.stopSpeaking()
                        speakingMessageId = null
                    } else {
                        speakingMessageId = targetMsg.id
                        voiceController.speak(targetMsg.text, language, flush = true)
                    }
                    selectedMessage = null
                }
            } else null,
            onDeleteForMe = {
                if (isSpeakingTarget) {
                    voiceController.stopSpeaking()
                    speakingMessageId = null
                }
                onDeleteMessage(targetMsg)
                selectedMessage = null
            },
            onDeleteForEveryone = null,
            onDismiss = { selectedMessage = null }
        )
    }

    if (isVoiceCallActive) {
        val statusLabel = when (voiceCallPhase) {
            VoiceCallPhase.LISTENING -> strings.voiceCallListening
            VoiceCallPhase.THINKING -> strings.voiceCallThinking
            VoiceCallPhase.SPEAKING -> strings.voiceCallSpeaking
            VoiceCallPhase.MUTED -> strings.voiceCallMuted
            VoiceCallPhase.IDLE -> strings.voiceCallTapToSpeak
            VoiceCallPhase.ERROR -> strings.voiceCallTapToSpeak
        }
        val hintLabel = when (voiceCallPhase) {
            VoiceCallPhase.SPEAKING, VoiceCallPhase.THINKING -> strings.voiceCallTapToInterrupt
            VoiceCallPhase.LISTENING -> strings.voiceListeningHint
            else -> ""
        }
        LtbAiVoiceCallOverlay(
            phase = voiceCallPhase,
            rmsDb = voiceCallRms,
            isMuted = voiceCallMuted,
            userTranscript = voiceCallUserText,
            aiTranscript = voiceCallAiText,
            errorMessage = voiceCallError,
            title = strings.voiceCallTitle,
            subtitle = strings.voiceCallSubtitle,
            statusLabel = statusLabel,
            hintLabel = hintLabel,
            languageNote = if (language == AppLanguage.SG) strings.voiceCallSangoNote else null,
            muteLabel = strings.voiceCallMute,
            unmuteLabel = strings.voiceCallUnmute,
            speakLabel = strings.voiceMessageAction,
            interruptLabel = strings.voiceTapToStop,
            endCallLabel = strings.voiceCallEnd,
            onOrbTap = {
                when (voiceCallPhase) {
                    VoiceCallPhase.SPEAKING, VoiceCallPhase.THINKING -> {
                        activeCallSessionId++
                        awaitingVoiceTurnReply = false
                        voiceTurnStartedGenerating = false
                        pendingCallResumeToken = null
                        voiceController.stopSpeaking()
                        onCancelTurn()
                        voiceCallMuted = false
                        consecutiveNoMatch = 0
                        beginVoiceCallListening(activeCallSessionId)
                    }
                    VoiceCallPhase.LISTENING -> {
                        voiceController.stopListening()
                    }
                    VoiceCallPhase.MUTED, VoiceCallPhase.IDLE, VoiceCallPhase.ERROR -> {
                        voiceCallMuted = false
                        consecutiveNoMatch = 0
                        activeCallSessionId++
                        beginVoiceCallListening(activeCallSessionId)
                    }
                }
            },
            onToggleMute = {
                if (voiceCallMuted) {
                    voiceCallMuted = false
                    if (voiceCallPhase == VoiceCallPhase.MUTED || voiceCallPhase == VoiceCallPhase.IDLE) {
                        consecutiveNoMatch = 0
                        activeCallSessionId++
                        beginVoiceCallListening(activeCallSessionId)
                    }
                } else {
                    voiceCallMuted = true
                    voiceController.cancelListening()
                    if (voiceCallPhase == VoiceCallPhase.LISTENING) {
                        voiceCallPhase = VoiceCallPhase.MUTED
                    }
                }
            },
            onEndCall = ::endVoiceCall
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiAdvancedSearchPanel(
    query: AiSearchQuery,
    results: List<AiSearchResult>,
    onKeywordsChange: (String) -> Unit,
    onRoleChange: (AiSearchRoleFilter) -> Unit,
    onTypeChange: (AiSearchTypeFilter) -> Unit,
    onDateChange: (AiSearchDateFilter) -> Unit,
    onClose: () -> Unit,
    onSelectResult: (AiSearchResult) -> Unit
) {
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.aiSearchTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onClose, modifier = Modifier.testTag("ai_search_close_btn")) {
                Icon(Icons.Filled.Close, contentDescription = strings.cancelAction)
            }
        }

        OutlinedTextField(
            value = query.keywords,
            onValueChange = onKeywordsChange,
            placeholder = { Text(strings.aiSearchPlaceholder) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.keywords.isNotEmpty()) {
                    IconButton(onClick = { onKeywordsChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancelAction)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_search_keyword_input")
        )

        // Role Filter Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = query.roleFilter == AiSearchRoleFilter.ALL,
                onClick = { onRoleChange(AiSearchRoleFilter.ALL) },
                label = { Text(strings.aiSearchFilterAll) }
            )
            FilterChip(
                selected = query.roleFilter == AiSearchRoleFilter.USER,
                onClick = { onRoleChange(AiSearchRoleFilter.USER) },
                label = { Text(strings.aiSearchFilterUser) }
            )
            FilterChip(
                selected = query.roleFilter == AiSearchRoleFilter.MODEL,
                onClick = { onRoleChange(AiSearchRoleFilter.MODEL) },
                label = { Text(strings.aiSearchFilterModel) }
            )
        }

        // Attachment / Topic Type Filter Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = query.typeFilter == AiSearchTypeFilter.ALL,
                onClick = { onTypeChange(AiSearchTypeFilter.ALL) },
                label = { Text(strings.aiSearchTypeAll) }
            )
            FilterChip(
                selected = query.typeFilter == AiSearchTypeFilter.IMAGE,
                onClick = { onTypeChange(AiSearchTypeFilter.IMAGE) },
                label = { Text(strings.aiSearchTypeImages) }
            )
            FilterChip(
                selected = query.typeFilter == AiSearchTypeFilter.DOCS,
                onClick = { onTypeChange(AiSearchTypeFilter.DOCS) },
                label = { Text(strings.aiSearchTypeDocs) }
            )
            FilterChip(
                selected = query.typeFilter == AiSearchTypeFilter.MATH,
                onClick = { onTypeChange(AiSearchTypeFilter.MATH) },
                label = { Text(strings.aiSearchTypeMath) }
            )
        }

        // Date Range Filter Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = query.dateFilter == AiSearchDateFilter.ALL,
                onClick = { onDateChange(AiSearchDateFilter.ALL) },
                label = { Text(strings.aiSearchDateAll) }
            )
            FilterChip(
                selected = query.dateFilter == AiSearchDateFilter.TODAY,
                onClick = { onDateChange(AiSearchDateFilter.TODAY) },
                label = { Text(strings.aiSearchDateToday) }
            )
            FilterChip(
                selected = query.dateFilter == AiSearchDateFilter.LAST_7_DAYS,
                onClick = { onDateChange(AiSearchDateFilter.LAST_7_DAYS) },
                label = { Text(strings.aiSearchDate7d) }
            )
            FilterChip(
                selected = query.dateFilter == AiSearchDateFilter.LAST_30_DAYS,
                onClick = { onDateChange(AiSearchDateFilter.LAST_30_DAYS) },
                label = { Text(strings.aiSearchDate30d) }
            )
        }

        Text(
            text = "${results.size} ${strings.aiSearchResultsCount}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.aiSearchNoResults,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(results, key = { it.message.id }) { res ->
                    val dateStr = res.message.createdAt?.toDate()?.let {
                        SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(it)
                    } ?: ""
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectResult(res) }
                            .testTag("ai_search_result_${res.message.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = res.sessionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                LtbPillBadge(
                                    label = if (res.message.role == "user") strings.aiSearchFilterUser else strings.aiTitle
                                )
                            }
                            HighlightedText(
                                text = res.snippet,
                                keywords = query.keywords,
                                maxLines = 3
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = strings.aiSearchJumpToMsg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
