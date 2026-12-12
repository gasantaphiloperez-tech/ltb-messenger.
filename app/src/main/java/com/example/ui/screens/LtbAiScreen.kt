package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.data.model.UiState
import com.example.tools.DocumentGenerators
import com.example.ui.components.HighlightedText
import com.example.ui.components.LtbBrandMark
import com.example.ui.components.LtbPillBadge
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onSaveAiApiKey: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current

    var promptInput by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedImageName by remember { mutableStateOf<String?>(null) }
    var attachedDocName by remember { mutableStateOf<String?>(null) }
    var attachedDocText by remember { mutableStateOf<String?>(null) }
    var attachedDocType by remember { mutableStateOf("none") }

    var showSearchPanel by remember(initialOpenSearch) { mutableStateOf(initialOpenSearch) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var revealKeyDraft by remember { mutableStateOf(false) }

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

    // Jump-to-message scroll when navigating from Advanced Search
    LaunchedEffect(highlightedMessageId, messages) {
        if (!highlightedMessageId.isNullOrBlank() && messages.isNotEmpty()) {
            val idx = messages.indexOfFirst { it.id == highlightedMessageId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx)
            }
        }
    }

    // Auto-scroll on new messages, streaming, or errors
    LaunchedEffect(messages.size, streamState) {
        if (highlightedMessageId == null) {
            val hasTrailingStatus = streamState !is AiStreamState.Idle && streamState !is AiStreamState.Success
            val targetIdx = if (hasTrailingStatus) messages.size else (messages.size - 1).coerceAtLeast(0)
            if (messages.isNotEmpty() || hasTrailingStatus) {
                listState.animateScrollToItem(targetIdx)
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
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickPrompts) { (label, prefix) ->
                        AssistChip(
                            onClick = { promptInput = prefix },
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
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = when {
                                            isHighlighted -> MaterialTheme.colorScheme.tertiaryContainer
                                            isUser -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surface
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
                                            .clickable(enabled = isHighlighted) { onClearHighlight() }
                                            .testTag("ai_msg_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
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
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            if (streamState is AiStreamState.Loading) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.widthIn(max = 300.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = strings.aiThinking,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            } else if (streamState is AiStreamState.Streaming) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.widthIn(max = 340.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = strings.aiTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = streamState.text,
                                                style = MaterialTheme.typography.bodyMedium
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

                // Input Bar
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("ai_attach_image_btn")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = strings.aiAttachImage)
                        }
                        IconButton(
                            onClick = {
                                docPickerLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/plain"
                                    )
                                )
                            },
                            modifier = Modifier.testTag("ai_attach_doc_btn")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = strings.aiAttachPdfDoc)
                        }
                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            placeholder = { Text(strings.aiAskPlaceholder) },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_prompt_input")
                        )
                        val isBusy = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming
                        IconButton(
                            onClick = {
                                val textToSend = promptInput
                                val bmpToSend = attachedBitmap
                                val docText = attachedDocText
                                val docName = attachedDocName ?: attachedImageName
                                val docType = attachedDocType
                                promptInput = ""
                                attachedBitmap = null
                                attachedImageName = null
                                attachedDocName = null
                                attachedDocText = null
                                attachedDocType = "none"
                                onClearHighlight()
                                onSendPrompt(textToSend, language, docType, docName, bmpToSend, docText)
                            },
                            enabled = !isBusy && (promptInput.isNotBlank() || attachedBitmap != null || !attachedDocText.isNullOrBlank()),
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
