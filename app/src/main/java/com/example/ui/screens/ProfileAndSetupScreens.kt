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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UserAppPreferences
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
    onLanguageChange: (AppLanguage) -> Unit = {},
    onThemeChange: (ThemeMode) -> Unit = {},
    onNotificationsToggle: (Boolean) -> Unit = {},
    onSaveProfile: (name: String, bio: String, role: String, photoUrl: String?, discoverable: Boolean) -> Unit,
    onSaveAiApiKey: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenSetupGuide: () -> Unit,
    onSignedOut: () -> Unit,
    onSeasonalEffectChange: (SeasonalEffectMode) -> Unit = {},
    onSaveDetailedProfile: ((
        displayName: String,
        bio: String,
        role: String,
        photoUrl: String?,
        discoverable: Boolean,
        firstName: String,
        lastName: String,
        age: Int?,
        address: String,
        phone: String,
        className: String,
        studentId: String,
        schoolName: String
    ) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val isFrench = currentLanguage == AppLanguage.FR
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var editing by remember { mutableStateOf(false) }
    var nameInput by remember(privateProfile?.displayName) {
        mutableStateOf(privateProfile?.displayName.orEmpty())
    }
    var firstNameInput by remember(privateProfile?.firstName) {
        mutableStateOf(privateProfile?.firstName.orEmpty())
    }
    var lastNameInput by remember(privateProfile?.lastName) {
        mutableStateOf(privateProfile?.lastName.orEmpty())
    }
    var ageInput by remember(privateProfile?.age) {
        mutableStateOf(privateProfile?.age?.toString().orEmpty())
    }
    var addressInput by remember(privateProfile?.address) {
        mutableStateOf(privateProfile?.address.orEmpty())
    }
    var phoneInput by remember(privateProfile?.phone) {
        mutableStateOf(privateProfile?.phone.orEmpty())
    }
    var classNameInput by remember(privateProfile?.className) {
        mutableStateOf(privateProfile?.className.orEmpty())
    }
    var studentIdInput by remember(privateProfile?.studentId) {
        mutableStateOf(privateProfile?.studentId.orEmpty())
    }
    var schoolNameInput by remember(privateProfile?.schoolName) {
        mutableStateOf(privateProfile?.schoolName.orEmpty().ifBlank { "Lycée Technique de Bangui" })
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

            // User Profile Identity Card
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
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = privateProfile?.displayName ?: "LTB User",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = privateProfile?.email ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!publicProfile?.roleLabel.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = listOfNotNull(
                                        publicProfile.roleLabel.takeIf { it.isNotBlank() },
                                        privateProfile?.className?.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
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
                            text = privateProfile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!editing) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val fullName = listOfNotNull(
                                privateProfile?.lastName?.takeIf { it.isNotBlank() },
                                privateProfile?.firstName?.takeIf { it.isNotBlank() }
                            ).joinToString(" ")
                            if (fullName.isNotBlank()) {
                                ProfileDetailRow(
                                    icon = Icons.Filled.Person,
                                    label = if (isFrench) "Nom & Prénom" else "Full name",
                                    value = fullName
                                )
                            }
                            privateProfile?.age?.let { ageVal ->
                                ProfileDetailRow(
                                    icon = Icons.Filled.Cake,
                                    label = if (isFrench) "Âge" else "Age",
                                    value = if (isFrench) "$ageVal ans" else "$ageVal years"
                                )
                            }
                            ProfileDetailRow(
                                icon = Icons.Filled.School,
                                label = if (isFrench) "Établissement" else "School",
                                value = privateProfile?.schoolName?.ifBlank { "Lycée Technique de Bangui" }
                                    ?: "Lycée Technique de Bangui"
                            )
                            if (!privateProfile?.className.isNullOrBlank()) {
                                ProfileDetailRow(
                                    icon = Icons.Filled.Book,
                                    label = if (isFrench) "Classe / Filière" else "Class / Track",
                                    value = privateProfile.className
                                )
                            }
                            if (!privateProfile?.studentId.isNullOrBlank()) {
                                ProfileDetailRow(
                                    icon = Icons.Filled.Badge,
                                    label = if (isFrench) "Matricule" else "Student ID",
                                    value = privateProfile.studentId
                                )
                            }
                            if (!privateProfile?.address.isNullOrBlank()) {
                                ProfileDetailRow(
                                    icon = Icons.Filled.LocationOn,
                                    label = if (isFrench) "Adresse" else "Address",
                                    value = privateProfile.address
                                )
                            }
                            if (!privateProfile?.phone.isNullOrBlank()) {
                                ProfileDetailRow(
                                    icon = Icons.Filled.Phone,
                                    label = if (isFrench) "Téléphone" else "Phone",
                                    value = privateProfile.phone
                                )
                            }

                            if (fullName.isBlank() &&
                                privateProfile?.age == null &&
                                privateProfile?.address.isNullOrBlank() &&
                                privateProfile?.phone.isNullOrBlank() &&
                                privateProfile?.className.isNullOrBlank()
                            ) {
                                Text(
                                    text = if (isFrench) {
                                        "Appuie sur le crayon en haut à droite pour compléter ton nom, prénom, âge, adresse, téléphone et classe."
                                    } else {
                                        "Tap the edit icon above to add your full name, age, address, phone, and class."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (editing) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = lastNameInput,
                                onValueChange = { if (it.length <= 50) lastNameInput = it },
                                label = { Text(if (isFrench) "Nom" else "Last name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_lastname_input")
                            )
                            OutlinedTextField(
                                value = firstNameInput,
                                onValueChange = { if (it.length <= 50) firstNameInput = it },
                                label = { Text(if (isFrench) "Prénom" else "First name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_firstname_input")
                            )
                        }
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { if (it.length <= 80) nameInput = it },
                            label = { Text(strings.displayNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = ageInput,
                                onValueChange = { raw ->
                                    if (raw.length <= 3 && raw.all { it.isDigit() }) ageInput = raw
                                },
                                label = { Text(if (isFrench) "Âge" else "Age") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .width(100.dp)
                                    .testTag("profile_age_input")
                            )
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { if (it.length <= 32) phoneInput = it },
                                label = { Text(if (isFrench) "Téléphone" else "Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_phone_input")
                            )
                        }
                        OutlinedTextField(
                            value = addressInput,
                            onValueChange = { if (it.length <= 160) addressInput = it },
                            label = { Text(if (isFrench) "Adresse / Quartier" else "Address") },
                            placeholder = { Text("Ex: Bangui, Fouh") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_address_input")
                        )
                        OutlinedTextField(
                            value = schoolNameInput,
                            onValueChange = { if (it.length <= 100) schoolNameInput = it },
                            label = { Text(if (isFrench) "Établissement" else "School") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = classNameInput,
                                onValueChange = { if (it.length <= 60) classNameInput = it },
                                label = { Text(if (isFrench) "Classe / Filière" else "Class") },
                                placeholder = { Text("Ex: Tle F3") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = studentIdInput,
                                onValueChange = { if (it.length <= 40) studentIdInput = it },
                                label = { Text(if (isFrench) "Matricule" else "Student ID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = roleInput,
                            onValueChange = { if (it.length <= 60) roleInput = it },
                            label = { Text(strings.roleLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bioInput,
                            onValueChange = { if (it.length <= 240) bioInput = it },
                            label = { Text(strings.bioLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (isFrench) {
                                "Tes infos privées (âge, adresse, téléphone, matricule) restent visibles uniquement par toi."
                            } else {
                                "Private details (age, address, phone, student ID) are only visible to you."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                val parsedAge = ageInput.toIntOrNull()?.takeIf { it in 10..120 }
                                if (ageInput.isNotBlank() && parsedAge == null) {
                                    Toast.makeText(
                                        context,
                                        if (isFrench) "Âge valide entre 10 et 120 ans." else "Enter age between 10 and 120.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val fallbackDisplay = listOf(firstNameInput.trim(), lastNameInput.trim())
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" ")
                                val effectiveDisplay = nameInput.trim().ifBlank { fallbackDisplay }
                                editing = false
                                if (onSaveDetailedProfile != null) {
                                    onSaveDetailedProfile(
                                        effectiveDisplay,
                                        bioInput,
                                        roleInput,
                                        privateProfile?.photoUrl,
                                        discoverable,
                                        firstNameInput,
                                        lastNameInput,
                                        parsedAge,
                                        addressInput,
                                        phoneInput,
                                        classNameInput,
                                        studentIdInput,
                                        schoolNameInput
                                    )
                                } else {
                                    onSaveProfile(
                                        effectiveDisplay,
                                        bioInput,
                                        roleInput,
                                        privateProfile?.photoUrl,
                                        discoverable
                                    )
                                }
                                Toast.makeText(
                                    context,
                                    if (isFrench) "Profil enregistré !" else "Profile saved!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            enabled = nameInput.isNotBlank() || firstNameInput.isNotBlank() || lastNameInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_save_btn")
                        ) {
                            Text(strings.saveProfile)
                        }
                    }
                }
            }

            // Unified Settings Hub Entry Card
            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_open_settings_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = if (isFrench) "Paramètres" else "Settings",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFrench) "Paramètres" else "Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isFrench) {
                                "Langues, thèmes, couleurs, polices, fonds d'écran, animations & notifications"
                            } else {
                                "Languages, themes, colors, fonts, wallpapers, animations & notifications"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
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

@Composable
private fun ProfileDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
