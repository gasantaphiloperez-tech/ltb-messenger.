package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.example.data.model.SeasonalEffectMode
import com.example.data.model.UiState
import com.example.tools.DocumentGenerators
import com.example.tools.VoiceConversationController
import com.example.tools.VoiceRecordResult
import com.example.tools.VoiceRecorderPlayer
import com.example.ui.components.LtbPillBadge
import com.example.ui.components.MessageActionsDialog
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.SeasonalChatBackdrop
import com.example.ui.components.SeasonalComposerBox
import com.example.ui.components.UserAvatar
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.readClipboardText
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatsListScreen(
    chatsState: UiState<List<ChatConversation>>,
    searchQuery: String,
    discoverableUsers: List<PublicUserProfile>,
    currentUser: PrivateUserProfile?,
    currentUserId: String,
    onSearchChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onStartDirectChat: (PrivateUserProfile, PublicUserProfile) -> Unit,
    onCreateGroupChat: (PrivateUserProfile, String, List<PublicUserProfile>) -> Unit,
    actionError: String? = null,
    isCreatingChat: Boolean = false,
    initialOpenNewChat: Boolean = false,
    onConsumeInitialNewChat: () -> Unit = {},
    onClearError: () -> Unit = {},
    seasonalEffectMode: SeasonalEffectMode = SeasonalEffectMode.AUTO
) {
    val activeSeason = remember(seasonalEffectMode) { seasonalEffectMode.resolve() }
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showNewDirectDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showActionMenuDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialOpenNewChat) {
        if (initialOpenNewChat) {
            showActionMenuDialog = true
            onConsumeInitialNewChat()
        }
    }

    val chats = (chatsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        SeasonalChatBackdrop(season = activeSeason, subtle = true)
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.chatsHeader,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showNewDirectDialog = true },
                        modifier = Modifier.testTag("new_direct_chat_btn")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = strings.newDirectChat)
                    }
                    IconButton(
                        onClick = { showNewGroupDialog = true },
                        modifier = Modifier.testTag("new_group_chat_btn")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = strings.newGroupChat)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isCreatingChat) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (!actionError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = actionError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearError) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = strings.cancelAction,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchChatsPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.cancelAction)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chats_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (chatsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = chatsState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    if (chats.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = strings.emptyChatsTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = strings.emptyChatsSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(chats, key = { it.id }) { chat ->
                                val title = if (chat.group) chat.title else {
                                    chat.memberNames.entries.firstOrNull { it.key != currentUserId }?.value
                                        ?: chat.title
                                }
                                val timeStr = chat.lastMessageAt?.toDate()?.let {
                                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
                                } ?: ""

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onOpenChat(chat.id) }
                                        .testTag("chat_item_${chat.id}"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(name = title, photoUrl = null, size = 48.dp, isGroup = chat.group)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (timeStr.isNotEmpty()) {
                                                    Text(
                                                        text = timeStr,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (chat.group) {
                                                    LtbPillBadge(
                                                        label = "${chat.memberUids.size}",
                                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                Text(
                                                    text = chat.lastMessageText.ifBlank { "..." },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
        }

        FloatingActionButton(
            onClick = { showActionMenuDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("chats_fab"),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Filled.Add, contentDescription = strings.newMessageAction)
        }
    }

    if (showActionMenuDialog) {
        AlertDialog(
            onDismissRequest = { showActionMenuDialog = false },
            title = { Text(strings.newMessageAction) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showActionMenuDialog = false
                            showNewDirectDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("action_new_direct_btn")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.newDirectChat)
                    }
                    Button(
                        onClick = {
                            showActionMenuDialog = false
                            showNewGroupDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("action_new_group_btn")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.newGroupChat)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showActionMenuDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showNewDirectDialog) {
        val effectiveUser = currentUser ?: PrivateUserProfile(userId = currentUserId, displayName = "Utilisateur")
        val selfPeer = PublicUserProfile(
            userId = currentUserId,
            displayName = strings.selfNotesTitle,
            roleLabel = effectiveUser.displayName.ifBlank { "Moi" }
        )
        AlertDialog(
            onDismissRequest = { showNewDirectDialog = false },
            title = { Text(strings.selectContactTitle) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "self_notes") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .clickable {
                                    showNewDirectDialog = false
                                    onStartDirectChat(effectiveUser, selfPeer)
                                }
                                .padding(10.dp)
                                .testTag("direct_self_notes_item"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(name = selfPeer.displayName, photoUrl = effectiveUser.photoUrl, size = 40.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(selfPeer.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    selfPeer.roleLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (discoverableUsers.isEmpty()) {
                        item(key = "no_contacts_hint") {
                            Text(
                                text = strings.noContactsFound,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    } else {
                        items(discoverableUsers, key = { it.userId }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showNewDirectDialog = false
                                        onStartDirectChat(effectiveUser, user)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    if (user.roleLabel.isNotBlank()) {
                                        Text(
                                            user.roleLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewDirectDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showNewGroupDialog) {
        val effectiveUser = currentUser ?: PrivateUserProfile(userId = currentUserId, displayName = "Utilisateur")
        var groupName by remember { mutableStateOf("") }
        var showGroupNameError by remember { mutableStateOf(false) }
        val selectedMembers = remember { mutableStateListOf<PublicUserProfile>() }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text(strings.newGroupChat) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = {
                            groupName = it
                            if (it.isNotBlank()) showGroupNameError = false
                        },
                        placeholder = { Text(strings.groupNamePlaceholder) },
                        isError = showGroupNameError,
                        supportingText = if (showGroupNameError) {
                            { Text(strings.groupNameRequiredError) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_group_name_input")
                    )
                    if (discoverableUsers.isEmpty()) {
                        Text(strings.noContactsFound, style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(modifier = Modifier.height(200.dp)) {
                            items(discoverableUsers, key = { it.userId }) { user ->
                                val isChecked = selectedMembers.any { it.userId == user.userId }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) selectedMembers.removeAll { it.userId == user.userId }
                                            else selectedMembers.add(user)
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                if (!isChecked) selectedMembers.add(user)
                                            } else {
                                                selectedMembers.removeAll { it.userId == user.userId }
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(user.displayName, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (groupName.isBlank()) {
                            showGroupNameError = true
                        } else {
                            showNewGroupDialog = false
                            onCreateGroupChat(effectiveUser, groupName, selectedMembers.toList())
                        }
                    },
                    modifier = Modifier.testTag("create_group_confirm_btn")
                ) {
                    Text(strings.createGroupButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatRoomScreen(
    chat: ChatConversation?,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    currentUserName: String,
    onBack: () -> Unit,
    onSendMessage: (
        chat: ChatConversation,
        text: String,
        messageType: String,
        attachmentName: String?,
        attachmentMime: String?,
        attachmentData: String?,
        durationMs: Long?
    ) -> Unit,
    onMarkRead: (String, List<ChatMessage>) -> Unit,
    onDeleteMessageForMe: (chatId: String, messageId: String) -> Unit,
    onDeleteMessageForEveryone: (chatId: String, messageId: String, isLatest: Boolean, deletedPreview: String) -> Unit,
    seasonalEffectMode: SeasonalEffectMode = SeasonalEffectMode.AUTO,
    availableChats: List<ChatConversation> = emptyList(),
    peerSubtitle: String? = null,
    onReactMessage: ((chatId: String, messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit)? = null,
    onEditMessage: ((chatId: String, messageId: String, newText: String, isLatest: Boolean) -> Unit)? = null,
    onForwardMessage: ((targetChat: ChatConversation, original: ChatMessage) -> Unit)? = null,
    onSendReplyMessage: ((
        chat: ChatConversation,
        text: String,
        replyToMessageId: String,
        replyToSenderName: String,
        replyToText: String
    ) -> Unit)? = null
) {
    val activeSeason = remember(seasonalEffectMode) { seasonalEffectMode.resolve() }
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    var messageInput by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableStateOf(0) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatSearchQuery by remember { mutableStateOf("") }
    var showAttachDialog by remember { mutableStateOf(false) }
    var isComposerFocused by remember { mutableStateOf(false) }

    val voiceHandler = remember(context) { VoiceRecorderPlayer(context) }
    val ttsController = remember(context) { VoiceConversationController(context) }
    DisposableEffect(voiceHandler, ttsController) {
        ttsController.onSpeakingStateChanged = { speaking ->
            if (!speaking) speakingMessageId = null
        }
        onDispose {
            voiceHandler.releaseAll()
            ttsController.release()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (true) {
                delay(1000L)
                recordingSeconds++
            }
        } else {
            recordingSeconds = 0
        }
    }

    BackHandler(onBack = onBack)

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val started = voiceHandler.startRecording()
            isRecording = started
            if (!started) {
                Toast.makeText(context, strings.voiceRecordError, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, strings.voicePermissionRequired, Toast.LENGTH_SHORT).show()
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val activeChat = chat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val name = queryDisplayName(context, uri)
            if (mime.startsWith("video/")) {
                val bytes = try {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } catch (_: Exception) {
                    null
                }
                if (bytes != null && bytes.size <= 450_000) {
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    onSendMessage(activeChat, messageInput, "video", name, mime, b64, null)
                    messageInput = ""
                } else {
                    Toast.makeText(
                        context,
                        "Vidéo trop volumineuse (> 450 Ko). Partagez un court extrait ou activez Firebase Storage.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                val b64 = DocumentGenerators.compressUriImageToBase64(context, uri)
                if (b64 != null) {
                    onSendMessage(activeChat, messageInput, "image", name, mime.ifBlank { "image/jpeg" }, b64, null)
                    messageInput = ""
                } else {
                    Toast.makeText(context, "Impossible de charger cette image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val activeChat = chat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = queryDisplayName(context, uri)
            val bytes = try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (_: Exception) {
                null
            }
            if (bytes != null && bytes.size <= 450_000) {
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                onSendMessage(activeChat, messageInput, "document", name, mime, b64, null)
                messageInput = ""
            } else {
                Toast.makeText(
                    context,
                    "Document trop volumineux (> 450 Ko) pour l'envoi direct sans Firebase Storage.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(chat?.id, messages.lastOrNull()?.id) {
        if (chat != null && messages.isNotEmpty()) {
            onMarkRead(chat.id, messages)
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    val roomTitle = when {
        chat == null -> strings.chatsHeader
        chat.group -> chat.title
        else -> chat.memberNames.entries.firstOrNull { it.key != currentUserId }?.value ?: chat.title
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(name = roomTitle, photoUrl = null, size = 36.dp, isGroup = chat?.group == true)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(roomTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val subtitleText = when {
                                chat?.group == true -> "${chat.memberUids.size} membres"
                                !peerSubtitle.isNullOrBlank() -> peerSubtitle
                                else -> null
                            }
                            if (subtitleText != null) {
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (subtitleText.contains("En ligne", ignoreCase = true) || subtitleText.contains("Online", ignoreCase = true)) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancelAction)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            showInChatSearch = !showInChatSearch
                            if (!showInChatSearch) inChatSearchQuery = ""
                        },
                        modifier = Modifier.testTag("chat_search_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (showInChatSearch) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Rechercher dans la discussion"
                        )
                    }
                },
                windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            SeasonalChatBackdrop(season = activeSeason)
            Column(modifier = Modifier.fillMaxSize()) {
                if (showInChatSearch) {
                    OutlinedTextField(
                        value = inChatSearchQuery,
                        onValueChange = { inChatSearchQuery = it },
                        singleLine = true,
                        placeholder = { Text("Rechercher dans les messages…") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (inChatSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { inChatSearchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Effacer")
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("chat_in_room_search_input")
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Text(
                            text = messagesState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    is UiState.Success -> {
                        val filteredMessages = remember(messages, inChatSearchQuery) {
                            val q = inChatSearchQuery.trim().lowercase()
                            if (q.isEmpty()) messages
                            else messages.filter {
                                it.text.lowercase().contains(q) ||
                                    it.attachmentName.orEmpty().lowercase().contains(q) ||
                                    it.senderName.lowercase().contains(q)
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredMessages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                val otherMembers = msg.memberUids.filter { it != currentUserId }
                                val isReadByPeer = otherMembers.any { msg.readBy.contains(it) }
                                val isDeliveredByPeer = otherMembers.any { msg.deliveredTo.contains(it) }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 16.dp,
                                            topEnd = 16.dp,
                                            bottomStart = if (isMine) 16.dp else 4.dp,
                                            bottomEnd = if (isMine) 4.dp else 16.dp
                                        ),
                                        color = if (isMine) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f)
                                        } else {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.93f)
                                        },
                                        tonalElevation = 1.dp,
                                        modifier = Modifier
                                            .widthIn(max = 310.dp)
                                            .combinedClickable(
                                                onClick = {},
                                                onLongClick = { selectedMessage = msg }
                                            )
                                            .testTag("chat_msg_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            if (!isMine && chat?.group == true) {
                                                Text(
                                                    text = msg.senderName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                            }

                                            if (msg.forwarded && !msg.deletedForEveryone) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Forward,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "Transféré",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontStyle = FontStyle.Italic,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                            }

                                            if (!msg.replyToText.isNullOrBlank() && !msg.deletedForEveryone) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                        Text(
                                                            text = msg.replyToSenderName.orEmpty().ifBlank { "Message" },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = msg.replyToText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                            }

                                            if (msg.deletedForEveryone) {
                                                Text(
                                                    text = strings.messageDeletedPlaceholder,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontStyle = FontStyle.Italic,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                when (msg.messageType) {
                                                    "image" -> {
                                                        val bmp = remember(msg.attachmentData) {
                                                            msg.attachmentData?.let { b64 ->
                                                                runCatching {
                                                                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                                                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                                                }.getOrNull()
                                                            }
                                                        }
                                                        if (bmp != null) {
                                                            Image(
                                                                bitmap = bmp.asImageBitmap(),
                                                                contentDescription = msg.attachmentName ?: "Photo",
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(170.dp)
                                                                    .clip(RoundedCornerShape(10.dp))
                                                            )
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                        }
                                                    }
                                                    "video" -> {
                                                        Surface(
                                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                                            shape = RoundedCornerShape(10.dp),
                                                            modifier = Modifier.clickable(enabled = !msg.attachmentData.isNullOrBlank()) {
                                                                val b64 = msg.attachmentData ?: return@clickable
                                                                val ok = DocumentGenerators.openBase64Attachment(
                                                                    context,
                                                                    b64,
                                                                    msg.attachmentName ?: "video.mp4",
                                                                    msg.attachmentMime ?: "video/mp4"
                                                                )
                                                                if (!ok) Toast.makeText(context, "Impossible d'ouvrir la vidéo.", Toast.LENGTH_SHORT).show()
                                                            }
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(8.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(Icons.Filled.Videocam, contentDescription = null)
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = msg.attachmentName ?: "Vidéo",
                                                                    style = MaterialTheme.typography.labelMedium
                                                                )
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                    }
                                                    "document" -> {
                                                        Row(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                                .clickable(enabled = !msg.attachmentData.isNullOrBlank()) {
                                                                    val b64 = msg.attachmentData ?: return@clickable
                                                                    val ok = DocumentGenerators.openBase64Attachment(
                                                                        context,
                                                                        b64,
                                                                        msg.attachmentName ?: "document",
                                                                        msg.attachmentMime ?: "*/*"
                                                                    )
                                                                    if (!ok) Toast.makeText(context, "Aucune application compatible pour ouvrir ce fichier.", Toast.LENGTH_SHORT).show()
                                                                }
                                                                .padding(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(Icons.Filled.Description, contentDescription = null)
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = msg.attachmentName ?: "Document",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                maxLines = 2
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                    }
                                                    "voice" -> {
                                                        val isPlaying = playingMessageId == msg.id
                                                        val totalSecs = ((msg.durationMs ?: 1000L) / 1000L).coerceAtLeast(1L)
                                                        val formattedDur = "${totalSecs / 60}:${(totalSecs % 60).toString().padStart(2, '0')}"
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                                                                .combinedClickable(
                                                                    onClick = {
                                                                        if (isPlaying) {
                                                                            voiceHandler.stopPlayback()
                                                                            playingMessageId = null
                                                                        } else if (!msg.attachmentData.isNullOrBlank()) {
                                                                            ttsController.stopSpeaking()
                                                                            speakingMessageId = null
                                                                            playingMessageId = msg.id
                                                                            voiceHandler.playBase64Audio(
                                                                                messageId = msg.id,
                                                                                base64Data = msg.attachmentData,
                                                                                onCompletion = { playingMessageId = null },
                                                                                onError = {
                                                                                    playingMessageId = null
                                                                                    Toast.makeText(context, strings.voicePlayError, Toast.LENGTH_SHORT).show()
                                                                                }
                                                                            )
                                                                        } else {
                                                                            Toast.makeText(context, strings.voicePlayError, Toast.LENGTH_SHORT).show()
                                                                        }
                                                                    },
                                                                    onLongClick = { selectedMessage = msg }
                                                                )
                                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                                                .testTag("chat_voice_play_${msg.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                                contentDescription = if (isPlaying) strings.voiceTapToStop else strings.listenAction
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(
                                                                text = "${strings.voiceTapToRecord} · $formattedDur",
                                                                style = MaterialTheme.typography.labelLarge
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                    }
                                                }

                                                if (msg.text.isNotBlank()) {
                                                    Text(
                                                        text = msg.text,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }

                                            if (msg.reactions.isNotEmpty() && !msg.deletedForEveryone) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                val grouped = msg.reactions.values.groupingBy { it }.eachCount()
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    grouped.forEach { (emoji, count) ->
                                                        Surface(
                                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                                            shape = RoundedCornerShape(12.dp),
                                                            tonalElevation = 1.dp,
                                                            modifier = Modifier.clickable(enabled = onReactMessage != null && chat != null) {
                                                                if (chat != null) {
                                                                    onReactMessage?.invoke(chat.id, msg.id, msg.reactions, emoji)
                                                                }
                                                            }
                                                        ) {
                                                            Text(
                                                                text = if (count > 1) "$emoji $count" else emoji,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.align(Alignment.End),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (msg.edited && !msg.deletedForEveryone) {
                                                    Text(
                                                        text = "Modifié",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontStyle = FontStyle.Italic,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                val timeText = msg.createdAt?.toDate()?.let {
                                                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
                                                } ?: ""
                                                Text(
                                                    text = timeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (isMine && !msg.deletedForEveryone) {
                                                    MessageStatusTicks(
                                                        isReadByPeer = isReadByPeer,
                                                        isDeliveredToPeer = isDeliveredByPeer,
                                                        tintDefault = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        readLabel = strings.readStatusRead,
                                                        deliveredLabel = strings.readStatusDelivered,
                                                        sentLabel = strings.readStatusSent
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
            }

            // Reply or Edit preview strip above composer
            val activeReply = replyTarget
            val activeEdit = editTarget
            if (activeReply != null || activeEdit != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (activeEdit != null) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeEdit != null) "Modifier le message" else "Réponse à ${activeReply?.senderName.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = (activeEdit?.text ?: activeReply?.text).orEmpty().ifBlank { "Pièce jointe" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                if (activeEdit != null) messageInput = ""
                                replyTarget = null
                                editTarget = null
                            }
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Annuler")
                        }
                    }
                }
            }

            // Composer Bar with seasonal European ambient animation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                SeasonalComposerBox(
                    season = activeSeason,
                    isActive = isComposerFocused || messageInput.isNotBlank() || isRecording,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRecording) {
                            IconButton(
                                onClick = {
                                    voiceHandler.stopRecordingAndCancel()
                                    isRecording = false
                                },
                                modifier = Modifier.testTag("chat_voice_cancel_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.cancelRecordingAction,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }

                            val elapsedLabel = "${recordingSeconds / 60}:${(recordingSeconds % 60).toString().padStart(2, '0')}"
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                )
                                Text(
                                    text = "$elapsedLabel  ${strings.voiceRecordingLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    val activeChat = chat ?: return@IconButton
                                    isRecording = false
                                    when (val result = voiceHandler.stopRecording()) {
                                        is VoiceRecordResult.Success -> {
                                            onSendMessage(
                                                activeChat,
                                                "",
                                                "voice",
                                                "voice_note.m4a",
                                                "audio/mp4",
                                                result.base64,
                                                result.durationMs
                                            )
                                        }
                                        VoiceRecordResult.TooShort -> {
                                            Toast.makeText(context, strings.voiceRecordTooShort, Toast.LENGTH_SHORT).show()
                                        }
                                        VoiceRecordResult.TooLarge -> {
                                            Toast.makeText(context, strings.voiceRecordTooLarge, Toast.LENGTH_SHORT).show()
                                        }
                                        VoiceRecordResult.Error -> {
                                            Toast.makeText(context, strings.voiceRecordError, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .testTag("chat_voice_send_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.voiceTapToStop,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { showAttachDialog = true },
                                modifier = Modifier.testTag("chat_attach_btn")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = strings.attachMenuTitle)
                            }

                            OutlinedTextField(
                                value = messageInput,
                                onValueChange = { messageInput = it },
                                placeholder = {
                                    Text(
                                        text = strings.messageInputPlaceholder,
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
                                    .padding(horizontal = 2.dp)
                                    .onFocusChanged { isComposerFocused = it.isFocused }
                                    .testTag("chat_message_input")
                            )

                            if (messageInput.isBlank()) {
                                IconButton(
                                    onClick = {
                                        if (chat == null) return@IconButton
                                        ttsController.stopSpeaking()
                                        speakingMessageId = null
                                        playingMessageId = null
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val started = voiceHandler.startRecording()
                                            isRecording = started
                                            if (!started) {
                                                Toast.makeText(context, strings.voiceRecordError, Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    enabled = chat != null,
                                    modifier = Modifier.testTag("chat_voice_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = strings.voiceTapToRecord,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val activeChat = chat ?: return@IconButton
                                        val clean = messageInput.trim()
                                        if (clean.isNotEmpty()) {
                                            val editing = editTarget
                                            val replying = replyTarget
                                            if (editing != null && onEditMessage != null) {
                                                val isLatest = messages.lastOrNull()?.id == editing.id
                                                onEditMessage(activeChat.id, editing.id, clean, isLatest)
                                                editTarget = null
                                            } else if (replying != null && onSendReplyMessage != null) {
                                                onSendReplyMessage(
                                                    activeChat,
                                                    clean,
                                                    replying.id,
                                                    replying.senderName,
                                                    replying.text.ifBlank { replying.attachmentName ?: "Pièce jointe" }
                                                )
                                                replyTarget = null
                                            } else {
                                                onSendMessage(activeChat, clean, "text", null, null, null, null)
                                            }
                                            messageInput = ""
                                        }
                                    },
                                    enabled = chat != null,
                                    modifier = Modifier.testTag("chat_send_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = strings.newMessageAction,
                                        tint = MaterialTheme.colorScheme.primary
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
                                messageInput = if (messageInput.isBlank()) pasted else "$messageInput$pasted"
                            } else {
                                Toast.makeText(context, strings.clipboardEmpty, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("chat_paste_btn")
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.pasteAction)
                    }
                    Button(
                        onClick = {
                            showAttachDialog = false
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.attachPhotoVideo)
                    }
                    Button(
                        onClick = {
                            showAttachDialog = false
                            docPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/plain"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.attachDocument)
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
    if (targetMsg != null && chat != null) {
        val isMine = targetMsg.senderId == currentUserId
        val hasText = !targetMsg.deletedForEveryone && targetMsg.text.isNotBlank()
        val isSpeakingTarget = speakingMessageId == targetMsg.id
        val isLatest = messages.lastOrNull()?.id == targetMsg.id
        MessageActionsDialog(
            title = strings.messageActionsTitle,
            messageText = if (hasText) targetMsg.text else "",
            selectTextHint = strings.selectTextHint,
            isSpeaking = isSpeakingTarget,
            copyLabel = strings.copyAction,
            listenLabel = strings.listenAction,
            stopListeningLabel = strings.stopListeningAction,
            deleteForMeLabel = strings.deleteForMe,
            deleteForEveryoneLabel = if (isMine && !targetMsg.deletedForEveryone) strings.deleteForEveryone else null,
            cancelLabel = strings.cancelAction,
            onCopy = if (hasText) {
                {
                    copyTextToClipboard(context, targetMsg.text)
                    Toast.makeText(context, strings.copiedMessage, Toast.LENGTH_SHORT).show()
                    selectedMessage = null
                }
            } else null,
            onToggleListen = if (hasText) {
                {
                    if (isSpeakingTarget) {
                        ttsController.stopSpeaking()
                        speakingMessageId = null
                    } else {
                        voiceHandler.stopPlayback()
                        playingMessageId = null
                        speakingMessageId = targetMsg.id
                        ttsController.speak(targetMsg.text, language, flush = true)
                    }
                    selectedMessage = null
                }
            } else null,
            onDeleteForMe = {
                if (playingMessageId == targetMsg.id) {
                    voiceHandler.stopPlayback()
                    playingMessageId = null
                }
                if (speakingMessageId == targetMsg.id) {
                    ttsController.stopSpeaking()
                    speakingMessageId = null
                }
                onDeleteMessageForMe(chat.id, targetMsg.id)
                selectedMessage = null
            },
            onDeleteForEveryone = if (isMine && !targetMsg.deletedForEveryone) {
                {
                    if (playingMessageId == targetMsg.id) {
                        voiceHandler.stopPlayback()
                        playingMessageId = null
                    }
                    if (speakingMessageId == targetMsg.id) {
                        ttsController.stopSpeaking()
                        speakingMessageId = null
                    }
                    onDeleteMessageForEveryone(chat.id, targetMsg.id, isLatest, strings.messageDeletedPlaceholder)
                    selectedMessage = null
                }
            } else null,
            selectedReaction = targetMsg.reactions[currentUserId],
            onReact = if (!targetMsg.deletedForEveryone && onReactMessage != null) {
                { emoji ->
                    onReactMessage(chat.id, targetMsg.id, targetMsg.reactions, emoji)
                    selectedMessage = null
                }
            } else null,
            onReply = if (!targetMsg.deletedForEveryone && onSendReplyMessage != null) {
                {
                    editTarget = null
                    replyTarget = targetMsg
                    selectedMessage = null
                }
            } else null,
            onEdit = if (isMine && hasText && targetMsg.messageType == "text" && onEditMessage != null) {
                {
                    replyTarget = null
                    editTarget = targetMsg
                    messageInput = targetMsg.text
                    selectedMessage = null
                }
            } else null,
            onForward = if (!targetMsg.deletedForEveryone && onForwardMessage != null && availableChats.isNotEmpty()) {
                {
                    forwardTarget = targetMsg
                    selectedMessage = null
                }
            } else null,
            onOpenAttachment = if (!targetMsg.deletedForEveryone && !targetMsg.attachmentData.isNullOrBlank() && (targetMsg.messageType == "document" || targetMsg.messageType == "video")) {
                {
                    val ok = DocumentGenerators.openBase64Attachment(
                        context,
                        targetMsg.attachmentData,
                        targetMsg.attachmentName ?: "fichier_ltb",
                        targetMsg.attachmentMime ?: "*/*"
                    )
                    if (!ok) Toast.makeText(context, "Impossible d'ouvrir ce fichier.", Toast.LENGTH_SHORT).show()
                    selectedMessage = null
                }
            } else null,
            onDismiss = { selectedMessage = null }
        )
    }

    val fwdMsg = forwardTarget
    if (fwdMsg != null && onForwardMessage != null) {
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            title = { Text("Transférer vers…") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(availableChats, key = { it.id }) { targetChat ->
                        val label = if (targetChat.group) targetChat.title else {
                            targetChat.memberNames.entries.firstOrNull { it.key != currentUserId }?.value ?: targetChat.title
                        }
                        Surface(
                            onClick = {
                                onForwardMessage(targetChat, fwdMsg)
                                Toast.makeText(context, "Message transféré vers $label", Toast.LENGTH_SHORT).show()
                                forwardTarget = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = label, photoUrl = null, size = 34.dp, isGroup = targetChat.group)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTarget = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx) ?: "file"
        }
    }
    return uri.lastPathSegment ?: "file"
}
