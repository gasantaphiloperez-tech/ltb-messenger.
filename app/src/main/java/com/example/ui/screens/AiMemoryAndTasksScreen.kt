package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.data.model.AiMemoryItem
import com.example.data.model.AiTaskItem
import com.example.data.model.UiState
import com.example.tools.DocumentGenerators
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiMemoryAndTasksScreen(
    memoriesState: UiState<List<AiMemoryItem>>,
    tasksState: UiState<List<AiTaskItem>>,
    onSaveMemory: (title: String, content: String, category: String, persistence: String) -> Unit,
    onUpdateMemory: (id: String, title: String, content: String, category: String, persistence: String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onCreateTask: (title: String, prompt: String, taskType: String, requiresConfirmation: Boolean) -> Unit,
    onRunTask: (AiTaskItem, AppLanguage) -> Unit,
    onPauseTask: (String) -> Unit,
    onConfirmTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    var selectedTab by remember { mutableIntStateOf(0) }

    var showMemoryDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<AiMemoryItem?>(null) }

    var showTaskDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
                ),
                title = {
                    Column {
                        Text(
                            text = "Mémoire & Tâches LTB AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Contrôle total sur ce que l'assistant retient et prépare",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_hub_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingMemory = null
                        showMemoryDialog = true
                    } else {
                        showTaskDialog = true
                    }
                },
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("ai_hub_fab_add")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = if (selectedTab == 0) "Ajouter une mémoire" else "Créer une tâche"
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Mémoire") },
                        icon = { Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("ai_hub_tab_memory")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Tâches") },
                        icon = { Icon(Icons.Filled.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("ai_hub_tab_tasks")
                    )
                }

                if (selectedTab == 0) {
                    when (memoriesState) {
                        is UiState.Loading -> LoadingHubView()
                        is UiState.Error -> ErrorHubView(memoriesState.message)
                        is UiState.Success -> {
                            val items = memoriesState.data
                            if (items.isEmpty()) {
                                EmptyHubView(
                                    title = "Aucune mémoire enregistrée",
                                    body = "Ajoute tes préférences (classe, matières, projets en cours) ou écris simplement « Retiens que... » dans LTB AI."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(items, key = { it.id }) { mem ->
                                        MemoryCard(
                                            memory = mem,
                                            onEdit = {
                                                editingMemory = mem
                                                showMemoryDialog = true
                                            },
                                            onDelete = { onDeleteMemory(mem.id) }
                                        )
                                    }
                                    item { Spacer(modifier = Modifier.height(72.dp)) }
                                }
                            }
                        }
                    }
                } else {
                    when (tasksState) {
                        is UiState.Loading -> LoadingHubView()
                        is UiState.Error -> ErrorHubView(tasksState.message)
                        is UiState.Success -> {
                            val tasks = tasksState.data
                            if (tasks.isEmpty()) {
                                EmptyHubView(
                                    title = "Aucune tâche en file d'attente",
                                    body = "Demande à LTB AI de préparer un rapport PDF, Word, Excel ou une analyse. Tu peux suivre la progression et recevoir une notification dès que c'est prêt."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(tasks, key = { it.id }) { task ->
                                        TaskCard(
                                            task = task,
                                            onConfirm = { onConfirmTask(task.id) },
                                            onRun = { onRunTask(task, language) },
                                            onPause = { onPauseTask(task.id) },
                                            onDelete = { onDeleteTask(task.id) },
                                            onShareOutput = { fileName ->
                                                val file = File(File(context.filesDir, "generated_docs"), fileName)
                                                if (file.exists()) {
                                                    val mime = when {
                                                        fileName.endsWith(".pdf", true) -> "application/pdf"
                                                        fileName.endsWith(".docx", true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                                        fileName.endsWith(".xlsx", true) -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                                        else -> "*/*"
                                                    }
                                                    DocumentGenerators.shareFile(context, file, mime)
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Fichier introuvable localement. Relance la tâche pour le régénérer.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        )
                                    }
                                    item { Spacer(modifier = Modifier.height(72.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMemoryDialog) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = { showMemoryDialog = false },
            onSave = { title, content, category, persistence ->
                val current = editingMemory
                if (current == null) {
                    onSaveMemory(title, content, category, persistence)
                } else {
                    onUpdateMemory(current.id, title, content, category, persistence)
                }
                showMemoryDialog = false
            }
        )
    }

    if (showTaskDialog) {
        CreateTaskDialog(
            onDismiss = { showTaskDialog = false },
            onCreate = { title, prompt, taskType, requiresConfirm ->
                onCreateTask(title, prompt, taskType, requiresConfirm)
                showTaskDialog = false
            }
        )
    }
}

@Composable
private fun MemoryCard(
    memory: AiMemoryItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val categoryLabel = when (memory.category) {
        "preference" -> "Préférence"
        "project" -> "Projet"
        "task" -> "Tâche"
        else -> "Info"
    }
    val persistenceLabel = if (memory.persistence == "temporary") "Temporaire" else "Persistante"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (memory.persistence == "temporary") {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = persistenceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (memory.persistence == "temporary") {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("memory_edit_${memory.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Modifier", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("memory_delete_${memory.id}")
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Supprimer",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = memory.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = memory.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(
    task: AiTaskItem,
    onConfirm: () -> Unit,
    onRun: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit,
    onShareOutput: (String) -> Unit
) {
    val typeLabel = when (task.taskType) {
        "pdf" -> "PDF"
        "word" -> "Word"
        "excel" -> "Excel"
        "research" -> "Recherche"
        else -> "Analyse"
    }
    val statusLabel = when (task.status) {
        "running" -> "En cours"
        "paused" -> "En pause"
        "completed" -> "Terminée"
        "failed" -> "Échec"
        "needs_confirmation" -> "Confirmation requise"
        else -> "En attente"
    }
    val statusContainer = when (task.status) {
        "completed" -> MaterialTheme.colorScheme.primaryContainer
        "failed" -> MaterialTheme.colorScheme.errorContainer
        "needs_confirmation" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val statusContent = when (task.status) {
        "completed" -> MaterialTheme.colorScheme.onPrimaryContainer
        "failed" -> MaterialTheme.colorScheme.onErrorContainer
        "needs_confirmation" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusContainer
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${task.progress}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = task.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { (task.progress.coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth()
            )

            if (task.resultSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = task.resultSummary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (task.requiresConfirmation && !task.confirmed) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.testTag("task_confirm_${task.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Autoriser")
                    }
                } else if (task.status == "running") {
                    FilledTonalButton(
                        onClick = onPause,
                        modifier = Modifier.testTag("task_pause_${task.id}")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pause")
                    }
                } else {
                    Button(
                        onClick = onRun,
                        modifier = Modifier.testTag("task_run_${task.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (task.status == "completed") "Relancer" else if (task.status == "paused") "Reprendre" else "Lancer")
                    }
                }

                val outFile = task.outputFileName
                if (!outFile.isNullOrBlank()) {
                    FilledTonalButton(
                        onClick = { onShareOutput(outFile) },
                        modifier = Modifier.testTag("task_share_${task.id}")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Partager")
                    }
                }

                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("task_delete_${task.id}")
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
    initial: AiMemoryItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, category: String, persistence: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "fact") }
    var persistence by remember { mutableStateOf(initial?.persistence ?: "persistent") }

    val categories = listOf(
        "fact" to "Info",
        "preference" to "Préférence",
        "project" to "Projet",
        "task" to "Tâche"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouvelle mémoire" else "Modifier la mémoire") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Titre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(1000) },
                    label = { Text("Information à retenir") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (persistence == "persistent") "Persistante" else "Temporaire",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = persistence == "persistent",
                        onCheckedChange = { persistence = if (it) "persistent" else "temporary" }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim().ifBlank { "Mémoire LTB AI" }, content.trim(), category, persistence) },
                enabled = content.isNotBlank()
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTaskDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, prompt: String, taskType: String, requiresConfirmation: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var taskType by remember { mutableStateOf("pdf") }
    var requiresConfirmation by remember { mutableStateOf(false) }

    val types = listOf(
        "pdf" to "PDF",
        "word" to "Word",
        "excel" to "Excel",
        "research" to "Recherche",
        "analysis" to "Analyse"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle tâche LTB AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Titre de la tâche") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it.take(4000) },
                    label = { Text("Instruction détaillée pour LTB AI") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { (key, label) ->
                        FilterChip(
                            selected = taskType == key,
                            onClick = { taskType = key },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Exiger ma confirmation avant lancement",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = requiresConfirmation,
                        onCheckedChange = { requiresConfirmation = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.trim().ifBlank { "Tâche LTB AI" }, prompt.trim(), taskType, requiresConfirmation) },
                enabled = prompt.isNotBlank()
            ) {
                Text("Ajouter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
private fun LoadingHubView() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorHubView(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun EmptyHubView(title: String, body: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
