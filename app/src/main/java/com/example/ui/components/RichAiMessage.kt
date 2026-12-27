package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

sealed interface AiMessageBlock {
    data class Heading(val level: Int, val text: String) : AiMessageBlock
    data class Paragraph(val text: String) : AiMessageBlock
    data class BulletItem(val text: String, val indentLevel: Int = 0) : AiMessageBlock
    data class NumberedItem(val number: String, val text: String) : AiMessageBlock
    data class Quote(val text: String) : AiMessageBlock
    data class FormulaBlock(val formula: String) : AiMessageBlock
    data class CodeBlock(val language: String, val code: String, val isStreaming: Boolean = false) : AiMessageBlock
    data class DiagramBlock(val spec: AiDiagramSpec) : AiMessageBlock
    data object DiagramLoading : AiMessageBlock
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : AiMessageBlock
    data object Divider : AiMessageBlock
}

private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
private val BULLET_REGEX = Regex("^(\\s*)[-*•+]\\s+(.+)$")
private val NUMBERED_REGEX = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
private val DIVIDER_REGEX = Regex("^\\s*(?:---+|\u2014+|\\*\\*\\*+|___+|===+|~~~+|[$]{3,}|€{3,})\\s*$")
private val TABLE_SEP_REGEX = Regex("^\\s*\\|?(?:\\s*:?-{2,}:?\\s*\\|)+\\s*:?-{2,}:?\\s*\\|?\\s*$")

private val INLINE_TOKEN_REGEX = Regex(
    """(`[^`\n]+`)|(\*\*\*[^*\n]+?\*\*\*)|(~~[^~\n]+?~~)|(\*\*[^*\n]+?\*\*)|(__[^_\n]+__)|(\[[^\]\n]+\]\(https?://[^\s)]+\))|((?<!\*)\*(?!\s)[^*\n]+?(?<!\s)\*(?!\*))|((?<![A-Za-z0-9_])_[^_\n]+_(?![A-Za-z0-9_]))"""
)

