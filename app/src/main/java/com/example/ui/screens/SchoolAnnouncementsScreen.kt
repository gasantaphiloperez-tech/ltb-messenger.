package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.data.model.AnnouncementCategory
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchoolAnnouncementsScreen(
    announcementsState: UiState<List<SchoolAnnouncement>>,
    currentUserId: String,
    currentUserName: String,
    currentUserRole: String,
    currentUserClass: String,
    isPublishing: Boolean,
    actionMessage: String?,
    onClearMessage: () -> Unit,
    onPublish: (
        title: String,
        body: String,
        category: AnnouncementCategory,
        targetClass: String,
        authorRole: String,
        pinned: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onTogglePin: (announcementId: String, pinned: Boolean) -> Unit,
    onDelete: (announcementId: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isFrench = LocalAppLanguage.current == AppLanguage.FR
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AnnouncementCategory?>(null) }
    var showPublishSheet by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            Toast.makeText(context, actionMessage, Toast.LENGTH_SHORT).show()
            onClearMessage()
        }
    }

    val allAnnouncements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allAnnouncements, searchQuery, selectedCategory) {
        allAnnouncements.filter { item ->
            val catOk = selectedCategory == null || AnnouncementCategory.fromKey(item.category) == selectedCategory
            val q = searchQuery.trim()
            val searchOk = q.isBlank() ||
                item.title.contains(q, ignoreCase = true) ||
                item.body.contains(q, ignoreCase = true) ||
                item.targetClass.contains(q, ignoreCase = true) ||
                item.authorName.contains(q, ignoreCase = true)
            catOk && searchOk
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isFrench) "Infos LTB Bangui" else "LTB Bangui News",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isFrench) "Lycée Technique de Bangui" else "Bangui Technical High School",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ltb_info_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPublishSheet = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(if (isFrench) "Partager une info" else "Post update") },
                modifier = Modifier.testTag("ltb_info_publish_fab")
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Partner Header Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.School, contentDescription = null)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFrench) {
                                        "Tableau d'informations du LTB"
                                    } else {
                                        "LTB Campus Information Board"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (isFrench) {
                                        "Examens, emplois du temps, communiqués officiels et notes de service partagés en direct."
                                    } else {
                                        "Exams, schedules, official notices, and class updates shared live."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
                                )
                            }
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(if (isFrench) "Rechercher une note, classe, examen..." else "Search notice, class, exam...")
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ltb_info_search_input")
                    )
                }

                // Category filter chips
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text(if (isFrench) "Toutes" else "All") }
                            )
                        }
                        items(AnnouncementCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(categoryLabel(cat, isFrench)) }
                            )
                        }
                    }
                }

                // Content states
                when (announcementsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = announcementsState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        if (filtered.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Campaign,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = if (isFrench) "Aucune information pour le moment" else "No announcements yet",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isFrench) {
                                                "Appuie sur « Partager une info » pour diffuser la première annonce aux élèves du LTB !"
                                            } else {
                                                "Tap Post update to share the first notice with LTB students!"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                AnnouncementCard(
                                    announcement = item,
                                    isAuthor = item.authorId == currentUserId,
                                    isFrench = isFrench,
                                    onShare = {
                                        val shareText = buildString {
                                            append("[LTB Bangui • ${categoryLabel(AnnouncementCategory.fromKey(item.category), true)}] ")
                                            appendLine(item.title)
                                            appendLine("Classe : ${item.targetClass}")
                                            appendLine()
                                            appendLine(item.body)
                                            appendLine()
                                            append("— ${item.authorName} (${item.authorRole}) via LTB Messenger")
                                        }
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, item.title)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Partager l'info LTB"))
                                    },
                                    onCopy = {
                                        clipboard.setText(AnnotatedString("${item.title}\n${item.body}"))
                                        Toast.makeText(
                                            context,
                                            if (isFrench) "Annonce copiée" else "Copied",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onTogglePin = { onTogglePin(item.id, !item.pinned) },
                                    onDelete = { onDelete(item.id) }
                                )
                            }
                        }
                    }
                }

                // Partnership info footer (for pitching the Lycée Technique de Bangui!)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isFrench) {
                                        "Espace Partenaire — Lycée Technique de Bangui"
                                    } else {
                                        "Partner Space — Lycée Technique de Bangui"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (isFrench) {
                                    "L’administration et les professeurs peuvent diffuser les notes de service, dates de devoirs et résultats avec le sceau officiel certifié LTB."
                                } else {
                                    "School administration and teachers can publish certified official notices, exam schedules, and results with the verified LTB seal."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPublishSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var titleInput by remember { mutableStateOf("") }
        var bodyInput by remember { mutableStateOf("") }
        var targetClassInput by remember { mutableStateOf(currentUserClass.ifBlank { "Toutes classes" }) }
        var authorRoleInput by remember { mutableStateOf(currentUserRole.ifBlank { "Élève" }) }
        var categoryInput by remember { mutableStateOf(AnnouncementCategory.ADMIN) }
        var pinnedInput by remember { mutableStateOf(false) }

        val roleSuggestions = listOf("Élève", "Délégué", "Professeur", "Club", "Administration")
        val classSuggestions = listOf("Toutes classes", "Terminale F3", "Terminale F2", "Terminale G", "1ère F3", "2nde")

        ModalBottomSheet(
            onDismissRequest = { showPublishSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isFrench) "Partager une information LTB" else "Share an LTB update",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isFrench) {
                        "Publiée au nom de $currentUserName pour tous les membres de LTB Messenger."
                    } else {
                        "Posted as $currentUserName for all LTB Messenger members."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { if (it.length <= 120) titleInput = it },
                    label = { Text(if (isFrench) "Titre de l'annonce" else "Headline") },
                    placeholder = { Text("Ex: Horaire des devoirs surveillés") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ltb_publish_title_input")
                )

                Text(
                    text = if (isFrench) "Catégorie" else "Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnnouncementCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = categoryInput == cat,
                            onClick = { categoryInput = cat },
                            label = { Text(categoryLabel(cat, isFrench)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = targetClassInput,
                    onValueChange = { if (it.length <= 60) targetClassInput = it },
                    label = { Text(if (isFrench) "Classe / Public visé" else "Target class") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(classSuggestions) { suggestion ->
                        FilterChip(
                            selected = targetClassInput == suggestion,
                            onClick = { targetClassInput = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }

                OutlinedTextField(
                    value = authorRoleInput,
                    onValueChange = { if (it.length <= 40) authorRoleInput = it },
                    label = { Text(if (isFrench) "Rôle affiché" else "Author role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roleSuggestions) { role ->
                        FilterChip(
                            selected = authorRoleInput == role,
                            onClick = { authorRoleInput = role },
                            label = { Text(role) }
                        )
                    }
                }

                OutlinedTextField(
                    value = bodyInput,
                    onValueChange = { if (it.length <= 3000) bodyInput = it },
                    label = { Text(if (isFrench) "Détails de l'information" else "Details") },
                    placeholder = { Text("Date, heure, salle, consignes importantes...") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ltb_publish_body_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isFrench) "Épingler en haut du tableau" else "Pin to top",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = pinnedInput, onCheckedChange = { pinnedInput = it })
                }

                Button(
                    onClick = {
                        onPublish(
                            titleInput,
                            bodyInput,
                            categoryInput,
                            targetClassInput,
                            authorRoleInput,
                            pinnedInput
                        ) {
                            showPublishSheet = false
                        }
                    },
                    enabled = !isPublishing && titleInput.isNotBlank() && bodyInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ltb_publish_submit_btn")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (isFrench) "Publier maintenant" else "Publish now")
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    announcement: SchoolAnnouncement,
    isAuthor: Boolean,
    isFrench: Boolean,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val category = AnnouncementCategory.fromKey(announcement.category)
    val badgeBg = when (category) {
        AnnouncementCategory.URGENT -> MaterialTheme.colorScheme.errorContainer
        AnnouncementCategory.EXAMS -> MaterialTheme.colorScheme.tertiaryContainer
        AnnouncementCategory.SCHEDULE -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when (category) {
        AnnouncementCategory.URGENT -> MaterialTheme.colorScheme.onErrorContainer
        AnnouncementCategory.EXAMS -> MaterialTheme.colorScheme.onTertiaryContainer
        AnnouncementCategory.SCHEDULE -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val formattedDate = remember(announcement.createdAt) {
        val date: Date = announcement.createdAt?.toDate() ?: return@remember ""
        SimpleDateFormat("dd MMM • HH:mm", Locale.FRENCH).format(date)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = badgeBg) {
                    Text(
                        text = categoryLabel(category, isFrench),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (announcement.targetClass.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = announcement.targetClass,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (announcement.pinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Épinglée",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (announcement.verifiedOfficial) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Officiel LTB",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isFrench) "Officiel • Lycée Technique de Bangui" else "Official • LTB Bangui",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = announcement.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append(announcement.authorName)
                        if (announcement.authorRole.isNotBlank()) append(" • ${announcement.authorRole}")
                        if (formattedDate.isNotBlank()) append(" • $formattedDate")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (isAuthor) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = if (announcement.pinned) "Désépingler" else "Épingler",
                            tint = if (announcement.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copier",
                        modifier = Modifier.size(18.dp)
                    )
                }
                TextButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isFrench) "Partager" else "Share")
                }
            }
        }
    }
}

private fun categoryLabel(category: AnnouncementCategory, isFrench: Boolean): String = when (category) {
    AnnouncementCategory.URGENT -> if (isFrench) "Urgent" else "Urgent"
    AnnouncementCategory.EXAMS -> if (isFrench) "Examens" else "Exams"
    AnnouncementCategory.SCHEDULE -> if (isFrench) "Emploi du temps" else "Schedule"
    AnnouncementCategory.ADMIN -> if (isFrench) "Administration" else "Admin"
    AnnouncementCategory.EVENT -> if (isFrench) "Événement" else "Event"
    AnnouncementCategory.COURSE -> if (isFrench) "Cours" else "Course"
}
