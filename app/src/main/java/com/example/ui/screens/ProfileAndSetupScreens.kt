package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UserAppPreferences
import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.auth.signOutUser
import com.example.data.model.PrivateUserProfile
import com.example.data.model.PublicUserProfile
import com.example.data.model.SeasonalEffectMode
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    privateProfile: PrivateUserProfile?,
    publicProfile: PublicUserProfile?,
    preferences: UserAppPreferences,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onSaveProfile: (name: String, bio: String, role: String, photoUrl: String?, discoverable: Boolean) -> Unit,
    onSaveAiApiKey: (String) -> Unit,
    onOpenSetupGuide: () -> Unit,
    onSignedOut: () -> Unit,
    onSeasonalEffectChange: (SeasonalEffectMode) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var editing by remember { mutableStateOf(false) }
    var nameInput by remember(privateProfile?.displayName) {
        mutableStateOf(privateProfile?.displayName.orEmpty())
    }
    var bioInput by remember(privateProfile?.bio) {
        mutableStateOf(privateProfile?.bio.orEmpty())
    }
    var roleInput by remember(publicProfile?.roleLabel) {
        mutableStateOf(publicProfile?.roleLabel.orEmpty())
    }
    var discoverable by remember(publicProfile?.discoverable) {
        mutableStateOf(publicProfile?.discoverable ?: true)
    }
    var aiKeyInput by remember(preferences.aiApiKey) {
        mutableStateOf(preferences.aiApiKey)
    }
    var showAiKey by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsToggle(granted)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
                )
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = strings.profileHeader,
                style = MaterialTheme.typography.headlineMedium
            )

            // User Profile Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        UserAvatar(
                            name = privateProfile?.displayName ?: "LTB",
                            photoUrl = privateProfile?.photoUrl,
                            size = 60.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = privateProfile?.displayName ?: "LTB User",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = privateProfile?.email ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!publicProfile?.roleLabel.isNullOrBlank()) {
                                Text(
                                    text = publicProfile?.roleLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { editing = !editing },
                            modifier = Modifier.testTag("profile_edit_toggle_btn")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.editProfile)
                        }
                    }

                    if (!editing && !privateProfile?.bio.isNullOrBlank()) {
                        Text(
                            text = privateProfile?.bio.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (editing) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text(strings.displayNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bioInput,
                            onValueChange = { bioInput = it },
                            label = { Text(strings.bioLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = roleInput,
                            onValueChange = { roleInput = it },
                            label = { Text(strings.roleLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.discoverableSetting,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(checked = discoverable, onCheckedChange = { discoverable = it })
                        }
                        Button(
                            onClick = {
                                editing = false
                                onSaveProfile(
                                    nameInput,
                                    bioInput,
                                    roleInput,
                                    privateProfile?.photoUrl,
                                    discoverable
                                )
                                Toast.makeText(context, "OK", Toast.LENGTH_SHORT).show()
                            },
                            enabled = nameInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_save_btn")
                        ) {
                            Text(strings.saveProfile)
                        }
                    }
                }
            }

            // Language Switcher Card (5 languages)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.languageSetting, style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = lang == currentLanguage,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.nativeLabel) },
                                modifier = Modifier.testTag("profile_lang_${lang.code}")
                            )
                        }
                    }
                }
            }

            // Theme & Notifications Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.themeSetting, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeChange(ThemeMode.SYSTEM) },
                            label = { Text(strings.themeSystem) }
                        )
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            label = { Text(strings.themeLight) }
                        )
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            label = { Text(strings.themeDark) }
                        )
                    }

                    Text(strings.seasonalEffectSetting, style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SeasonalEffectMode.entries.forEach { mode ->
                            val (label, icon) = when (mode) {
                                SeasonalEffectMode.AUTO -> strings.seasonAuto to Icons.Filled.AutoAwesome
                                SeasonalEffectMode.WINTER -> strings.seasonWinter to Icons.Filled.AcUnit
                                SeasonalEffectMode.SPRING -> strings.seasonSpring to Icons.Filled.LocalFlorist
                                SeasonalEffectMode.SUMMER -> strings.seasonSummer to Icons.Filled.WbSunny
                                SeasonalEffectMode.AUTUMN -> strings.seasonAutumn to Icons.Filled.Eco
                                SeasonalEffectMode.OFF -> strings.seasonOff to Icons.Filled.Block
                            }
                            FilterChip(
                                selected = preferences.seasonalEffectMode == mode,
                                onClick = { onSeasonalEffectChange(mode) },
                                label = { Text(label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("profile_season_${mode.storageKey}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.notificationsSetting,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = preferences.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onNotificationsToggle(true)
                                    else notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onNotificationsToggle(enable)
                                }
                            }
                        )
                    }
                }
            }

            // On-device LTB AI Key (stays strictly on this phone, never stored in APK)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.aiKeySectionTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = strings.aiKeyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = aiKeyInput,
                        onValueChange = { aiKeyInput = it },
                        label = { Text(strings.aiKeyLabel) },
                        singleLine = true,
                        visualTransformation = if (showAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showAiKey = !showAiKey }) {
                                Icon(
                                    imageVector = if (showAiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = strings.aiKeyLabel
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_ai_key_input")
                    )
                    val trimmedKey = normalizeGeminiApiKey(aiKeyInput)
                    val isKeyValid = trimmedKey.isEmpty() || isValidGeminiApiKeyFormat(trimmedKey)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveAiApiKey(trimmedKey)
                                Toast.makeText(context, strings.aiKeySavedMessage, Toast.LENGTH_SHORT).show()
                            },
                            enabled = isKeyValid && trimmedKey.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_ai_key_save_btn")
                        ) {
                            Text(strings.saveProfile)
                        }
                        if (preferences.aiApiKey.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    aiKeyInput = ""
                                    onSaveAiApiKey("")
                                    Toast.makeText(context, strings.aiKeyClearButton, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("profile_ai_key_clear_btn")
                            ) {
                                Text(strings.aiKeyClearButton)
                            }
                        }
                    }
                }
            }

            // Setup & Architecture Guide
            OutlinedButton(
                onClick = onOpenSetupGuide,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_setup_guide_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Book, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.setupGuideButton)
            }

            // Sign Out
            Button(
                onClick = {
                    signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_sign_out_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.signOutButton)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupGuideScreen(onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.setupGuideButton) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("setup_guide_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancelAction)
                    }
                },
                windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideSection(
                title = "1. Configuration Firebase (Auth, Firestore & AI Logic)",
                body = "• Authentication : Google Sign-In via Jetpack Credential Manager (google-services.json + SHA-1/SHA-256).\n" +
                    "• Cloud Firestore : Base nommée configurée dans res/values/firebase_applet_config.xml avec règles Zero-Trust (firestore.rules).\n" +
                    "• Firebase Cloud Messaging & Storage : Actifs dans la console Firebase si vous souhaitez ajouter des push serveur ou des vidéos volumineuses (>1 Mo)."
            )
            GuideSection(
                title = "2. Activation de LTB AI sur APK hors Google Play",
                body = "• Pour votre usage personnel : collez votre clé gratuite Google AI Studio (AQ... / AIza...) dans Profil → Clé LTB AI. Elle reste stockée uniquement sur votre téléphone et n'est jamais incluse dans l'APK.\n" +
                    "• Pour que tous les autres utilisateurs puissent utiliser LTB AI sans saisir de clé : déployez le relais gratuit relay-worker/worker.js sur Cloudflare Workers avec votre secret GEMINI_API_KEY, puis ajoutez son URL HTTPS dans GitHub Secrets/Variables sous le nom LTB_AI_RELAY_URL et recompilez l'APK."
            )
            GuideSection(
                title = "3. Compilation d'un fichier APK installable",
                body = "• Debug APK : exécutez `gradle :app:assembleDebug` -> app/build/outputs/apk/debug/app-debug.apk.\n" +
                    "• Release APK / AAB : configurez KEYSTORE_PATH, STORE_PASSWORD et KEY_PASSWORD, puis exécutez `gradle :app:assembleRelease` ou `gradle :app:bundleRelease`."
            )
        }
    }
}

@Composable
private fun GuideSection(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