fun parseAiMessageBlocks(raw: String, isStreaming: Boolean = false): List<AiMessageBlock> {
    if (raw.isBlank()) return emptyList()
    val prepared = AiTextNormalizer.prepareRawMessage(raw, isStreaming)
    val lines = prepared.split("\n")
    val blocks = mutableListOf<AiMessageBlock>()
    val paragraphLines = mutableListOf<String>()
    var i = 0

    fun flushParagraph() {
        if (paragraphLines.isNotEmpty()) {
            val rawJoined = paragraphLines.joinToString("\n").trim()
            val cleaned = AiTextNormalizer.normalizeProse(rawJoined).trim()
            if (cleaned.isNotEmpty()) {
                cleaned.split(Regex("\\n{2,}")).forEach { part ->
                    val piece = part.trim()
                    if (piece.isNotEmpty()) {
                        if (DIVIDER_REGEX.matches(piece)) {
                            blocks.add(AiMessageBlock.Divider)
                        } else {
                            blocks.add(AiMessageBlock.Paragraph(piece))
                        }
                    }
                }
            }
            paragraphLines.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // 1. Fenced code or diagram block
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val fenceLang = trimmed.removePrefix("```").trim().lowercase()
            val codeBuf = StringBuilder()
            var closed = false
            i++
            while (i < lines.size) {
                if (lines[i].trim().startsWith("```")) {
                    closed = true
                    i++
                    break
                }
                if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                codeBuf.append(lines[i])
                i++
            }
            val body = codeBuf.toString().trimEnd()
            val isDiagramFence = fenceLang == "diagram" || fenceLang == "schema" || fenceLang == "chart"
            if (isDiagramFence) {
                if (!closed && isStreaming) {
                    blocks.add(AiMessageBlock.DiagramLoading)
                } else {
                    val parsed = parseAiDiagramJson(body)
                    if (parsed != null) {
                        blocks.add(AiMessageBlock.DiagramBlock(parsed))
                    } else if (body.isNotBlank() && !isStreaming) {
                        blocks.add(AiMessageBlock.CodeBlock(fenceLang, body, isStreaming = false))
                    }
                }
            } else {
                blocks.add(AiMessageBlock.CodeBlock(fenceLang, body, isStreaming = !closed && isStreaming))
            }
            continue
        }

        // 1b. Standalone display math formula block ($$...$$ or \[...\])
        if ((trimmed.startsWith("$$") && (trimmed.length == 2 || !trimmed.endsWith("$$") || trimmed.count { it == '$' } >= 4)) ||
            trimmed.startsWith("\\[")
        ) {
            val isBracket = trimmed.startsWith("\\[")
            val closeToken = if (isBracket) "\\]" else "$$"
            val singleLineMatch = (isBracket && trimmed.endsWith("\\]") && trimmed.length > 4) ||
                (!isBracket && trimmed.length > 4 && trimmed.endsWith("$$"))
            if (singleLineMatch) {
                flushParagraph()
                val inner = trimmed
                    .removePrefix(if (isBracket) "\\[" else "$$")
                    .removeSuffix(closeToken)
                    .trim()
                val rendered = AiTextNormalizer.convertLatexToUnicode(inner)
                if (rendered.isNotBlank()) {
                    blocks.add(AiMessageBlock.FormulaBlock(rendered))
                }
                i++
                continue
            } else if (trimmed == closeToken || trimmed == "\\[") {
                flushParagraph()
                val mathBuf = StringBuilder()
                i++
                while (i < lines.size) {
                    val cur = lines[i].trim()
                    if (cur.endsWith(closeToken)) {
                        val beforeClose = cur.removeSuffix(closeToken).trim()
                        if (beforeClose.isNotEmpty()) {
                            if (mathBuf.isNotEmpty()) mathBuf.append('\n')
                            mathBuf.append(beforeClose)
                        }
                        i++
                        break
                    }
                    if (mathBuf.isNotEmpty()) mathBuf.append('\n')
                    mathBuf.append(cur)
                    i++
                }
                val rendered = AiTextNormalizer.convertLatexToUnicode(mathBuf.toString())
                if (rendered.isNotBlank()) {
                    blocks.add(AiMessageBlock.FormulaBlock(rendered))
                }
                continue
            }
        }

        // 2. Blank line
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // 3. Horizontal divider
        if (DIVIDER_REGEX.matches(trimmed)) {
            flushParagraph()
            blocks.add(AiMessageBlock.Divider)
            i++
            continue
        }

        // 4. Markdown table
        if (line.contains("|") && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1])) {
            flushParagraph()
            val headers = splitTableRow(line).map { AiTextNormalizer.normalizeProse(it) }
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].contains("|") && lines[i].trim().isNotEmpty()) {
                rows.add(splitTableRow(lines[i]).map { AiTextNormalizer.normalizeProse(it) })
                i++
            }
            if (headers.isNotEmpty()) {
                blocks.add(AiMessageBlock.TableBlock(headers, rows))
            }
            continue
        }

        // 5. Heading (# .. ######)
        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            val level = headingMatch.groupValues[1].length
            val text = AiTextNormalizer.normalizeProse(headingMatch.groupValues[2].trim().trimEnd('#').trim())
            if (text.isNotEmpty()) {
                blocks.add(AiMessageBlock.Heading(level, text))
            }
            i++
            continue
        }

        // 6. Blockquote (> ...)
        if (trimmed.startsWith(">")) {
            flushParagraph()
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines.add(lines[i].trim().removePrefix(">").trim())
                i++
            }
            val quoteText = AiTextNormalizer.normalizeProse(quoteLines.joinToString("\n").trim())
            if (quoteText.isNotEmpty()) {
                blocks.add(AiMessageBlock.Quote(quoteText))
            }
            continue
        }

        // 7. Bullet item (-, *, •, +)
        val bulletMatch = BULLET_REGEX.matchEntire(line)
        if (bulletMatch != null) {
            flushParagraph()
            val spaces = bulletMatch.groupValues[1].length
            val indent = (spaces / 2).coerceIn(0, 2)
            val cleaned = AiTextNormalizer.normalizeProse(bulletMatch.groupValues[2].trim())
            if (cleaned.isNotEmpty()) {
                blocks.add(AiMessageBlock.BulletItem(cleaned, indent))
            }
            i++
            continue
        }

        // 8. Numbered list (1. / 1))
        val numMatch = NUMBERED_REGEX.matchEntire(line)
        if (numMatch != null) {
            flushParagraph()
            val cleaned = AiTextNormalizer.normalizeProse(numMatch.groupValues[2].trim())
            if (cleaned.isNotEmpty()) {
                blocks.add(AiMessageBlock.NumberedItem(numMatch.groupValues[1], cleaned))
            }
            i++
            continue
        }

        paragraphLines.add(trimmed)
        i++
    }
    flushParagraph()
    return blocks
}

