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
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current

    var parsedDoc by remember { mutableStateOf<ParsedDocumentResult?>(null) }
    var customQuestion by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            parsedDoc = DocumentGenerators.parseDocumentUri(context, uri)
        }
    }

    ToolScaffold(title = strings.toolDocReader, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(
                    onClick = {
                        picker.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/plain",
                                "text/csv"
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_pick_doc_btn")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.pickDocumentButton)
                }
            }

            parsedDoc?.let { doc ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(doc.fileName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${doc.pageCount} page(s) • ${doc.sizeBytes / 1024} KB",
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
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Text(
                                text = doc.extractedText.take(1200),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                onAnalyzeWithAi(
                                    "Résume clairement ce document (${doc.fileName}) :\n${doc.extractedText}",
                                    language,
                                    doc.firstPagePreview
                                )
                            }
                        ) {
                            Text(strings.summarizeDoc)
                        }
                        FilledTonalButton(
                            onClick = {
                                onAnalyzeWithAi(
                                    "Extrais les points clés et formules essentielles de ce document (${doc.fileName}) :\n${doc.extractedText}",
                                    language,
                                    doc.firstPagePreview
                                )
                            }
                        ) {
                            Text(strings.keyPointsDoc)
                        }
                        FilledTonalButton(
                            onClick = {
                                onAnalyzeWithAi(
                                    "Crée un quiz d'examen de 5 questions avec corrigé basé sur ce document (${doc.fileName}) :\n${doc.extractedText}",
                                    language,
                                    doc.firstPagePreview
                                )
                            }
                        ) {
                            Text(strings.quizFromDoc)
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
                            placeholder = { Text(strings.aiAskPlaceholder) },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (customQuestion.isNotBlank()) {
                                    onAnalyzeWithAi(
                                        "Document (${doc.fileName}) :\n${doc.extractedText}\n\nQuestion: $customQuestion",
                                        language,
                                        doc.firstPagePreview
                                    )
                                }
                            },
                            enabled = customQuestion.isNotBlank()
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
fun ApkBuilderToolScreen(onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val apkInfo = remember(context) { DocumentGenerators.inspectInstalledApk(context) }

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
        # 1. Build Debug APK (signed with debug.keystore)
        gradle :app:assembleDebug

        # 2. Build Release APK / App Bundle (.aab)
        gradle :app:assembleRelease
        gradle :app:bundleRelease

        # Output location:
        # app/build/outputs/apk/debug/app-debug.apk
        # app/build/outputs/apk/release/app-release.apk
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "APK Build actif inspecté",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Package: ${apkInfo.packageName}", style = MaterialTheme.typography.bodySmall)
                        Text("Version: ${apkInfo.versionName} (${apkInfo.versionCode})", style = MaterialTheme.typography.bodySmall)
                        Text("SDK: min ${apkInfo.minSdk} / target ${apkInfo.targetSdk}", style = MaterialTheme.typography.bodySmall)
                        Text("Taille APK: ${apkInfo.apkSizeBytes / (1024 * 1024).coerceAtLeast(1)} MB (${apkInfo.apkSizeBytes / 1024} KB)", style = MaterialTheme.typography.bodySmall)
                        Text("SHA-256: ${apkInfo.sha256Signature.take(47)}…", style = MaterialTheme.typography.labelSmall)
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
                            Text("Processus réel de compilation Gradle", style = MaterialTheme.typography.titleSmall)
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
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("LTB AI...", style = MaterialTheme.typography.bodySmall)
            }
        }
        is AiStreamState.Success -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val appStrings = com.example.core.LocalAppStrings.current
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
                    SelectionContainer {
                        Text(
                            text = aiState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = {
                                com.example.ui.components.copyTextToClipboard(ctx, aiState.text)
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
