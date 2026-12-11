package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LocalAppStrings
import com.example.core.NotificationHelper
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.example.data.model.UiState
import com.example.tools.DocumentGenerators
import com.example.tools.VoiceRecorderPlayer
import com.example.ui.components.LtbPillBadge
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.UserAvatar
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
    notificationsEnabled: Boolean,
    onSearchChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onStartDirectChat: (PrivateUserProfile, PublicUserProfile) -> Unit,
    onCreateGroupChat: (PrivateUserProfile, String, List<PublicUserProfile>) -> Unit,
    actionError: String? = null,
    isCreatingChat: Boolean = false,
    initialOpenNewChat: Boolean = false,
    onConsumeInitialNewChat: () -> Unit = {},
    onClearError: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showNewDirectDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showActionMenuDialog by remember { mutableStateOf(false) }
    var lastNotifiedTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(initialOpenNewChat) {
        if (initialOpenNewChat) {
            showActionMenuDialog = true
            onConsumeInitialNewChat()
        }
    }

    val chats = (chatsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(chats) {
        if (notificationsEnabled && chats.isNotEmpty()) {
            val latest = chats.firstOrNull()
            val msgTime = latest?.lastMessageAt?.toDate()?.time ?: 0L
            if (latest != null &&
                latest.lastMessageSenderId.isNotBlank() &&
                latest.lastMessageSenderId != currentUserId &&
                msgTime > lastNotifiedTimestamp
            ) {
                lastNotifiedTimestamp = msgTime
                val senderName = latest.memberNames[latest.lastMessageSenderId] ?: latest.title
                NotificationHelper.showIncomingMessageNotification(
                    context = context,
                    senderName = senderName,
                    messagePreview = latest.lastMessageText,
                    chatId = latest.id
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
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
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
    onDeleteMessage: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var messageInput by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var messageToDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }

    val voiceHandler = remember(context) { VoiceRecorderPlayer(context) }
    DisposableEffect(Unit) {
        onDispose { voiceHandler.releaseAll() }
    }

    BackHandler(onBack = onBack)

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecording = voiceHandler.startRecording()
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
                onSendMessage(activeChat, messageInput, "video", name, mime, null, null)
                messageInput = ""
            } else {
                val b64 = DocumentGenerators.compressUriImageToBase64(context, uri)
                onSendMessage(activeChat, messageInput, "image", name, mime.ifBlank { "image/jpeg" }, b64, null)
                messageInput = ""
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
            val b64 = if (bytes != null && bytes.size <= 450_000) {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            } else null
            onSendMessage(activeChat, messageInput, "document", name, mime, b64, null)
            messageInput = ""
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(chat?.id, messages.size) {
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
                            if (chat?.group == true) {
                                Text(
                                    text = "${chat.memberUids.size} membres",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancelAction)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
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
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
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
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        tonalElevation = 1.dp,
                                        modifier = Modifier
                                            .widthIn(max = 310.dp)
                                            .combinedClickable(
                                                onClick = {},
                                                onLongClick = {
                                                    if (isMine) messageToDelete = msg
                                                }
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
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Filled.Videocam, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = msg.attachmentName ?: "Vidéo",
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                }
                                                "document" -> {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                                                            .clickable {
                                                                if (isPlaying) {
                                                                    voiceHandler.stopPlayback()
                                                                    playingMessageId = null
                                                                } else if (!msg.attachmentData.isNullOrBlank()) {
                                                                    playingMessageId = msg.id
                                                                    voiceHandler.playBase64Audio(msg.id, msg.attachmentData) {
                                                                        playingMessageId = null
                                                                    }
                                                                }
                                                            }
                                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                            contentDescription = strings.voiceTapToRecord
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        val secs = ((msg.durationMs ?: 1000L) / 1000L).coerceAtLeast(1L)
                                                        Text(
                                                            text = "🎤 ${secs}s",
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

                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.align(Alignment.End),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                val timeText = msg.createdAt?.toDate()?.let {
                                                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
                                                } ?: ""
                                                Text(
                                                    text = timeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (isMine) {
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

            // Composer Bar
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showAttachDialog = true },
                        modifier = Modifier.testTag("chat_attach_btn")
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = strings.attachDocument)
                    }

                    IconButton(
                        onClick = {
                            val activeChat = chat ?: return@IconButton
                            if (isRecording) {
                                isRecording = false
                                val audio = voiceHandler.stopRecordingAndGetBase64()
                                if (audio != null) {
                                    onSendMessage(
                                        activeChat,
                                        "",
                                        "voice",
                                        "voice_note.m4a",
                                        "audio/mp4",
                                        audio.first,
                                        audio.second
                                    )
                                }
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    isRecording = voiceHandler.startRecording()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isRecording) MaterialTheme.colorScheme.errorContainer
                                else MaterialTheme.colorScheme.surface
                            )
                            .testTag("chat_voice_btn")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isRecording) strings.voiceTapToStop else strings.voiceTapToRecord,
                            tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        placeholder = {
                            Text(if (isRecording) strings.voiceRecordingLabel else strings.messageInputPlaceholder)
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .testTag("chat_message_input")
                    )

                    IconButton(
                        onClick = {
                            val activeChat = chat ?: return@IconButton
                            if (messageInput.isNotBlank()) {
                                onSendMessage(activeChat, messageInput, "text", null, null, null, null)
                                messageInput = ""
                            }
                        },
                        enabled = messageInput.isNotBlank() && chat != null,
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

    if (showAttachDialog) {
        AlertDialog(
            onDismissRequest = { showAttachDialog = false },
            title = { Text(strings.attachDocument) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showAttachDialog = false
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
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
                        modifier = Modifier.fillMaxWidth()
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

    if (messageToDelete != null && chat != null) {
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text(strings.deleteMessageConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        val target = messageToDelete
                        messageToDelete = null
                        if (target != null) onDeleteMessage(chat.id, target.id)
                    }
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) {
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