private fun splitTableRow(line: String): List<String> {
    var s = line.trim()
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|")) s = s.substring(0, s.length - 1)
    return s.split("|").map { it.trim() }
}

/**
 * Strips raw markdown markers so clipboard copies look clean and professional.
 */
fun cleanMarkdownForCopy(raw: String): String {
    val blocks = parseAiMessageBlocks(raw, isStreaming = false)
    if (blocks.isEmpty()) return raw.trim()
    return buildString {
        blocks.forEachIndexed { idx, block ->
            if (idx > 0) append("\n")
            when (block) {
                is AiMessageBlock.Heading -> append("\n").append(stripInlineMarkers(block.text))
                is AiMessageBlock.Paragraph -> append(stripInlineMarkers(block.text))
                is AiMessageBlock.BulletItem -> append("  ".repeat(block.indentLevel)).append("• ").append(stripInlineMarkers(block.text))
                is AiMessageBlock.NumberedItem -> append(block.number).append(". ").append(stripInlineMarkers(block.text))
                is AiMessageBlock.Quote -> append("“").append(stripInlineMarkers(block.text)).append("”")
                is AiMessageBlock.FormulaBlock -> append(block.formula)
                is AiMessageBlock.CodeBlock -> append(block.code)
                is AiMessageBlock.DiagramBlock -> {
                    if (block.spec.title.isNotBlank()) append(block.spec.title).append("\n")
                    block.spec.nodes.forEachIndexed { nIdx, node ->
                        append("${nIdx + 1}. ${node.label}")
                        if (node.value != null) append(" : ${node.value} ${block.spec.unit}".trim())
                        if (node.detail.isNotBlank()) append(" — ${node.detail}")
                        if (nIdx < block.spec.nodes.lastIndex) append("\n")
                    }
                }
                is AiMessageBlock.DiagramLoading -> Unit
                is AiMessageBlock.TableBlock -> {
                    append(block.headers.joinToString(" | ") { stripInlineMarkers(it) })
                    block.rows.forEach { row ->
                        append("\n").append(row.joinToString(" | ") { stripInlineMarkers(it) })
                    }
                }
                AiMessageBlock.Divider -> append("──────────")
            }
        }
    }.trim()
}

private fun stripInlineMarkers(text: String): String {
    val normalized = AiTextNormalizer.normalizeProse(text)
    return INLINE_TOKEN_REGEX.replace(normalized) { m ->
        val token = m.value
        when {
            token.startsWith("`") && token.endsWith("`") -> token.substring(1, token.length - 1)
            token.startsWith("***") && token.endsWith("***") && token.length >= 6 -> token.substring(3, token.length - 3)
            token.startsWith("~~") && token.endsWith("~~") && token.length >= 4 -> token.substring(2, token.length - 2)
            token.startsWith("**") && token.endsWith("**") -> token.substring(2, token.length - 2)
            token.startsWith("__") && token.endsWith("__") -> token.substring(2, token.length - 2)
            token.startsWith("[") -> token.substringAfter("[").substringBefore("]")
            (token.startsWith("*") && token.endsWith("*")) || (token.startsWith("_") && token.endsWith("_")) ->
                token.substring(1, token.length - 1)
            else -> token
        }
    }
        .replace("***", "")
        .replace("**", "")
        .replace("__", "")
        .replace("~~", "")
        .replace("`", "")
        .replace(Regex("(?<!\\s)\\*+|\\*+(?!\\s)"), "")
        .replace(Regex("^#+\\s*"), "")
}

