package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShapeLine
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.NotificationHelper
import com.example.core.UserAppPreferences
import com.example.core.isValidGeminiApiKeyFormat
import com.example.core.normalizeGeminiApiKey
import com.example.data.model.AppAccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.AppWallpaperStyle
import com.example.data.model.SeasonalEffectMode
import com.example.ui.components.SeasonalChatBackdrop
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.accentSwatchColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserAppPreferences,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onAccentPaletteChange: (AppAccentPalette) -> Unit,
    onFontStyleChange: (AppFontStyle) -> Unit,
    onWallpaperStyleChange: (AppWallpaperStyle) -> Unit,
    onSeasonalEffectChange: (SeasonalEffectMode) -> Unit,
    onAnimationsEnabledChange: (Boolean) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onSaveAiApiKey: (String) -> Unit,
    onBack: () -> Unit,
    showOnlineStatus: Boolean = true,
    showLastSeen: Boolean = true,
    readReceiptsEnabled: Boolean = true,
    onPrivacyChange: ((Boolean, Boolean, Boolean) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val context = LocalContext.current
    val isFrench = currentLanguage == AppLanguage.FR
    BackHandler(onBack = onBack)

    var localShowOnline by remember(showOnlineStatus) { mutableStateOf(showOnlineStatus) }
    var localShowLastSeen by remember(showLastSeen) { mutableStateOf(showLastSeen) }
    var localReadReceipts by remember(readReceiptsEnabled) { mutableStateOf(readReceiptsEnabled) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasSystemNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasSystemNotifPermission = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSystemNotifPermission = granted || NotificationHelper.hasNotificationPermission(context)
        onNotificationsToggle(hasSystemNotifPermission)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isFrench) "Paramètres" else "Settings",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancelAction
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
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live mini preview card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        SeasonalChatBackdrop(
                            season = preferences.seasonalEffectMode.resolve(),
                            wallpaperStyle = preferences.wallpaperStyle,
                            animationsEnabled = preferences.animationsEnabled,
                            subtle = true,
                            modifier = Modifier.matchParentSize()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text(
                                        text = if (isFrench) "Aperçu en direct" else "Live preview",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${paletteLabel(preferences.accentPalette, isFrench)} • ${fontLabel(preferences.fontStyle, isFrench)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                Text(
                                    text = wallpaperLabel(preferences.wallpaperStyle, isFrench),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 1. Theme & Accent Colors
                SettingsSectionCard(
                    title = if (isFrench) "Thème & Couleurs" else "Theme & Colors",
                    subtitle = if (isFrench) "Mode clair/sombre et couleur principale de l'application." else "Light/dark mode and main app accent color.",
                    icon = Icons.Filled.Palette
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeChange(ThemeMode.SYSTEM) },
                            label = { Text(strings.themeSystem) },
                            modifier = Modifier.testTag("settings_theme_system")
                        )
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            label = { Text(strings.themeLight) },
                            modifier = Modifier.testTag("settings_theme_light")
                        )
                        FilterChip(
                            selected = preferences.themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            label = { Text(strings.themeDark) },
                            modifier = Modifier.testTag("settings_theme_dark")
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppAccentPalette.entries.forEach { palette ->
                            val swatch = accentSwatchColor(palette)
                            val selected = preferences.accentPalette == palette
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onAccentPaletteChange(palette) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .testTag("settings_accent_${palette.storageKey}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(swatch, swatch.copy(alpha = 0.72f))
                                            )
                                        )
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = paletteLabel(palette, isFrench),
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = paletteLabel(palette, isFrench),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                // 2. Wallpapers
                SettingsSectionCard(
                    title = if (isFrench) "Fonds d'écran des discussions" else "Chat Wallpapers",
                    subtitle = if (isFrench) "Choisis l'ambiance derrière tes messages et LTB IA." else "Pick the backdrop behind chats and LTB AI.",
                    icon = Icons.Filled.Wallpaper
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppWallpaperStyle.entries.forEach { style ->
                            val selected = preferences.wallpaperStyle == style
                            Surface(
                                onClick = { onWallpaperStyleChange(style) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.testTag("settings_wallpaper_${style.storageKey}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = wallpaperIcon(style),
                                        contentDescription = null,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = wallpaperLabel(style, isFrench),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Fonts
                SettingsSectionCard(
                    title = if (isFrench) "Polices de caractères" else "Fonts & Typography",
                    subtitle = if (isFrench) "Change le style d'écriture dans toute l'application." else "Change the lettering style across the app.",
                    icon = Icons.Filled.FontDownload
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFontStyle.entries.forEach { font ->
                            val selected = preferences.fontStyle == font
                            val previewFamily = when (font) {
                                AppFontStyle.MODERN -> SpaceGroteskFontFamily
                                AppFontStyle.ROUNDED -> OutfitFontFamily
                                AppFontStyle.EDITORIAL -> PlayfairDisplayFontFamily
                                AppFontStyle.MINIMAL -> InterFontFamily
                                AppFontStyle.MONO -> JetBrainsMonoFontFamily
                            }
                            val bodyFamily = when (font) {
                                AppFontStyle.MODERN -> PlusJakartaFontFamily
                                AppFontStyle.ROUNDED -> OutfitFontFamily
                                AppFontStyle.EDITORIAL -> LoraFontFamily
                                AppFontStyle.MINIMAL -> InterFontFamily
                                AppFontStyle.MONO -> JetBrainsMonoFontFamily
                            }
                            Surface(
                                onClick = { onFontStyleChange(font) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_font_${font.storageKey}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fontLabel(font, isFrench),
                                            fontFamily = previewFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (isFrench) "LTB Messenger — Bonjour, prêt à étudier ?" else "LTB Messenger — Hello, ready to study?",
                                            fontFamily = bodyFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Animations & Seasons
                SettingsSectionCard(
                    title = if (isFrench) "Animations & Saisons" else "Animations & Seasons",
                    subtitle = if (isFrench) "Effet neige/glace sur le pavé d'écriture et mouvements fluides." else "Winter frost effect on the composer and smooth motion.",
                    icon = Icons.Filled.Animation
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFrench) "Animations fluides" else "Smooth animations",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isFrench) "Désactive pour économiser la batterie." else "Turn off to save battery.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.animationsEnabled,
                            onCheckedChange = onAnimationsEnabledChange,
                            modifier = Modifier.testTag("settings_animations_switch")
                        )
                    }

                    Text(
                        text = strings.seasonalEffectSetting,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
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
                                modifier = Modifier.testTag("settings_season_${mode.storageKey}")
                            )
                        }
                    }
                }

                // 5. Languages
                SettingsSectionCard(
                    title = strings.languageSetting,
                    subtitle = if (isFrench) "Langue des menus et des réponses de LTB IA." else "Interface language and LTB AI replies.",
                    icon = Icons.Filled.Language
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = lang == currentLanguage,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.nativeLabel) },
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            )
                        }
                    }
                }

                // 6. Notifications
                SettingsSectionCard(
                    title = strings.notificationsSetting,
                    subtitle = if (isFrench) "Alertes pour les nouveaux messages et discussions." else "Alerts for new messages and chats.",
                    icon = Icons.Filled.Notifications
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (preferences.notificationsEnabled && hasSystemNotifPermission) {
                                if (isFrench) "Notifications activées" else "Notifications enabled"
                            } else {
                                if (isFrench) "Notifications désactivées" else "Notifications disabled"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = preferences.notificationsEnabled && hasSystemNotifPermission,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = NotificationHelper.hasNotificationPermission(context)
                                    hasSystemNotifPermission = granted
                                    if (granted) {
                                        onNotificationsToggle(true)
                                    } else {
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onNotificationsToggle(enable)
                                }
                            },
                            modifier = Modifier.testTag("notifications_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            NotificationHelper.sendTestRingNotification(context)
                            Toast.makeText(
                                context,
                                if (isFrench) "Test de sonnerie et vibration lancé" else "Ring and vibration test triggered",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_ring_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isFrench) "Tester la sonnerie" else "Test ring alert")
                    }
                }

                // 7. Messagerie — Confidentialité
                SettingsSectionCard(
                    title = if (isFrench) "Confidentialité" else "Privacy",
                    subtitle = if (isFrench) {
                        "Contrôlez ce que les autres membres voient sur votre activité."
                    } else {
                        "Control what other members see about your activity."
                    },
                    icon = Icons.Filled.Security
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFrench) "Afficher mon statut en ligne" else "Show online status",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = localShowOnline,
                            onCheckedChange = { enabled ->
                                localShowOnline = enabled
                                onPrivacyChange?.invoke(enabled, localShowLastSeen, localReadReceipts)
                            },
                            modifier = Modifier.testTag("privacy_online_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFrench) "Afficher ma dernière connexion" else "Show last seen",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = localShowLastSeen,
                            onCheckedChange = { enabled ->
                                localShowLastSeen = enabled
                                onPrivacyChange?.invoke(localShowOnline, enabled, localReadReceipts)
                            },
                            modifier = Modifier.testTag("privacy_last_seen_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFrench) "Confirmations de lecture (coches bleues)" else "Read receipts (blue checks)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = localReadReceipts,
                            onCheckedChange = { enabled ->
                                localReadReceipts = enabled
                                onPrivacyChange?.invoke(localShowOnline, localShowLastSeen, enabled)
                            },
                            modifier = Modifier.testTag("privacy_receipts_switch")
                        )
                    }
                }

                // 8. LTB AI server-side key security
                SettingsSectionCard(
                    title = if (isFrench) "Sécurité serveur LTB AI" else "LTB AI Server Security",
                    subtitle = if (isFrench) {
                        "Les clés d'intelligence artificielle restent protégées côté serveur. Aucune clé secrète n'est exposée sur le téléphone."
                    } else {
                        "AI keys stay protected on the server. No secret API key is exposed inside the Android app."
                    },
                    icon = Icons.Filled.Key
                ) {
                    Text(
                        text = if (isFrench) {
                            "Relais sécurisé Firebase Auth actif."
                        } else {
                            "Firebase Auth secured server relay active."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (preferences.aiApiKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                onSaveAiApiKey("")
                                Toast.makeText(
                                    context,
                                    if (isFrench) "Ancienne clé locale effacée du téléphone." else "Legacy local key cleared.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("settings_ai_key_clear_btn")
                        ) {
                            Text(if (isFrench) "Supprimer l'ancienne clé locale" else "Clear legacy local key")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

private fun paletteLabel(palette: AppAccentPalette, isFrench: Boolean): String = when (palette) {
    AppAccentPalette.COBALT -> if (isFrench) "Cobalt" else "Cobalt"
    AppAccentPalette.EMERALD -> if (isFrench) "Émeraude" else "Emerald"
    AppAccentPalette.INDIGO -> if (isFrench) "Indigo" else "Indigo"
    AppAccentPalette.ROSE -> if (isFrench) "Corail" else "Rose"
    AppAccentPalette.AMBER -> if (isFrench) "Ambre" else "Amber"
    AppAccentPalette.TEAL -> if (isFrench) "Océan" else "Teal"
    AppAccentPalette.SLATE -> if (isFrench) "Graphite" else "Slate"
}

private fun fontLabel(style: AppFontStyle, isFrench: Boolean): String = when (style) {
    AppFontStyle.MODERN -> if (isFrench) "Moderne (Space Grotesk)" else "Modern (Space Grotesk)"
    AppFontStyle.ROUNDED -> if (isFrench) "Géométrique (Outfit)" else "Geometric (Outfit)"
    AppFontStyle.EDITORIAL -> if (isFrench) "Classique (Playfair & Lora)" else "Editorial (Playfair & Lora)"
    AppFontStyle.MINIMAL -> if (isFrench) "Épurée (Inter)" else "Minimal (Inter)"
    AppFontStyle.MONO -> if (isFrench) "Technique (JetBrains Mono)" else "Technical (JetBrains Mono)"
}

private fun wallpaperLabel(style: AppWallpaperStyle, isFrench: Boolean): String = when (style) {
    AppWallpaperStyle.SEASONAL -> if (isFrench) "Saisonnier" else "Seasonal"
    AppWallpaperStyle.AURORA -> if (isFrench) "Aurore" else "Aurora"
    AppWallpaperStyle.STARRY_NIGHT -> if (isFrench) "Nuit étoilée" else "Starry Night"
    AppWallpaperStyle.GEOMETRIC -> if (isFrench) "Géométrique" else "Geometric"
    AppWallpaperStyle.STUDY_GRID -> if (isFrench) "Cahier étude" else "Study Grid"
    AppWallpaperStyle.SOFT_GRADIENT -> if (isFrench) "Dégradé doux" else "Soft Gradient"
    AppWallpaperStyle.MINIMAL -> if (isFrench) "Uni épuré" else "Minimal"
}

private fun wallpaperIcon(style: AppWallpaperStyle): ImageVector = when (style) {
    AppWallpaperStyle.SEASONAL -> Icons.Filled.AcUnit
    AppWallpaperStyle.AURORA -> Icons.Filled.AutoAwesome
    AppWallpaperStyle.STARRY_NIGHT -> Icons.Filled.NightsStay
    AppWallpaperStyle.GEOMETRIC -> Icons.Filled.ShapeLine
    AppWallpaperStyle.STUDY_GRID -> Icons.Filled.GridOn
    AppWallpaperStyle.SOFT_GRADIENT -> Icons.Filled.Palette
    AppWallpaperStyle.MINIMAL -> Icons.Filled.Block
}
