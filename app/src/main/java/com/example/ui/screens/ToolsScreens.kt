package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.data.model.AiStreamState
import com.example.tools.DocumentGenerators
import com.example.tools.ParsedDocumentResult
import com.example.tools.SmartCalculatorEngine
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tool_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
        },
        content = content
    )
}

@Composable
fun CalculatorToolScreen(
    aiState: AiStreamState,
    onExplainWithAi: (String, AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    var expression by remember { mutableStateOf("") }
    var evaluatedResult by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val history = remember { mutableStateListOf<String>() }

    val buttons = listOf(
        listOf("sin(", "cos(", "tan(", "sqrt("),
        listOf("log(", "ln(", "(", ")"),
        listOf("7", "8", "9", "/"),
        listOf("4", "5", "6", "*"),
        listOf("1", "2", "3", "-"),
        listOf("0", ".", "^", "+"),
        listOf("pi", "C", "⌫", "=")
    )

    ToolScaffold(title = strings.toolCalculator, onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = expression,
                        onValueChange = { expression = it },
                        placeholder = { Text("2*(3+4)^2 or sin(45)") },
                        textStyle = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_expression_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (errorText != null) {
                        Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error)
                    } else if (evaluatedResult.isNotEmpty()) {
                        Text(
                            text = "= $evaluatedResult",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                buttons.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { key ->
                            FilledTonalButton(
                                onClick = {
                                    errorText = null
                                    when (key) {
                                        "C" -> {
                                            expression = ""
                                            evaluatedResult = ""
                                        }
                                        "⌫" -> {
                                            if (expression.isNotEmpty()) expression = expression.dropLast(1)
                                        }
                                        "=" -> {
                                            SmartCalculatorEngine.evaluate(expression).fold(
                                                onSuccess = { v ->
                                                    val formatted = SmartCalculatorEngine.formatResult(v)
                                                    evaluatedResult = formatted
                                                    history.add(0, "$expression = $formatted")
                                                },
                                                onFailure = { err ->
                                                    errorText = err.localizedMessage ?: "Error"
                                                }
                                            )
                                        }
                                        else -> expression += key
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(key, maxLines = 1)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (expression.isNotBlank()) {
                        onExplainWithAi(
                            "Résous et explique étape par étape l'expression mathématique suivante : $expression (résultat calculé: $evaluatedResult)",
                            language
                        )
                    }
                },
                enabled = expression.isNotBlank() && aiState !is AiStreamState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_explain_ai_btn")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.explainWithAi)
            }

            AiToolOutputCard(aiState)

            if (history.isNotEmpty()) {
                Text("Historique", style = MaterialTheme.typography.titleSmall)
                history.take(5).forEach { item ->
                    Text(item, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun WordGeneratorToolScreen(
    aiState: AiStreamState,
    onGenerateWithAi: (String, AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current

    var docTitle by remember { mutableStateOf("") }
    var docBody by remember { mutableStateOf("") }
    var generatedFile by remember { mutableStateOf<File?>(null) }

    val saveDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri: Uri? ->
        val file = generatedFile
        if (uri != null && file != null) {
            DocumentGenerators.writeFileToUri(context, file, uri)
            Toast.makeText(context, file.name, Toast.LENGTH_SHORT).show()
        }
    }

    if (aiState is AiStreamState.Success && docBody.isBlank()) {
        docBody = aiState.text
    }

    ToolScaffold(title = strings.toolWordGen, onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = docTitle,
                onValueChange = { docTitle = it },
                label = { Text("Titre du document Word") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("word_title_input")
            )

            OutlinedButton(
                onClick = {
                    val topic = docTitle.ifBlank { "Exposé académique" }
                    onGenerateWithAi(
                        "Rédige un document structuré complet (avec titres précédés de # et paragraphes clairs) sur le sujet : $topic",
                        language
                    )
                },
                enabled = aiState !is AiStreamState.Loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.generateWithAi)
            }

            if (aiState is AiStreamState.Success) {
                FilledTonalButton(
                    onClick = { docBody = aiState.text },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Utiliser le texte généré par LTB AI")
                }
            }

            AiToolOutputCard(aiState)

            OutlinedTextField(
                value = docBody,
                onValueChange = { docBody = it },
                label = { Text("Contenu (.docx)") },
                minLines = 7,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("word_body_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val file = DocumentGenerators.generateDocxFile(
                            context = context,
                            title = docTitle.ifBlank { "Document_LTB" },
                            body = docBody.ifBlank { "Document généré par LTB AI." }
                        )
                        generatedFile = file
                        saveDocxLauncher.launch(file.name)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("word_save_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportDocument)
                }

                FilledTonalButton(
                    onClick = {
                        val file = DocumentGenerators.generateDocxFile(
                            context = context,
                            title = docTitle.ifBlank { "Document_LTB" },
                            body = docBody.ifBlank { "Document généré par LTB AI." }
                        )
                        generatedFile = file
                        DocumentGenerators.shareFile(
                            context,
                            file,
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.shareDocument)
                }
            }
        }
    }
}

@Composable
fun PdfGeneratorToolScreen(
    aiState: AiStreamState,
    onGenerateWithAi: (String, AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current

    var pdfTitle by remember { mutableStateOf("") }
    var pdfBody by remember { mutableStateOf("") }
    var generatedFile by remember { mutableStateOf<File?>(null) }
    var generatedPages by remember { mutableStateOf(0) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val file = generatedFile
        if (uri != null && file != null) {
            DocumentGenerators.writeFileToUri(context, file, uri)
            Toast.makeText(context, file.name, Toast.LENGTH_SHORT).show()
        }
    }

    ToolScaffold(title = strings.toolPdfGen, onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = pdfTitle,
                onValueChange = { pdfTitle = it },
                label = { Text("Titre du rapport PDF") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_title_input")
            )

            OutlinedButton(
                onClick = {
                    val topic = pdfTitle.ifBlank { "Fiche de révision" }
                    onGenerateWithAi(
                        "Génère une fiche PDF claire et bien structurée (titres avec #) sur : $topic",
                        language
                    )
                },
                enabled = aiState !is AiStreamState.Loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.generateWithAi)
            }

            if (aiState is AiStreamState.Success) {
                FilledTonalButton(
                    onClick = { pdfBody = aiState.text },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Insérer le texte généré par LTB AI")
                }
            }

            AiToolOutputCard(aiState)

            OutlinedTextField(
                value = pdfBody,
                onValueChange = { pdfBody = it },
                label = { Text("Contenu PDF") },
                minLines = 7,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_body_input")
            )

            if (generatedPages > 0) {
                Text(
                    text = "PDF prêt : $generatedPages page(s)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val (file, pages) = DocumentGenerators.generatePdfFile(
                            context = context,
                            title = pdfTitle.ifBlank { "LTB_Report" },
                            body = pdfBody.ifBlank { "Document PDF généré avec LTB AI." }
                        )
                        generatedFile = file
                        generatedPages = pages
                        savePdfLauncher.launch(file.name)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pdf_save_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportDocument)
                }

                FilledTonalButton(
                    onClick = {
                        val (file, pages) = DocumentGenerators.generatePdfFile(
                            context = context,
                            title = pdfTitle.ifBlank { "LTB_Report" },
                            body = pdfBody.ifBlank { "Document PDF généré avec LTB AI." }
                        )
                        generatedFile = file
                        generatedPages = pages
                        DocumentGenerators.shareFile(context, file, "application/pdf")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.shareDocument)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentReaderToolScreen(
    aiState: AiStreamState,
    onAnalyzeWithAi: (String, AppLanguage, android.graphics.Bitmap?) -> Unit,
    onBack: () -> Unit,
    onAnalyzeMediaWithAi: ((String, AppLanguage, android.graphics.Bitmap?, String?, String?) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val isFrench = language == AppLanguage.FR

    var attachedPhoto by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var attachedPhotoName by remember { mutableStateOf<String?>(null) }
    var inspectedAudio by remember { mutableStateOf<com.example.tools.InspectedAudioResult?>(null) }
    var parsedDoc by remember { mutableStateOf<ParsedDocumentResult?>(null) }
    var customQuestion by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = DocumentGenerators.decodeUriToBitmap(context, uri)
            if (bmp != null) {
                attachedPhoto = bmp
                attachedPhotoName = "photo_${System.currentTimeMillis() % 10000}.jpg"
            } else {
                Toast.makeText(
                    context,
                    if (isFrench) "Impossible de lire cette photo." else "Could not read photo.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val result = com.example.tools.EnvironmentMediaHelper.inspectAudioUri(context, uri)
            if (result != null) {
                inspectedAudio = result
            } else {
                Toast.makeText(
                    context,
                    if (isFrench) "Impossible d'analyser ce fichier audio." else "Could not read audio file.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            parsedDoc = DocumentGenerators.parseDocumentUri(context, uri)
        }
    }

    val hasAnyItem = attachedPhoto != null || inspectedAudio != null || parsedDoc != null
    val activeBitmap = attachedPhoto ?: parsedDoc?.firstPagePreview

    fun buildEnvironmentContext(): String = buildString {
        if (attachedPhoto != null) {
            appendLine("[PHOTO JOINTE] : ${attachedPhotoName ?: "image.jpg"} (${attachedPhoto!!.width}x${attachedPhoto!!.height} px)")
        }
        inspectedAudio?.let { audio ->
            appendLine("[MUSIQUE / AUDIO JOINT] : ${audio.fileName}")
            if (audio.title.isNotBlank()) appendLine("- Titre : ${audio.title}")
            if (audio.artist.isNotBlank()) appendLine("- Artiste : ${audio.artist}")
            if (audio.album.isNotBlank()) appendLine("- Album : ${audio.album}")
            if (audio.durationMs > 0L) appendLine("- Durée : ${com.example.tools.EnvironmentMediaHelper.formatDuration(audio.durationMs)}")
            if (audio.bitrateBps > 0L) appendLine("- Débit : ${audio.bitrateBps / 1000L} kbps")
            appendLine("- Taille : ${com.example.tools.EnvironmentMediaHelper.formatSize(audio.sizeBytes)}")
            if (audio.tooLargeForInlineUpload) {
                appendLine("- Note : Fichier audio volumineux (>2.9 Mo), analyse basée sur ses métadonnées.")
            }
        }
        parsedDoc?.let { doc ->
            appendLine("[FICHIER JOINT] : ${doc.fileName} (${doc.pageCount} page(s), ${com.example.tools.EnvironmentMediaHelper.formatSize(doc.sizeBytes)})")
            appendLine(doc.extractedText.take(10000))
        }
    }

    fun triggerAnalysis(instruction: String) {
        val fullPrompt = "$instruction\n\n${buildEnvironmentContext()}".trim()
        val audio = inspectedAudio
        if (onAnalyzeMediaWithAi != null) {
            onAnalyzeMediaWithAi(fullPrompt, language, activeBitmap, audio?.audioBase64, audio?.mimeType)
        } else {
            onAnalyzeWithAi(fullPrompt, language, activeBitmap)
        }
    }

    ToolScaffold(
        title = if (isFrench) "Examinateur d'environnement" else strings.toolDocReader,
        onBack = onBack
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header banner
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isFrench) "Analyse autonome rapide" else "Fast Autonomous Examiner",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isFrench) {
                                "Ajoute des photos, des musiques ou des fichiers ci-dessous pour les examiner en un seul clic avec LTB IA."
                            } else {
                                "Add photos, music/audio, or documents below to inspect them autonomously with LTB AI."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // 3 dedicated media slots: Photos, Music, Files
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExaminerSlotCard(
                        title = if (isFrench) "Photo" else "Photo",
                        subtitle = if (attachedPhoto != null) "1 ajoutée" else if (isFrench) "Ajouter" else "Add",
                        icon = androidx.compose.material.icons.Icons.Filled.Image,
                        hasItem = attachedPhoto != null,
                        onClick = {
                            photoPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reader_pick_photo_btn")
                    )
                    ExaminerSlotCard(
                        title = if (isFrench) "Musique" else "Music",
                        subtitle = if (inspectedAudio != null) "1 ajoutée" else if (isFrench) "Ajouter" else "Add",
                        icon = androidx.compose.material.icons.Icons.Filled.GraphicEq,
                        hasItem = inspectedAudio != null,
                        onClick = {
                            audioPicker.launch(arrayOf("audio/*"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reader_pick_audio_btn")
                    )
                    ExaminerSlotCard(
                        title = if (isFrench) "Fichier" else "File",
                        subtitle = if (parsedDoc != null) "1 ajouté" else if (isFrench) "Ajouter" else "Add",
                        icon = Icons.Filled.FolderOpen,
                        hasItem = parsedDoc != null,
                        onClick = {
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/plain",
                                    "text/csv",
                                    "application/json",
                                    "text/markdown"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reader_pick_doc_btn")
                    )
                }
            }

            // Attached Photo preview
            attachedPhoto?.let { bmp ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = attachedPhotoName ?: "Photo",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    attachedPhoto = null
                                    attachedPhotoName = null
                                }) {
                                    Text(if (isFrench) "Retirer" else "Remove")
                                }
                            }
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = attachedPhotoName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Text(
                                text = "${bmp.width} × ${bmp.height} px",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Attached Audio/Music preview
            inspectedAudio?.let { audio ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = audio.title.ifBlank { audio.fileName },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    if (audio.artist.isNotBlank()) add(audio.artist)
                                    if (audio.durationMs > 0L) add(com.example.tools.EnvironmentMediaHelper.formatDuration(audio.durationMs))
                                    if (audio.bitrateBps > 0L) add("${audio.bitrateBps / 1000L} kbps")
                                    add(com.example.tools.EnvironmentMediaHelper.formatSize(audio.sizeBytes))
                                }.joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (audio.tooLargeForInlineUpload) {
                                    Text(
                                        text = if (isFrench) "Audio > 2.9 Mo : inspection des métadonnées" else "Audio > 2.9 MB: metadata inspection",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            TextButton(onClick = { inspectedAudio = null }) {
                                Text(if (isFrench) "Retirer" else "Remove")
                            }
                        }
                    }
                }
            }

            // Attached Document preview
            parsedDoc?.let { doc ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = doc.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { parsedDoc = null }) {
                                    Text(if (isFrench) "Retirer" else "Remove")
                                }
                            }
                            Text(
                                text = "${doc.pageCount} page(s) • ${com.example.tools.EnvironmentMediaHelper.formatSize(doc.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            doc.firstPagePreview?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = doc.fileName,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Text(
                                text = doc.extractedText.take(600),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Autonomous One-Tap Examine button & Quick Actions
            if (hasAnyItem) {
                item {
                    Button(
                        onClick = {
                            triggerAnalysis(
                                if (isFrench) {
                                    "Fais un examen autonome complet, clair et réaliste de tous les éléments ci-dessous (photo, audio/musique et/ou fichier) : 1) Diagnostic rapide de ce que tu vois/entends/lis, 2) Détails importants et anomalies éventuelles, 3) Résumé structuré et recommandations pratiques."
                                } else {
                                    "Run a fast, thorough autonomous examination of all attached items (photo, audio/music, and/or document): 1) Quick diagnostic, 2) Key details and notable observations, 3) Clear summary and next steps."
                                }
                            )
                        },
                        enabled = aiState !is AiStreamState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reader_auto_examine_btn")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isFrench) "Examiner tout automatiquement" else "Auto-examine everything")
                    }
                }

                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                triggerAnalysis("Résume clairement et professionnellement ces éléments :")
                            }
                        ) {
                            Text(strings.summarizeDoc)
                        }
                        FilledTonalButton(
                            onClick = {
                                triggerAnalysis("Extrais les points clés, formules, données ou paroles/thèmes essentiels :")
                            }
                        ) {
                            Text(strings.keyPointsDoc)
                        }
                        FilledTonalButton(
                            onClick = {
                                triggerAnalysis("Crée un quiz de révision de 5 questions avec corrigé détaillé basé sur ces éléments :")
                            }
                        ) {
                            Text(strings.quizFromDoc)
                        }
                        if (attachedPhoto != null) {
                            FilledTonalButton(
                                onClick = {
                                    triggerAnalysis("Décris précisément la photo, lis tout texte visible, identifie les objets/schémas ou exercices et explique comment les résoudre si pertinent :")
                                }
                            ) {
                                Text(if (isFrench) "Analyser photo" else "Inspect photo")
                            }
                        }
                        if (inspectedAudio != null) {
                            FilledTonalButton(
                                onClick = {
                                    triggerAnalysis("Examine ce fichier audio/musique : genre, ambiance, tempo estimé, instruments ou voix entendus, résumé du contenu audio et qualité technique :")
                                }
                            ) {
                                Text(if (isFrench) "Analyser musique" else "Inspect audio")
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customQuestion,
                            onValueChange = { customQuestion = it },
                            placeholder = {
                                Text(if (isFrench) "Pose une question précise..." else strings.aiAskPlaceholder)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reader_custom_question_input")
                        )
                        Button(
                            onClick = {
                                if (customQuestion.isNotBlank()) {
                                    triggerAnalysis("Question de l'utilisateur : $customQuestion")
                                }
                            },
                            enabled = customQuestion.isNotBlank() && aiState !is AiStreamState.Loading,
                            modifier = Modifier.testTag("reader_send_question_btn")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        }
                    }
                }
            }

            item {
                AiToolOutputCard(aiState)
            }
        }
    }
}

@Composable
private fun ExaminerSlotCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    hasItem: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (hasItem) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = androidx.compose.foundation.BorderStroke(
            width = if (hasItem) 1.5.dp else 1.dp,
            color = if (hasItem) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasItem) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (hasItem) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (hasItem) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ApkBuilderToolScreen(onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isFrench = language == AppLanguage.FR
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val apkInfo = remember(context) { DocumentGenerators.inspectInstalledApk(context) }
    val relayConfigured = com.example.BuildConfig.LTB_AI_RELAY_URL.isNotBlank()
    val abis = remember { android.os.Build.SUPPORTED_ABIS.joinToString(", ") }
    val isDebugBuild = com.example.BuildConfig.DEBUG

    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        val copy = DocumentGenerators.exportInstalledApkCopy(context)
        if (uri != null && copy != null) {
            DocumentGenerators.writeFileToUri(context, copy, uri)
            Toast.makeText(context, copy.name, Toast.LENGTH_SHORT).show()
        }
    }

    val gradleCommands = """
        # 1. APK Debug (test rapide)
        gradle :app:assembleDebug

        # 2. APK Release signé (partage / sideload)
        gradle :app:assembleRelease

        # 3. Android App Bundle (Play Store)
        gradle :app:bundleRelease

        # Sorties :
        # app/build/outputs/apk/release/app-release.apk
        # app/build/outputs/bundle/release/app-release.aab
    """.trimIndent()

    ToolScaffold(title = strings.toolApkBuilder, onBack = onBack) { padding ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFrench) "Environnement APK actif" else "Active APK Environment",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDebugBuild) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                Text(
                                    text = if (isDebugBuild) "DEBUG" else "RELEASE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text("Package : ${apkInfo.packageName}", style = MaterialTheme.typography.bodySmall)
                        Text("Version : ${apkInfo.versionName} (code ${apkInfo.versionCode})", style = MaterialTheme.typography.bodySmall)
                        Text("Android SDK : min ${apkInfo.minSdk} / target ${apkInfo.targetSdk}", style = MaterialTheme.typography.bodySmall)
                        Text("Architectures : $abis", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Taille APK : ${com.example.tools.EnvironmentMediaHelper.formatSize(apkInfo.apkSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = if (relayConfigured) {
                                "Relais IA Cloudflare : configuré (prêt)"
                            } else {
                                "Relais IA Cloudflare : non configuré"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (relayConfigured) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SHA-256 : ${apkInfo.sha256Signature.take(44)}…",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(apkInfo.sha256Signature))
                                    Toast.makeText(context, "SHA-256 copié", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copier SHA-256", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            saveApkLauncher.launch("LTB_Messenger_v${apkInfo.versionName}.apk")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apk_save_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportDocument)
                    }

                    FilledTonalButton(
                        onClick = {
                            val exported = DocumentGenerators.exportInstalledApkCopy(context)
                            if (exported != null) {
                                DocumentGenerators.shareFile(
                                    context,
                                    exported,
                                    "application/vnd.android.package-archive"
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apk_share_btn")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportInstalledApk)
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isFrench) "Compilation automatique GitHub Actions" else "GitHub Actions Cloud Build",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isFrench) {
                                "1. Pousse les fichiers du projet sur GitHub (branche main).\n" +
                                    "2. Ouvre l'onglet Actions → Build LTB Messenger APK.\n" +
                                    "3. Télécharge l'artefact LTB-Messenger-Release-APK directement sur ton téléphone.\n" +
                                    "4. Un résumé complet (taille, version, SHA-1 & SHA-256) s'affiche automatiquement."
                            } else {
                                "1. Push project files to GitHub (main branch).\n" +
                                    "2. Open Actions → Build LTB Messenger APK.\n" +
                                    "3. Download the LTB-Messenger-Release-APK artifact.\n" +
                                    "4. A full summary (size, version, SHA-1 & SHA-256) is generated automatically."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFrench) "Commandes Gradle locales" else "Local Gradle commands",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { clipboard.setText(AnnotatedString(gradleCommands)) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy")
                            }
                        }
                        Text(
                            text = gradleCommands,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiToolOutputCard(aiState: AiStreamState) {
    when (aiState) {
        is AiStreamState.Loading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("LTB IA analyse…", style = MaterialTheme.typography.bodySmall)
            }
        }
        is AiStreamState.Success -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val appStrings = com.example.core.LocalAppStrings.current
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
                    SelectionContainer {
                        com.example.ui.components.RichAiMessageContent(
                            text = aiState.text,
                            isStreaming = false,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = {
                                com.example.ui.components.copyTextToClipboard(
                                    ctx,
                                    com.example.ui.components.cleanMarkdownForCopy(aiState.text)
                                )
                                Toast.makeText(ctx, appStrings.copiedMessage, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("tool_ai_output_copy_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = appStrings.copyAction,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        is AiStreamState.Error -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = aiState.message,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        else -> Unit
    }
}
