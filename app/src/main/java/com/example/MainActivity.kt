package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.NotificationHelper
import com.example.core.PreferencesManager
import com.example.core.UserAppPreferences
import com.example.core.configureAppCheck
import com.example.core.stringsFor
import com.example.data.auth.UserProfileBootstrapRepository
import com.example.data.auth.authStateFlow
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.AnnouncementsRepository
import com.example.data.repository.MessagingRepository
import com.example.ui.screens.AiMemoryAndTasksScreen
import com.example.ui.screens.ApkBuilderToolScreen
import com.example.ui.screens.AppToolRoute
import com.example.ui.screens.AuthScreen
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
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.ui.theme.LtbMessengerTheme
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.AnnouncementsViewModel
import com.example.viewmodel.ChatsViewModel
import com.example.viewmodel.MainAppViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object LtbRoutes {
    const val HOME = "home"
    const val CHATS = "chats"
    const val CHAT_ROOM = "chat_room"
    const val LTB_AI = "ltb_ai"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ANNOUNCEMENTS = "announcements"
    const val SETUP_GUIDE = "setup_guide"
}

class MainActivity : ComponentActivity() {
    private var pendingChatId by mutableStateOf<String?>(null)
    private var pendingOpenAnnouncements by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI/ViewModels
        configureAppCheck(this, intent)
        NotificationHelper.ensureChannel(this)
        pendingChatId = extractOpenChatId(intent)
        pendingOpenAnnouncements = intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_ANNOUNCEMENTS, false) == true

        enableEdgeToEdge()

        setContent {
            LtbMessengerRoot(
                pendingChatId = pendingChatId,
                onConsumePendingChatId = { pendingChatId = null },
                pendingOpenAnnouncements = pendingOpenAnnouncements,
                onConsumePendingAnnouncements = { pendingOpenAnnouncements = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractOpenChatId(intent)?.let { pendingChatId = it }
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_ANNOUNCEMENTS, false)) {
            pendingOpenAnnouncements = true
        }
    }

    private fun extractOpenChatId(intent: Intent?): String? {
        return intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_CHAT_ID)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= 128 && it.all { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' } }
    }
}

@Composable
fun LtbMessengerRoot(
    pendingChatId: String? = null,
    onConsumePendingChatId: () -> Unit = {},
    pendingOpenAnnouncements: Boolean = false,
    onConsumePendingAnnouncements: () -> Unit = {}
) {
    val context = LocalContext.current
    val preferencesManager = remember(context) { PreferencesManager(context.applicationContext) }
    val preferencesOrNull by preferencesManager.preferencesFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val preferencesLoaded = preferencesOrNull != null
    val preferences = preferencesOrNull ?: UserAppPreferences()
    val scope = rememberCoroutineScope()

    val appStrings = remember(preferences.language) { stringsFor(preferences.language) }

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalAppLanguage provides preferences.language
    ) {
        LtbMessengerTheme(
            themeMode = preferences.themeMode,
            accentPalette = preferences.accentPalette,
            fontStyle = preferences.fontStyle,
            wallpaperStyle = preferences.wallpaperStyle,
            seasonalEffectMode = preferences.seasonalEffectMode,
            animationsEnabled = preferences.animationsEnabled
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                AppNavigation(
                    preferencesManager = preferencesManager,
                    preferences = preferences,
                    preferencesLoaded = preferencesLoaded,
                    pendingChatId = pendingChatId,
                    onConsumePendingChatId = onConsumePendingChatId,
                    pendingOpenAnnouncements = pendingOpenAnnouncements,
                    onConsumePendingAnnouncements = onConsumePendingAnnouncements,
                    onPreAuthLanguageChange = { lang ->
                        scope.launch { preferencesManager.setLanguage(lang) }
                    }
                )
            }
        }
    }
}