fun formatInlineMarkdown(
    text: String,
    primaryColor: Color,
    codeBgColor: Color,
    codeFgColor: Color
): AnnotatedString {
    val safeText = AiTextNormalizer.normalizeProse(text)
    return buildAnnotatedString {
        appendInlineMarkdown(safeText, primaryColor, codeBgColor, codeFgColor)
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    primaryColor: Color,
    codeBgColor: Color,
    codeFgColor: Color
) {
    var cursor = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(sanitizeStrayMarkers(text.substring(cursor, match.range.first)))
        }
        val token = match.value
        when {
            token.startsWith("`") && token.endsWith("`") && token.length >= 2 -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = codeBgColor,
                        color = codeFgColor
                    )
                )
                append(" ${token.substring(1, token.length - 1)} ")
                pop()
            }
            token.startsWith("***") && token.endsWith("***") && token.length >= 6 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                appendInlineMarkdown(token.substring(3, token.length - 3), primaryColor, codeBgColor, codeFgColor)
                pop()
            }
            token.startsWith("~~") && token.endsWith("~~") && token.length >= 4 -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                appendInlineMarkdown(token.substring(2, token.length - 2), primaryColor, codeBgColor, codeFgColor)
                pop()
            }
            (token.startsWith("**") && token.endsWith("**") && token.length >= 4) ||
                (token.startsWith("__") && token.endsWith("__") && token.length >= 4) -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendInlineMarkdown(token.substring(2, token.length - 2), primaryColor, codeBgColor, codeFgColor)
                pop()
            }
            token.startsWith("[") && token.contains("](") && token.endsWith(")") -> {
                val label = token.substringAfter("[").substringBefore("](")
                pushStyle(SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline))
                append(sanitizeStrayMarkers(label))
                pop()
            }
            (token.startsWith("*") && token.endsWith("*") && token.length >= 2) ||
                (token.startsWith("_") && token.endsWith("_") && token.length >= 2) -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInlineMarkdown(token.substring(1, token.length - 1), primaryColor, codeBgColor, codeFgColor)
                pop()
            }
            else -> append(sanitizeStrayMarkers(token))
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(sanitizeStrayMarkers(text.substring(cursor)))
    }
}

private fun sanitizeStrayMarkers(segment: String): String {
    // Clean unmatched streaming bold/italic/tilde/backtick markers while preserving math like "m * a"
    return segment
        .replace("***", "")
        .replace("**", "")
        .replace("__", "")
        .replace("~~", "")
        .replace("`", "")
        .replace(Regex("(?<!\\s)\\*(?!\\s)"), "")
}

@Composable
fun RichAiMessageContent(
    text: String,
    isStreaming: Boolean = false,
    copiedLabel: String = "Copié",
    modifier: Modifier = Modifier
) {
    val blocks = remember(text, isStreaming) { parseAiMessageBlocks(text, isStreaming) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val codeFg = MaterialTheme.colorScheme.onSurfaceVariant
    val context = LocalContext.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is AiMessageBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium
                        2 -> MaterialTheme.typography.titleSmall
                        else -> MaterialTheme.typography.bodyLarge
                    }
                    Text(
                        text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeFg),
                        style = style,
                        fontWeight = FontWeight.Bold,
                        color = if (block.level <= 2) primaryColor else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is AiMessageBlock.Paragraph -> {
                    Text(
                        text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeFg),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )
                }

                is AiMessageBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 12).dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(if (block.indentLevel == 0) 6.dp else 5.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeFg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 21.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is AiMessageBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor,
                            modifier = Modifier.widthIn(min = 18.dp)
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeFg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 21.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is AiMessageBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(primaryColor)
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeFg),
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                is AiMessageBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                    .padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Code,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = primaryColor
                                    )
                                    Text(
                                        text = block.language.ifBlank { "code" }.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        copyTextToClipboard(context, block.code)
                                        Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = copiedLabel,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            )
                        }
                    }
                }

                is AiMessageBlock.DiagramBlock -> {
                    AiDiagramCard(spec = block.spec)
                }

                is AiMessageBlock.DiagramLoading -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Icon(Icons.Filled.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp), tint = primaryColor)
                            Text(
                                text = "Création du schéma...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is AiMessageBlock.TableBlock -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Row(
                                modifier = Modifier
                                    .background(primaryColor.copy(alpha = 0.12f))
                                    .padding(vertical = 8.dp)
                            ) {
                                block.headers.forEach { header ->
                                    Text(
                                        text = formatInlineMarkdown(header, primaryColor, codeBg, codeFg),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .widthIn(min = 84.dp, max = 180.dp)
                                            .padding(horizontal = 10.dp)
                                    )
                                }
                            }
                            block.rows.forEachIndexed { rIdx, row ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier
                                        .background(
                                            if (rIdx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            else Color.Transparent
                                        )
                                        .padding(vertical = 7.dp)
                                ) {
                                    block.headers.indices.forEach { cIdx ->
                                        val cell = row.getOrNull(cIdx).orEmpty()
                                        Text(
                                            text = formatInlineMarkdown(cell, primaryColor, codeBg, codeFg),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .widthIn(min = 84.dp, max = 180.dp)
                                                .padding(horizontal = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is AiMessageBlock.FormulaBlock -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = primaryColor.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, primaryColor.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = block.formula,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                AiMessageBlock.Divider -> {
                    Spacer(modifier = Modifier.height(2.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}
