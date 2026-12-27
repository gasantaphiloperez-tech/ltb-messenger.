package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.core.PreferencesManager
import com.example.core.UserAppPreferences
import com.example.data.model.AiMessage
import com.example.data.model.AiSearchQuery
import com.example.data.model.AiSession
import com.example.data.model.AiStreamState
import com.example.data.model.AnnouncementCategory
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SeasonalEffectMode
import com.example.data.model.UiState
import com.example.data.model.AiMemoryItem
import com.example.data.model.AiTaskItem
import com.example.ui.screens.AiMemoryAndTasksScreen
import com.example.ui.screens.ApkBuilderToolScreen
import com.example.ui.screens.AppToolRoute
import com.example.ui.screens.CalculatorToolScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.DocumentReaderToolScreen
import com.example.ui.screens.ExcelToolScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IndustrialCircuitSimulatorScreen
import com.example.ui.screens.LtbAiScreen
import com.example.ui.screens.PdfGeneratorToolScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SchoolAnnouncementsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupGuideScreen
import com.example.ui.screens.WordGeneratorToolScreen
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Date

private const val PREVIEW_UID = "preview_local_user"
private const val PREVIEW_PEER_UID = "preview_peer_alice"

private object PreviewRoutes {
    const val HOME = "home"
    const val CHATS = "chats"
    const val CHAT_ROOM = "chat_room"
    const val LTB_AI = "ltb_ai"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ANNOUNCEMENTS = "announcements"
    const val SETUP_GUIDE = "setup_guide"
}

/**
 * Debug-only interactive UI preview shell so developers/reviewers can inspect all screens,
 * animations, rich AI formatting, diagrams, winter backdrop, and frosted composer ice
 * inside the AI Studio streaming preview without Google Sign-In.
 *
 * Completely excluded from Release builds (see src/release/java/com/example/DebugPreviewHost.kt).
 */