@Composable
private fun AppNavigation(
    preferencesManager: PreferencesManager,
    preferences: UserAppPreferences,
    preferencesLoaded: Boolean,
    pendingChatId: String?,
    onConsumePendingChatId: () -> Unit,
    pendingOpenAnnouncements: Boolean,
    onConsumePendingAnnouncements: () -> Unit,
    onPreAuthLanguageChange: (com.example.core.AppLanguage) -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val observedUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var authSyncTick by remember { mutableStateOf(0) }
    val user = remember(observedUser, authSyncTick) { observedUser ?: auth.currentUser }

    if (user == null) {
        var showAuthInDebug by remember { mutableStateOf(false) }
        if (!showAuthInDebug && DebugPreviewHost(
                preferencesManager = preferencesManager,
                preferences = preferences,
                onExitToAuth = { showAuthInDebug = true }
            )
        ) {
            return
        }
        AuthScreen(
            onLanguageSelected = onPreAuthLanguageChange,
            onAuthSuccess = { authSyncTick++ }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedAppShell(
                currentUserId = uid,
                preferencesManager = preferencesManager,
                preferences = preferences,
                preferencesLoaded = preferencesLoaded,
                pendingChatId = pendingChatId,
                onConsumePendingChatId = onConsumePendingChatId,
                pendingOpenAnnouncements = pendingOpenAnnouncements,
                onConsumePendingAnnouncements = onConsumePendingAnnouncements
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    preferencesManager: PreferencesManager,
    preferences: UserAppPreferences,
    preferencesLoaded: Boolean,
    pendingChatId: String?,
    onConsumePendingChatId: () -> Unit,
    pendingOpenAnnouncements: Boolean,
    onConsumePendingAnnouncements: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    var openAiWithSearch by remember { mutableStateOf(false) }
    var openChatsWithChooser by remember { mutableStateOf(false) }

    val mainViewModel: MainAppViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainAppViewModel(
                    preferencesManager = PreferencesManager(app),
                    messagingRepository = MessagingRepository(db),
                    bootstrapRepository = UserProfileBootstrapRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val chatsViewModel: ChatsViewModel = viewModel(
        key = "chats_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ChatsViewModel(
                    repository = MessagingRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val activeRelayUrl = preferences.aiRelayUrl.trim().ifBlank { BuildConfig.LTB_AI_RELAY_URL.trim() }
    val activeUserApiKey = preferences.aiApiKey.trim()
    val activeCachedRoute = preferences.aiCachedRoute.trim()
    val relayUrlRef = remember(currentUserId) { AtomicReference(activeRelayUrl) }
    val apiKeyRef = remember(currentUserId) { AtomicReference(activeUserApiKey) }
    val cachedRouteRef = remember(currentUserId) { AtomicReference(activeCachedRoute) }
    SideEffect {
        relayUrlRef.set(activeRelayUrl)
        apiKeyRef.set(activeUserApiKey)
        cachedRouteRef.set(activeCachedRoute)
    }

    val aiViewModel: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AiAssistantViewModel(
                    repository = AiRepository(
                        db = db,
                        relayUrlProvider = { relayUrlRef.get() },
                        userApiKeyProvider = { apiKeyRef.get() },
                        persistedRouteProvider = { cachedRouteRef.get() },
                        onRoutePersisted = { route ->
                            cachedRouteRef.set(route)
                            mainViewModel.setAiCachedRoute(route)
                        }
                    ),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val announcementsViewModel: AnnouncementsViewModel = viewModel(
        key = "announcements_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AnnouncementsViewModel(
                    repository = AnnouncementsRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val privateProfileState by mainViewModel.privateProfile.collectAsStateWithLifecycle()
    val privateProfile = (privateProfileState as? UiState.Success)?.data
    val publicProfile by mainViewModel.publicProfile.collectAsStateWithLifecycle()

    val announcementsState by announcementsViewModel.announcementsState.collectAsStateWithLifecycle()
    val isPublishingAnnouncement by announcementsViewModel.isPublishing.collectAsStateWithLifecycle()
    val announcementMessage by announcementsViewModel.actionMessage.collectAsStateWithLifecycle()
    val latestAnnouncements = (announcementsState as? UiState.Success)?.data.orEmpty()

    val chatsState by chatsViewModel.chatsState.collectAsStateWithLifecycle()
    val chatSearch by chatsViewModel.searchQuery.collectAsStateWithLifecycle()
    val discoverableUsers by chatsViewModel.discoverableUsers.collectAsStateWithLifecycle()
    val activeChat by chatsViewModel.activeChat.collectAsStateWithLifecycle()
    val activeMessages by chatsViewModel.activeMessages.collectAsStateWithLifecycle()
    val chatsActionError by chatsViewModel.actionError.collectAsStateWithLifecycle()
    val isCreatingChat by chatsViewModel.isCreatingChat.collectAsStateWithLifecycle()

    val aiSessionsState by aiViewModel.sessionsState.collectAsStateWithLifecycle()
    val aiCurrentSession by aiViewModel.currentSession.collectAsStateWithLifecycle()
    val aiMessages by aiViewModel.currentSessionMessages.collectAsStateWithLifecycle()
    val aiStreamState by aiViewModel.streamState.collectAsStateWithLifecycle()
    val aiHighlightId by aiViewModel.highlightedMessageId.collectAsStateWithLifecycle()
    val aiSearchQuery by aiViewModel.searchQuery.collectAsStateWithLifecycle()
    val aiSearchResults by aiViewModel.searchResults.collectAsStateWithLifecycle()
    val aiToolOutputState by aiViewModel.toolOutputState.collectAsStateWithLifecycle()
    val aiLocalImages by aiViewModel.localImages.collectAsStateWithLifecycle()
    val aiIsGeneratingImage by aiViewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val aiMemoriesState by aiViewModel.memoriesState.collectAsStateWithLifecycle()
    val aiTasksState by aiViewModel.tasksState.collectAsStateWithLifecycle()
    val aiToolBanner by aiViewModel.lastToolBanner.collectAsStateWithLifecycle()

    val activeChatId by chatsViewModel.activeChatId.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Request Android 13+ notification permission once after preferences load when notifications are enabled
    var promptedNotifPermission by rememberSaveable(currentUserId) { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            mainViewModel.setNotificationsEnabled(false)
        }
    }
    LaunchedEffect(currentUserId, preferencesLoaded, preferences.notificationsEnabled) {
        if (preferencesLoaded &&
            preferences.notificationsEnabled &&
            !promptedNotifPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            promptedNotifPermission = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Track foreground/route/active chat for global incoming message notifications (stays active while minimized)
    val isAppInForegroundRef = remember {
        AtomicBoolean(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppInForegroundRef.set(true)
                    mainViewModel.updatePresence(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppInForegroundRef.set(false)
                    mainViewModel.updatePresence(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationsEnabledRef = remember(currentUserId) { AtomicBoolean(preferences.notificationsEnabled) }
    val currentRouteRef = remember(currentUserId) { AtomicReference(currentRoute) }
    val activeChatIdRef = remember(currentUserId) { AtomicReference(activeChatId) }
    SideEffect {
        notificationsEnabledRef.set(preferences.notificationsEnabled)
        currentRouteRef.set(currentRoute)
        activeChatIdRef.set(activeChatId)
    }

    val seenChatSignatures = remember(currentUserId) { AtomicReference<Map<String, String>?>(null) }
    LaunchedEffect(currentUserId) {
        val appContext = context.applicationContext
        chatsViewModel.rawChatsState.collect { state ->
            val chats = (state as? UiState.Success)?.data ?: return@collect
            val suppressedChatId = if (
                isAppInForegroundRef.get() && currentRouteRef.get() == LtbRoutes.CHAT_ROOM
            ) {
                activeChatIdRef.get()
            } else {
                null
            }
            val result = NotificationHelper.detectNewIncomingChats(
                previousSignatures = seenChatSignatures.get(),
                chats = chats,
                currentUserId = currentUserId,
                suppressedChatId = suppressedChatId
            )
            seenChatSignatures.set(result.updatedSignatures)
            if (notificationsEnabledRef.get()) {
                result.chatsToNotify.forEach { chat ->
                    val senderName = chat.memberNames[chat.lastMessageSenderId]
                        ?.takeIf { it.isNotBlank() }
                        ?: chat.title.ifBlank { "LTB Messenger" }
                    NotificationHelper.showIncomingMessageNotification(
                        context = appContext,
                        senderName = senderName,
                        messagePreview = chat.lastMessageText,
                        chatId = chat.id
                    )
                }
            }
        }
    }

    val seenAnnouncementIds = remember(currentUserId) { AtomicReference<Set<String>?>(null) }
    LaunchedEffect(currentUserId) {
        val appContext = context.applicationContext
        announcementsViewModel.announcementsState.collect { state ->
            val announcements = (state as? UiState.Success)?.data ?: return@collect
            val result = NotificationHelper.detectNewAnnouncements(
                previousIds = seenAnnouncementIds.get(),
                announcements = announcements,
                currentUserId = currentUserId
            )
            seenAnnouncementIds.set(result.updatedIds)
            val alreadyViewingAnnouncements =
                isAppInForegroundRef.get() && currentRouteRef.get() == LtbRoutes.ANNOUNCEMENTS
            if (notificationsEnabledRef.get() && !alreadyViewingAnnouncements) {
                result.announcementsToNotify.forEach { announcement ->
                    NotificationHelper.showAnnouncementNotification(
                        context = appContext,
                        announcement = announcement
                    )
                }
            }
        }
    }

    LaunchedEffect(pendingChatId, currentUserId) {
        val targetChatId = pendingChatId ?: return@LaunchedEffect
        chatsViewModel.openChat(targetChatId)
        if (currentRouteRef.get() != LtbRoutes.CHAT_ROOM) {
            navController.navigate(LtbRoutes.CHAT_ROOM) {
                launchSingleTop = true
            }
        }
        onConsumePendingChatId()
    }

    LaunchedEffect(pendingOpenAnnouncements, currentUserId) {
        if (!pendingOpenAnnouncements) return@LaunchedEffect
        if (currentRouteRef.get() != LtbRoutes.ANNOUNCEMENTS) {
            navController.navigate(LtbRoutes.ANNOUNCEMENTS) {
                launchSingleTop = true
            }
        }
        onConsumePendingAnnouncements()
    }

    val topLevelTabs = listOf(
        LtbRoutes.HOME to strings.navHome,
        LtbRoutes.CHATS to strings.navChats,
        LtbRoutes.LTB_AI to strings.navAi,
        LtbRoutes.PROFILE to strings.navProfile
    )
    val showMainNav = currentRoute in topLevelTabs.map { it.first }

    val navigateToTab: (String) -> Unit = { route ->
        if (route != LtbRoutes.LTB_AI) openAiWithSearch = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showMainNav) {
                NavigationRail {
                    topLevelTabs.forEach { (route, label) ->
                        val selected = currentRoute == route
                        val icon = when (route) {
                            LtbRoutes.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                            LtbRoutes.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                            LtbRoutes.LTB_AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
                            else -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(route) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("nav_rail_$route")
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
                                    LtbRoutes.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                    LtbRoutes.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
                                    LtbRoutes.LTB_AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
                                    else -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(route) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_bar_$route")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = LtbRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    composable(LtbRoutes.HOME) {
                        HomeScreen(
                            profile = privateProfile,
                            chatsState = chatsState,
                            currentUserId = currentUserId,
                            onOpenChats = {
                                openChatsWithChooser = true
                                navigateToTab(LtbRoutes.CHATS)
                            },
                            onOpenChatRoom = { chatId ->
                                chatsViewModel.openChat(chatId)
                                navController.navigate(LtbRoutes.CHAT_ROOM)
                            },
                            onOpenAi = { openSearch ->
                                openAiWithSearch = openSearch
                                navigateToTab(LtbRoutes.LTB_AI)
                            },
                            onOpenTool = { tool ->
                                aiViewModel.resetToolOutput()
                                navController.navigate(tool.route)
                            },
                            onOpenAnnouncements = {
                                navController.navigate(LtbRoutes.ANNOUNCEMENTS)
                            },
                            latestAnnouncements = latestAnnouncements
                        )
                    }

                    composable(LtbRoutes.ANNOUNCEMENTS) {
                        SchoolAnnouncementsScreen(
                            announcementsState = announcementsState,
                            currentUserId = currentUserId,
                            currentUserName = privateProfile?.displayName ?: "Membre LTB",
                            currentUserRole = publicProfile?.roleLabel ?: "Élève",
                            currentUserClass = privateProfile?.className ?: "",
                            isPublishing = isPublishingAnnouncement,
                            actionMessage = announcementMessage,
                            onClearMessage = announcementsViewModel::clearMessage,
                            onPublish = { title, body, category, targetClass, authorRole, pinned, onDone ->
                                announcementsViewModel.publishAnnouncement(
                                    authorName = privateProfile?.displayName ?: "Membre LTB",
                                    authorRole = authorRole,
                                    title = title,
                                    body = body,
                                    category = category,
                                    targetClass = targetClass,
                                    pinned = pinned,
                                    onSuccess = onDone
                                )
                            },
                            onTogglePin = announcementsViewModel::togglePin,
                            onDelete = announcementsViewModel::deleteAnnouncement,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(LtbRoutes.CHATS) {
                        ChatsListScreen(
                            chatsState = chatsState,
                            searchQuery = chatSearch,
                            discoverableUsers = discoverableUsers,
                            currentUser = privateProfile,
                            currentUserId = currentUserId,
                            onSearchChange = chatsViewModel::setSearchQuery,
                            onOpenChat = { chatId ->
                                chatsViewModel.openChat(chatId)
                                navController.navigate(LtbRoutes.CHAT_ROOM)
                            },
                            onStartDirectChat = { me, peer ->
                                chatsViewModel.startDirectChat(me, peer) {
                                    navController.navigate(LtbRoutes.CHAT_ROOM)
                                }
                            },
                            onCreateGroupChat = { me, title, members ->
                                chatsViewModel.createGroupChat(me, title, members) {
                                    navController.navigate(LtbRoutes.CHAT_ROOM)
                                }
                            },
                            actionError = chatsActionError,
                            isCreatingChat = isCreatingChat,
                            initialOpenNewChat = openChatsWithChooser,
                            onConsumeInitialNewChat = { openChatsWithChooser = false },
                            onClearError = chatsViewModel::clearError,
                            seasonalEffectMode = preferences.seasonalEffectMode
                        )
                    }

                    composable(LtbRoutes.CHAT_ROOM) {
                        val allChats = (chatsState as? UiState.Success)?.data.orEmpty()
                        val peerUid = activeChat?.takeIf { !it.group }
                            ?.memberUids?.firstOrNull { it != currentUserId }
                        val peerProfile = peerUid?.let { uid ->
                            discoverableUsers.firstOrNull { it.userId == uid }
                        }
                        val peerSubtitle = remember(peerProfile) {
                            when {
                                peerProfile == null -> null
                                peerProfile.showOnlineStatus && peerProfile.online -> "En ligne"
                                peerProfile.showLastSeen && peerProfile.lastSeenAt != null -> {
                                    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                                    "Vu à ${fmt.format(peerProfile.lastSeenAt.toDate())}"
                                }
                                else -> null
                            }
                        }
                        ChatRoomScreen(
                            chat = activeChat,
                            messagesState = activeMessages,
                            currentUserId = currentUserId,
                            currentUserName = privateProfile?.displayName ?: "Utilisateur",
                            onBack = {
                                chatsViewModel.openChat(null)
                                navController.popBackStack()
                            },
                            onSendMessage = { chat, text, type, attName, attMime, attData, duration ->
                                chatsViewModel.sendMessage(
                                    chat = chat,
                                    senderName = privateProfile?.displayName ?: "Utilisateur",
                                    text = text,
                                    messageType = type,
                                    attachmentName = attName,
                                    attachmentMime = attMime,
                                    attachmentData = attData,
                                    durationMs = duration
                                )
                            },
                            onMarkRead = { chatId, msgs ->
                                chatsViewModel.markMessagesAsRead(
                                    chatId = chatId,
                                    messages = msgs,
                                    sendReadReceipt = privateProfile?.readReceiptsEnabled ?: true
                                )
                            },
                            onDeleteMessageForMe = chatsViewModel::deleteMessageForMe,
                            onDeleteMessageForEveryone = chatsViewModel::deleteMessageForEveryone,
                            seasonalEffectMode = preferences.seasonalEffectMode,
                            availableChats = allChats,
                            peerSubtitle = peerSubtitle,
                            onReactMessage = chatsViewModel::toggleReaction,
                            onEditMessage = chatsViewModel::editMessage,
                            onForwardMessage = { targetChat, original ->
                                chatsViewModel.forwardMessage(
                                    targetChat = targetChat,
                                    senderName = privateProfile?.displayName ?: "Utilisateur",
                                    original = original
                                )
                            },
                            onSendReplyMessage = { chat, text, replyId, replySender, replyText ->
                                chatsViewModel.sendMessage(
                                    chat = chat,
                                    senderName = privateProfile?.displayName ?: "Utilisateur",
                                    text = text,
                                    replyToMessageId = replyId,
                                    replyToSenderName = replySender,
                                    replyToText = replyText
                                )
                            }
                        )
                    }

                    composable(LtbRoutes.LTB_AI) {
                        LtbAiScreen(
                            sessionsState = aiSessionsState,
                            currentSession = aiCurrentSession,
                            messages = aiMessages,
                            streamState = aiStreamState,
                            highlightedMessageId = aiHighlightId,
                            searchQuery = aiSearchQuery,
                            searchResults = aiSearchResults,
                            initialOpenSearch = openAiWithSearch,
                            onSelectSession = { sId, msgId -> aiViewModel.selectSession(sId, msgId) },
                            onClearHighlight = aiViewModel::clearHighlight,
                            onCreateNewSession = aiViewModel::createNewSession,
                            onTogglePin = aiViewModel::togglePin,
                            onDeleteSession = { sess -> aiViewModel.deleteSession(sess, context) },
                            onSendPrompt = { prompt, lang, type, name, bmp, docText ->
                                aiViewModel.sendPrompt(
                                    prompt = prompt,
                                    language = lang,
                                    attachmentType = type,
                                    attachmentName = name,
                                    attachedImage = bmp,
                                    documentTextContext = docText,
                                    studyMode = preferences.aiStudyMode,
                                    learnerLevel = publicProfile?.roleLabel
                                )
                            },
                            onSearchKeywordsChange = aiViewModel::updateSearchKeywords,
                            onSearchRoleFilterChange = aiViewModel::updateRoleFilter,
                            onSearchTypeFilterChange = aiViewModel::updateTypeFilter,
                            onSearchDateFilterChange = aiViewModel::updateDateFilter,
                            onOpenTool = { tool ->
                                aiViewModel.resetToolOutput()
                                navController.navigate(tool.route)
                            },
                            hasUserApiKey = activeUserApiKey.isNotBlank(),
                            onSaveAiApiKey = { newKey ->
                                mainViewModel.setAiApiKey(newKey)
                                aiViewModel.clearStreamError()
                            },
                            studyMode = preferences.aiStudyMode,
                            onStudyModeChange = mainViewModel::setAiStudyMode,
                            seasonalEffectMode = preferences.seasonalEffectMode,
                            onDeleteMessage = { msg -> aiViewModel.deleteMessage(msg, context) },
                            onCancelTurn = aiViewModel::cancelActiveTurn,
                            onSendVoicePrompt = { prompt, lang ->
                                aiViewModel.sendPrompt(
                                    prompt = prompt,
                                    language = lang,
                                    attachmentType = "none",
                                    attachmentName = null,
                                    attachedImage = null,
                                    documentTextContext = null,
                                    studyMode = com.example.data.model.AiStudyMode.FAST,
                                    learnerLevel = publicProfile?.roleLabel
                                )
                            },
                            localImages = aiLocalImages,
                            isGeneratingImage = aiIsGeneratingImage,
                            onGenerateImage = { prompt, lang, inputBmp, inputName ->
                                aiViewModel.generateImage(
                                    context = context,
                                    prompt = prompt,
                                    language = lang,
                                    inputImage = inputBmp,
                                    inputImageName = inputName
                                )
                            },
                            onLoadLocalImages = { msgs -> aiViewModel.loadCachedImages(context, msgs) },
                            onOpenMemoryAndTasks = { navController.navigate(AppToolRoute.AI_HUB.route) },
                            toolBanner = aiToolBanner,
                            onClearToolBanner = aiViewModel::clearToolBanner
                        )
                    }

                    composable(LtbRoutes.PROFILE) {
                        ProfileScreen(
                            privateProfile = privateProfile,
                            publicProfile = publicProfile,
                            preferences = preferences,
                            onLanguageChange = mainViewModel::setLanguage,
                            onThemeChange = mainViewModel::setThemeMode,
                            onNotificationsToggle = mainViewModel::setNotificationsEnabled,
                            onSaveProfile = { name, bio, role, photoUrl, discoverable ->
                                mainViewModel.updateProfile(name, bio, role, photoUrl, discoverable)
                            },
                            onSaveAiApiKey = mainViewModel::setAiApiKey,
                            onOpenSettings = { navController.navigate(LtbRoutes.SETTINGS) },
                            onOpenSetupGuide = { navController.navigate(LtbRoutes.SETUP_GUIDE) },
                            onSignedOut = {},
                            onSeasonalEffectChange = mainViewModel::setSeasonalEffectMode,
                            onSaveDetailedProfile = { displayName, bio, role, photoUrl, discoverable, firstName, lastName, age, address, phone, className, studentId, schoolName ->
                                mainViewModel.updateProfile(
                                    displayName = displayName,
                                    bio = bio,
                                    roleLabel = role,
                                    photoUrl = photoUrl,
                                    discoverable = discoverable,
                                    firstName = firstName,
                                    lastName = lastName,
                                    age = age,
                                    address = address,
                                    phone = phone,
                                    className = className,
                                    studentId = studentId,
                                    schoolName = schoolName
                                )
                            }
                        )
                    }

                    composable(LtbRoutes.SETTINGS) {
                        SettingsScreen(
                            preferences = preferences,
                            onLanguageChange = mainViewModel::setLanguage,
                            onThemeChange = mainViewModel::setThemeMode,
                            onAccentPaletteChange = mainViewModel::setAccentPalette,
                            onFontStyleChange = mainViewModel::setFontStyle,
                            onWallpaperStyleChange = mainViewModel::setWallpaperStyle,
                            onSeasonalEffectChange = mainViewModel::setSeasonalEffectMode,
                            onAnimationsEnabledChange = mainViewModel::setAnimationsEnabled,
                            onNotificationsToggle = mainViewModel::setNotificationsEnabled,
                            onSaveAiApiKey = mainViewModel::setAiApiKey,
                            onBack = { navController.popBackStack() },
                            showOnlineStatus = privateProfile?.showOnlineStatus ?: true,
                            showLastSeen = privateProfile?.showLastSeen ?: true,
                            readReceiptsEnabled = privateProfile?.readReceiptsEnabled ?: true,
                            onPrivacyChange = { showOnline, showLast, readReceipts ->
                                mainViewModel.updatePrivacySettings(showOnline, showLast, readReceipts)
                            }
                        )
                    }

                    composable(LtbRoutes.SETUP_GUIDE) {
                        SetupGuideScreen(onBack = { navController.popBackStack() })
                    }

                    composable(AppToolRoute.CALCULATOR.route) {
                        CalculatorToolScreen(
                            aiState = aiToolOutputState,
                            onExplainWithAi = { prompt, lang ->
                                aiViewModel.runToolAnalysis(prompt, lang, null)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppToolRoute.WORD_GEN.route) {
                        WordGeneratorToolScreen(
                            aiState = aiToolOutputState,
                            onGenerateWithAi = { prompt, lang ->
                                aiViewModel.runToolAnalysis(prompt, lang, null)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppToolRoute.PDF_GEN.route) {
                        PdfGeneratorToolScreen(
                            aiState = aiToolOutputState,
                            onGenerateWithAi = { prompt, lang ->
                                aiViewModel.runToolAnalysis(prompt, lang, null)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppToolRoute.DOC_READER.route) {
                        DocumentReaderToolScreen(
                            aiState = aiToolOutputState,
                            onAnalyzeWithAi = { prompt, lang, bmp ->
                                aiViewModel.runToolAnalysis(prompt, lang, bmp)
                            },
                            onBack = { navController.popBackStack() },
                            onAnalyzeMediaWithAi = { prompt, lang, bmp, audioB64, audioMime ->
                                aiViewModel.runToolAnalysis(prompt, lang, bmp, audioB64, audioMime)
                            }
                        )
                    }

                    composable(AppToolRoute.AI_HUB.route) {
                        AiMemoryAndTasksScreen(
                            memoriesState = aiMemoriesState,
                            tasksState = aiTasksState,
                            onSaveMemory = aiViewModel::saveMemory,
                            onUpdateMemory = aiViewModel::updateMemory,
                            onDeleteMemory = aiViewModel::deleteMemory,
                            onCreateTask = aiViewModel::createTask,
                            onRunTask = { task, lang -> aiViewModel.runTask(context, task, lang) },
                            onPauseTask = aiViewModel::pauseTask,
                            onConfirmTask = aiViewModel::confirmTask,
                            onDeleteTask = aiViewModel::deleteTask,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppToolRoute.EXCEL_GEN.route) {
                        ExcelToolScreen(
                            aiState = aiToolOutputState,
                            onGenerateWithAi = { prompt, lang ->
                                aiViewModel.runToolAnalysis(prompt, lang, null)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppToolRoute.CIRCUIT_SIM.route) {
                        IndustrialCircuitSimulatorScreen(onBack = { navController.popBackStack() })
                    }

                    composable(AppToolRoute.APK_BUILDER.route) {
                        ApkBuilderToolScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