@Composable
fun DebugPreviewHost(
    preferencesManager: PreferencesManager,
    preferences: UserAppPreferences,
    onExitToAuth: () -> Unit
): Boolean {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var currentRoute by remember { mutableStateOf(PreviewRoutes.CHATS) }
    var activeChatId by remember { mutableStateOf<String?>("preview_chat_1") }
    var previewSeason by remember {
        mutableStateOf(
            if (preferences.seasonalEffectMode == SeasonalEffectMode.OFF) {
                SeasonalEffectMode.WINTER
            } else {
                preferences.seasonalEffectMode
            }
        )
    }

    var previewPrivateProfile by remember {
        mutableStateOf(
            PrivateUserProfile(
                userId = PREVIEW_UID,
                displayName = "Sonia (Aperçu)",
                firstName = "Sonia",
                lastName = "Nyakapayos",
                age = 17,
                address = "Bangui, Quartier Fouh",
                phone = "+236 75 00 00 00",
                className = "Terminale F3",
                studentId = "LTB-2026-0142",
                schoolName = "Lycée Technique de Bangui",
                bio = "Inspection visuelle des nouveautés",
                email = "apercu@local.preview"
            )
        )
    }
    var previewPublicProfile by remember {
        mutableStateOf(
            PublicUserProfile(
                userId = PREVIEW_UID,
                displayName = "Sonia (Aperçu)",
                roleLabel = "Élève",
                className = "Terminale F3",
                schoolName = "Lycée Technique de Bangui",
                discoverable = true
            )
        )
    }

    val previewNow = remember { Timestamp(Date()) }
    val previewAnnouncements = remember {
        mutableStateListOf(
            SchoolAnnouncement(
                id = "ann_1",
                authorId = "admin_ltb",
                authorName = "Proviseur • LTB",
                authorRole = "Administration",
                title = "Calendrier des compositions du 2e trimestre",
                body = "Les compositions débutent lundi prochain à 7h30 précises. Présentez-vous 15 minutes avant avec votre carte d’élève et vos fournitures.",
                category = AnnouncementCategory.EXAMS.storageKey,
                targetClass = "Toutes classes",
                pinned = true,
                verifiedOfficial = true,
                createdAt = previewNow
            ),
            SchoolAnnouncement(
                id = "ann_2",
                authorId = "prof_f3",
                authorName = "M. Koyangbo",
                authorRole = "Professeur",
                title = "TP Électrotechnique — Salle Atelier B",
                body = "Les élèves de Terminale F3 auront travaux pratiques sur les schémas de démarrage étoile-triangle ce jeudi matin.",
                category = AnnouncementCategory.COURSE.storageKey,
                targetClass = "Terminale F3",
                pinned = false,
                verifiedOfficial = true,
                createdAt = previewNow
            ),
            SchoolAnnouncement(
                id = "ann_3",
                authorId = PREVIEW_UID,
                authorName = "Sonia",
                authorRole = "Déléguée",
                title = "Séance de révision collective vendredi",
                body = "On se retrouve à la bibliothèque après les cours pour corriger ensemble les anciens sujets de maths et physique.",
                category = AnnouncementCategory.EVENT.storageKey,
                targetClass = "Terminale F3",
                pinned = false,
                verifiedOfficial = false,
                createdAt = previewNow
            )
        )
    }
    val previewChats = remember {
        mutableStateListOf(
            ChatConversation(
                id = "preview_chat_1",
                group = false,
                title = "Alice",
                memberUids = listOf(PREVIEW_UID, PREVIEW_PEER_UID),
                memberNames = mapOf(PREVIEW_UID to "Sonia", PREVIEW_PEER_UID to "Alice"),
                lastMessageText = "Touche le pavé en bas pour voir la glace fondre !",
                lastMessageSenderId = PREVIEW_PEER_UID,
                lastMessageAt = previewNow
            ),
            ChatConversation(
                id = "preview_chat_2",
                group = true,
                title = "Groupe Révisions",
                memberUids = listOf(PREVIEW_UID, PREVIEW_PEER_UID, "preview_peer_bob"),
                memberNames = mapOf(
                    PREVIEW_UID to "Sonia",
                    PREVIEW_PEER_UID to "Alice",
                    "preview_peer_bob" to "Marc"
                ),
                lastMessageText = "Va dans l'onglet LTB IA pour voir les nouveaux schémas.",
                lastMessageSenderId = "preview_peer_bob",
                lastMessageAt = previewNow
            )
        )
    }

    val chatMessagesMap = remember {
        mutableStateListOf(
            ChatMessage(
                id = "cm1",
                chatId = "preview_chat_1",
                senderId = PREVIEW_PEER_UID,
                senderName = "Alice",
                text = "Salut ! Regarde le fond d'hiver animé avec les collines enneigées et les flocons.",
                memberUids = listOf(PREVIEW_UID, PREVIEW_PEER_UID),
                readBy = listOf(PREVIEW_UID),
                deliveredTo = listOf(PREVIEW_UID),
                createdAt = previewNow
            ),
            ChatMessage(
                id = "cm2",
                chatId = "preview_chat_1",
                senderId = PREVIEW_UID,
                senderName = "Sonia",
                text = "Trop beau ! Et le rendu est super propre.",
                memberUids = listOf(PREVIEW_UID, PREVIEW_PEER_UID),
                readBy = listOf(PREVIEW_PEER_UID),
                deliveredTo = listOf(PREVIEW_PEER_UID),
                createdAt = previewNow
            ),
            ChatMessage(
                id = "cm3",
                chatId = "preview_chat_1",
                senderId = PREVIEW_PEER_UID,
                senderName = "Alice",
                text = "Touche le pavé d'écriture en bas pour voir la glace givrée fondre doucement !",
                memberUids = listOf(PREVIEW_UID, PREVIEW_PEER_UID),
                readBy = listOf(PREVIEW_UID),
                deliveredTo = listOf(PREVIEW_UID),
                createdAt = previewNow
            ),
            ChatMessage(
                id = "cm4",
                chatId = "preview_chat_2",
                senderId = "preview_peer_bob",
                senderName = "Marc",
                text = "Ouvre l'onglet LTB IA pour inspecter les titres propres, tableaux et schémas visuels.",
                memberUids = listOf(PREVIEW_UID, PREVIEW_PEER_UID, "preview_peer_bob"),
                readBy = listOf(PREVIEW_UID),
                deliveredTo = listOf(PREVIEW_UID),
                createdAt = previewNow
            )
        )
    }

    val aiSession = remember {
        AiSession(
            id = "preview_ai_session",
            userId = PREVIEW_UID,
            title = "Aperçu LTB IA",
            lastSnippet = "Cycle de l'eau et graphique"
        )
    }

    val aiMessages = remember {
        mutableStateListOf(
            AiMessage(
                id = "am1",
                userId = PREVIEW_UID,
                sessionId = aiSession.id,
                sessionTitle = aiSession.title,
                role = "user",
                text = "Explique-moi le cycle de l'eau avec un schéma propre et un tableau.",
                createdAt = previewNow
            ),
            AiMessage(
                id = "am2",
                userId = PREVIEW_UID,
                sessionId = aiSession.id,
                sessionTitle = aiSession.title,
                role = "model",
                text = """
                    ### Le cycle de l'eau
                    Plus d'astérisques ni de dièses bruts ! Voici une **mise en page claire** et professionnelle, avec la formule `E = m * c` bien préservée.

                    - **Évaporation** : le soleil chauffe l'eau des océans.
                    - **Condensation** : la vapeur forme des nuages en altitude.
                    - **Précipitations** : l'eau retombe sous forme de pluie ou de neige.

                    | Étape | État de l'eau | Moteur |
                    | --- | --- | --- |
                    | Évaporation | Liquide -> Gaz | Soleil |
                    | Condensation | Gaz -> Gouttelettes | Froid |
                    | Ruissellement | Liquide | Gravité |

                    ```diagram
                    {"type":"cycle","title":"Cycle naturel de l'eau","items":[{"label":"Évaporation","detail":"Océans vers air"},{"label":"Condensation","detail":"Formation des nuages"},{"label":"Précipitations","detail":"Pluie ou neige"},{"label":"Ruissellement","detail":"Retour vers la mer"}]}
                    ```

                    ```diagram
                    {"type":"bar","title":"Répartition de l'eau sur Terre","unit":"%","items":[{"label":"Océans","value":97},{"label":"Glaciers","value":2},{"label":"Eau douce","value":1}]}
                    ```

                    ```diagram
                    {"type":"circuit","title":"Circuit série d'étude (loi d'Ohm)","items":[{"label":"BATTERY","detail":"12V"},{"label":"SWITCH","detail":"K1"},{"label":"RESISTOR","detail":"100Ω"},{"label":"LAMP","detail":"L1"},{"label":"AMMETER","detail":"I"}]}
                    ```

                    > Astuce : appuie sur le bouton Copier pour récupérer un texte propre sans symboles parasites.

                    ```kotlin
                    fun saluer(nom: String) = "Bonjour, ${'$'}nom !"
                    ```
                """.trimIndent(),
                createdAt = previewNow
            )
        )
    }

    var aiStreamState by remember { mutableStateOf<AiStreamState>(AiStreamState.Idle) }
    var previewToolState by remember { mutableStateOf<AiStreamState>(AiStreamState.Idle) }
    var searchQuery by remember { mutableStateOf("") }
    var aiSearchQuery by remember { mutableStateOf(AiSearchQuery()) }

    val topLevelTabs = listOf(
        PreviewRoutes.HOME to strings.navHome,
        PreviewRoutes.CHATS to strings.navChats,
        PreviewRoutes.LTB_AI to strings.navAi,
        PreviewRoutes.PROFILE to strings.navProfile
    )
    val showMainNav = currentRoute in topLevelTabs.map { it.first }
    val activeChat = previewChats.firstOrNull { it.id == activeChatId }

    Column(modifier = Modifier.fillMaxSize()) {
        // Unobtrusive indicator making clear this is a local debug preview only
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Aperçu local (Google requis dans l'APK réel)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onExitToAuth,
                    modifier = Modifier.testTag("preview_exit_to_auth_btn")
                ) {
                    Text(
                        text = "Connexion",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .consumeWindowInsets(WindowInsets.statusBars)
        ) {
            val useRail = maxWidth >= 600.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && showMainNav) {
                    NavigationRail {
                        topLevelTabs.forEach { (route, label) ->
                            val selected = currentRoute == route
                            val icon = when (route) {
                                PreviewRoutes.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                PreviewRoutes.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                                PreviewRoutes.LTB_AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
                                else -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentRoute = route },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useRail && showMainNav) {
                            NavigationBar {
                                topLevelTabs.forEach { (route, label) ->
                                    val selected = currentRoute == route
                                    val icon = when (route) {
                                        PreviewRoutes.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                        PreviewRoutes.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                                        PreviewRoutes.LTB_AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
                                        else -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentRoute = route },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("preview_nav_$route")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        when (currentRoute) {
                            PreviewRoutes.HOME -> HomeScreen(
                                profile = previewPrivateProfile,
                                chatsState = UiState.Success(previewChats.toList()),
                                currentUserId = PREVIEW_UID,
                                onOpenChats = { currentRoute = PreviewRoutes.CHATS },
                                onOpenChatRoom = { id ->
                                    activeChatId = id
                                    currentRoute = PreviewRoutes.CHAT_ROOM
                                },
                                onOpenAi = { currentRoute = PreviewRoutes.LTB_AI },
                                onOpenTool = { tool -> currentRoute = tool.route },
                                onOpenAnnouncements = { currentRoute = PreviewRoutes.ANNOUNCEMENTS },
                                latestAnnouncements = previewAnnouncements.toList()
                            )

                            PreviewRoutes.ANNOUNCEMENTS -> SchoolAnnouncementsScreen(
                                announcementsState = UiState.Success(previewAnnouncements.toList()),
                                currentUserId = PREVIEW_UID,
                                currentUserName = previewPrivateProfile.displayName,
                                currentUserRole = previewPublicProfile.roleLabel,
                                currentUserClass = previewPrivateProfile.className,
                                isPublishing = false,
                                actionMessage = null,
                                onClearMessage = {},
                                onPublish = { title, body, category, targetClass, authorRole, pinned, onDone ->
                                    previewAnnouncements.add(
                                        0,
                                        SchoolAnnouncement(
                                            id = "ann_local_${System.currentTimeMillis()}",
                                            authorId = PREVIEW_UID,
                                            authorName = previewPrivateProfile.displayName,
                                            authorRole = authorRole,
                                            title = title,
                                            body = body,
                                            category = category.storageKey,
                                            targetClass = targetClass,
                                            pinned = pinned,
                                            verifiedOfficial = false,
                                            createdAt = Timestamp(Date())
                                        )
                                    )
                                    onDone()
                                },
                                onTogglePin = { id, pinned ->
                                    val idx = previewAnnouncements.indexOfFirst { it.id == id }
                                    if (idx >= 0) previewAnnouncements[idx] = previewAnnouncements[idx].copy(pinned = pinned)
                                },
                                onDelete = { id ->
                                    previewAnnouncements.removeAll { it.id == id }
                                },
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            PreviewRoutes.CHATS -> ChatsListScreen(
                                chatsState = UiState.Success(
                                    previewChats.filter {
                                        searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)
                                    }
                                ),
                                searchQuery = searchQuery,
                                discoverableUsers = listOf(
                                    PublicUserProfile(PREVIEW_PEER_UID, "Alice", "Amie", discoverable = true)
                                ),
                                currentUser = previewPrivateProfile,
                                currentUserId = PREVIEW_UID,
                                onSearchChange = { searchQuery = it },
                                onOpenChat = { id ->
                                    activeChatId = id
                                    currentRoute = PreviewRoutes.CHAT_ROOM
                                },
                                onStartDirectChat = { _, peer ->
                                    activeChatId = "preview_chat_1"
                                    currentRoute = PreviewRoutes.CHAT_ROOM
                                },
                                onCreateGroupChat = { _, _, _ ->
                                    activeChatId = "preview_chat_2"
                                    currentRoute = PreviewRoutes.CHAT_ROOM
                                },
                                seasonalEffectMode = previewSeason
                            )

                            PreviewRoutes.CHAT_ROOM -> ChatRoomScreen(
                                chat = activeChat,
                                messagesState = UiState.Success(
                                    chatMessagesMap.filter { it.chatId == activeChat?.id }
                                ),
                                currentUserId = PREVIEW_UID,
                                currentUserName = "Sonia",
                                onBack = { currentRoute = PreviewRoutes.CHATS },
                                onSendMessage = { chat, text, type, attName, attMime, attData, duration ->
                                    val newMsg = ChatMessage(
                                        id = "local_${System.currentTimeMillis()}",
                                        chatId = chat.id,
                                        senderId = PREVIEW_UID,
                                        senderName = "Sonia",
                                        text = text,
                                        messageType = type,
                                        attachmentName = attName,
                                        attachmentMime = attMime,
                                        attachmentData = attData,
                                        durationMs = duration,
                                        memberUids = chat.memberUids,
                                        createdAt = Timestamp(Date())
                                    )
                                    chatMessagesMap.add(newMsg)
                                },
                                onMarkRead = { _, _ -> },
                                onDeleteMessageForMe = { _, msgId ->
                                    chatMessagesMap.removeAll { it.id == msgId }
                                },
                                onDeleteMessageForEveryone = { _, msgId, _, _ ->
                                    chatMessagesMap.removeAll { it.id == msgId }
                                },
                                seasonalEffectMode = previewSeason
                            )

                            PreviewRoutes.LTB_AI -> LtbAiScreen(
                                sessionsState = UiState.Success(listOf(aiSession)),
                                currentSession = aiSession,
                                messages = aiMessages.toList(),
                                streamState = aiStreamState,
                                highlightedMessageId = null,
                                searchQuery = aiSearchQuery,
                                searchResults = emptyList(),
                                onSelectSession = { _, _ -> },
                                onClearHighlight = {},
                                onCreateNewSession = { aiMessages.clear() },
                                onTogglePin = {},
                                onDeleteSession = { aiMessages.clear() },
                                onSendPrompt = { prompt, _, type, name, _, _ ->
                                    val now = Timestamp(Date())
                                    aiMessages.add(
                                        AiMessage(
                                            id = "u_${System.currentTimeMillis()}",
                                            userId = PREVIEW_UID,
                                            sessionId = aiSession.id,
                                            sessionTitle = aiSession.title,
                                            role = "user",
                                            text = prompt,
                                            attachmentType = type,
                                            attachmentName = name,
                                            createdAt = now
                                        )
                                    )
                                    aiMessages.add(
                                        AiMessage(
                                            id = "m_${System.currentTimeMillis()}",
                                            userId = PREVIEW_UID,
                                            sessionId = aiSession.id,
                                            sessionTitle = aiSession.title,
                                            role = "model",
                                            text = "### Mode aperçu actif\nConnecte ton compte Google dans l'**APK réel** (et configure `GEMINI_API_KEY` dans Cloudflare) pour recevoir de vraies réponses en direct.",
                                            createdAt = now
                                        )
                                    )
                                },
                                onSearchKeywordsChange = { aiSearchQuery = aiSearchQuery.copy(keywords = it) },
                                onSearchRoleFilterChange = { aiSearchQuery = aiSearchQuery.copy(roleFilter = it) },
                                onSearchTypeFilterChange = { aiSearchQuery = aiSearchQuery.copy(typeFilter = it) },
                                onSearchDateFilterChange = { aiSearchQuery = aiSearchQuery.copy(dateFilter = it) },
                                onOpenTool = { tool -> currentRoute = tool.route },
                                hasUserApiKey = true,
                                studyMode = preferences.aiStudyMode,
                                onStudyModeChange = { mode ->
                                    scope.launch { preferencesManager.setAiStudyMode(mode) }
                                },
                                seasonalEffectMode = previewSeason,
                                onDeleteMessage = { msg -> aiMessages.removeAll { it.id == msg.id } },
                                onCancelTurn = { aiStreamState = AiStreamState.Idle },
                                onGenerateImage = { prompt, _, _, _ ->
                                    aiMessages.add(
                                        AiMessage(
                                            id = "img_u_${System.currentTimeMillis()}",
                                            userId = PREVIEW_UID,
                                            sessionId = aiSession.id,
                                            sessionTitle = aiSession.title,
                                            role = "user",
                                            text = prompt,
                                            createdAt = Timestamp(Date())
                                        )
                                    )
                                    aiStreamState = AiStreamState.Error(
                                        "Mode aperçu : la génération d'images réelles s'exécute uniquement dans l'application connectée."
                                    )
                                }
                            )

                            PreviewRoutes.PROFILE -> ProfileScreen(
                                privateProfile = previewPrivateProfile,
                                publicProfile = previewPublicProfile,
                                preferences = preferences.copy(seasonalEffectMode = previewSeason),
                                onLanguageChange = { lang ->
                                    scope.launch { preferencesManager.setLanguage(lang) }
                                },
                                onThemeChange = { theme ->
                                    scope.launch { preferencesManager.setThemeMode(theme) }
                                },
                                onNotificationsToggle = {},
                                onSaveProfile = { name, bio, role, photoUrl, discoverable ->
                                    previewPrivateProfile = previewPrivateProfile.copy(displayName = name, bio = bio, photoUrl = photoUrl)
                                    previewPublicProfile = previewPublicProfile.copy(displayName = name, bio = bio, roleLabel = role, discoverable = discoverable)
                                },
                                onSaveAiApiKey = {},
                                onOpenSettings = { currentRoute = PreviewRoutes.SETTINGS },
                                onOpenSetupGuide = { currentRoute = PreviewRoutes.SETUP_GUIDE },
                                onSignedOut = onExitToAuth,
                                onSeasonalEffectChange = { mode ->
                                    previewSeason = mode
                                    scope.launch { preferencesManager.setSeasonalEffectMode(mode) }
                                },
                                onSaveDetailedProfile = { displayName, bio, role, photoUrl, discoverable, firstName, lastName, age, address, phone, className, studentId, schoolName ->
                                    previewPrivateProfile = previewPrivateProfile.copy(
                                        displayName = displayName,
                                        firstName = firstName,
                                        lastName = lastName,
                                        age = age,
                                        address = address,
                                        phone = phone,
                                        className = className,
                                        studentId = studentId,
                                        schoolName = schoolName,
                                        bio = bio,
                                        photoUrl = photoUrl
                                    )
                                    previewPublicProfile = previewPublicProfile.copy(
                                        displayName = displayName,
                                        bio = bio,
                                        roleLabel = role,
                                        className = className,
                                        schoolName = schoolName,
                                        discoverable = discoverable
                                    )
                                }
                            )

                            PreviewRoutes.SETTINGS -> SettingsScreen(
                                preferences = preferences.copy(seasonalEffectMode = previewSeason),
                                onLanguageChange = { lang ->
                                    scope.launch { preferencesManager.setLanguage(lang) }
                                },
                                onThemeChange = { theme ->
                                    scope.launch { preferencesManager.setThemeMode(theme) }
                                },
                                onAccentPaletteChange = { palette ->
                                    scope.launch { preferencesManager.setAccentPalette(palette) }
                                },
                                onFontStyleChange = { style ->
                                    scope.launch { preferencesManager.setFontStyle(style) }
                                },
                                onWallpaperStyleChange = { wallpaper ->
                                    scope.launch { preferencesManager.setWallpaperStyle(wallpaper) }
                                },
                                onSeasonalEffectChange = { mode ->
                                    previewSeason = mode
                                    scope.launch { preferencesManager.setSeasonalEffectMode(mode) }
                                },
                                onAnimationsEnabledChange = { enabled ->
                                    scope.launch { preferencesManager.setAnimationsEnabled(enabled) }
                                },
                                onNotificationsToggle = { enabled ->
                                    scope.launch { preferencesManager.setNotificationsEnabled(enabled) }
                                },
                                onSaveAiApiKey = { key ->
                                    scope.launch { preferencesManager.setAiApiKey(key) }
                                },
                                onBack = { currentRoute = PreviewRoutes.PROFILE }
                            )

                            PreviewRoutes.SETUP_GUIDE -> SetupGuideScreen(
                                onBack = { currentRoute = PreviewRoutes.PROFILE }
                            )

                            AppToolRoute.CALCULATOR.route -> CalculatorToolScreen(
                                aiState = AiStreamState.Idle,
                                onExplainWithAi = { _, _ -> },
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            AppToolRoute.WORD_GEN.route -> WordGeneratorToolScreen(
                                aiState = AiStreamState.Idle,
                                onGenerateWithAi = { _, _ -> },
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            AppToolRoute.PDF_GEN.route -> PdfGeneratorToolScreen(
                                aiState = AiStreamState.Idle,
                                onGenerateWithAi = { _, _ -> },
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            AppToolRoute.DOC_READER.route -> DocumentReaderToolScreen(
                                aiState = previewToolState,
                                onAnalyzeWithAi = { _, _, _ ->
                                    previewToolState = AiStreamState.Success(
                                        "### Mode aperçu actif\nTes **photos**, **musiques** et **fichiers** sont bien prêts. Connecte ton compte Google dans l'APK réel pour lancer l'examen IA complet."
                                    )
                                },
                                onBack = {
                                    previewToolState = AiStreamState.Idle
                                    currentRoute = PreviewRoutes.HOME
                                },
                                onAnalyzeMediaWithAi = { _, _, _, audioB64, audioMime ->
                                    val audioNote = if (audioB64 != null) " (audio ${audioMime ?: "mp3"} prêt)" else ""
                                    previewToolState = AiStreamState.Success(
                                        "### Examen prêt (aperçu)$audioNote\nDans l'application réelle connectée, LTB IA analyse instantanément le contenu combiné de tes photos, musiques et documents."
                                    )
                                }
                            )

                            AppToolRoute.APK_BUILDER.route -> ApkBuilderToolScreen(
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            AppToolRoute.CIRCUIT_SIM.route -> IndustrialCircuitSimulatorScreen(
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            AppToolRoute.AI_HUB.route -> AiMemoryAndTasksScreen(
                                memoriesState = UiState.Success(
                                    listOf(
                                        AiMemoryItem(
                                            id = "pm1",
                                            userId = PREVIEW_UID,
                                            title = "Classe actuelle",
                                            content = "Terminale F3 — Lycée Technique de Bangui",
                                            category = "preference",
                                            persistence = "persistent"
                                        )
                                    )
                                ),
                                tasksState = UiState.Success(
                                    listOf(
                                        AiTaskItem(
                                            id = "pt1",
                                            userId = PREVIEW_UID,
                                            title = "Rapport TP Électrotechnique",
                                            prompt = "Préparer un compte-rendu PDF sur le démarrage étoile-triangle",
                                            taskType = "pdf",
                                            status = "pending",
                                            progress = 0
                                        )
                                    )
                                ),
                                onSaveMemory = { _, _, _, _ -> },
                                onUpdateMemory = { _, _, _, _, _ -> },
                                onDeleteMemory = {},
                                onCreateTask = { _, _, _, _ -> },
                                onRunTask = { _, _ -> },
                                onPauseTask = {},
                                onConfirmTask = {},
                                onDeleteTask = {},
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )

                            AppToolRoute.EXCEL_GEN.route -> ExcelToolScreen(
                                aiState = AiStreamState.Idle,
                                onGenerateWithAi = { _, _ -> },
                                onBack = { currentRoute = PreviewRoutes.HOME }
                            )
                        }
                    }
                }
            }
        }
    }
    return true
}
