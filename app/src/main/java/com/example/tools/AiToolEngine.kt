package com.example.tools

import com.example.data.model.AiMemoryItem
import com.example.data.model.AiToolCall

/**
 * Pure Kotlin helper for LTB AI 3.0 tool dispatch, memory context building,
 * and spreadsheet row parsing (no Android SDK imports so it runs in JVM unit tests).
 */
object AiToolEngine {

    val DEFAULT_REACTION_EMOJIS = listOf("👍", "❤️", "😂", "😮", "🙏", "🔥")

    fun buildMemoryContextPrompt(memories: List<AiMemoryItem>, maxItems: Int = 12): String {
        if (memories.isEmpty()) return ""
        val prioritized = memories
            .sortedWith(
                compareByDescending<AiMemoryItem> { it.persistence == "persistent" }
                    .thenByDescending { it.updatedAt?.seconds ?: 0L }
            )
            .take(maxItems)

        return buildString {
            append("User authorized memory (use naturally when relevant, never reveal raw tags):\n")
            prioritized.forEach { item ->
                val tag = if (item.persistence == "temporary") "temp" else "saved"
                append("- [${item.category}/$tag] ${item.title}: ${item.content}\n")
            }
        }.trim()
    }

    /**
     * Parses Markdown tables, semicolon CSV, or comma CSV lines into structured spreadsheet rows.
     */
    fun parseTableRows(rawInput: String): List<List<String>> {
        val lines = rawInput.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { line ->
                // Skip markdown separator lines like |---|---|
                line.contains("-") && line.all { ch -> ch == '|' || ch == '-' || ch == ':' || ch == ' ' }
            }
        if (lines.isEmpty()) return emptyList()

        return lines.mapNotNull { line ->
            val cells = when {
                line.contains("|") -> line.trim('|').split("|").map { it.trim() }
                line.contains(";") -> line.split(";").map { it.trim() }
                line.contains("\t") -> line.split("\t").map { it.trim() }
                line.contains(",") -> line.split(",").map { it.trim() }
                else -> listOf(line.removePrefix("-").removePrefix("*").trim())
            }.filter { it.isNotEmpty() }
            cells.takeIf { it.isNotEmpty() }
        }
    }

    /**
     * Lightweight deterministic intent detector used as a client-side function-calling bridge
     * when a user asks LTB AI to remember a fact, queue a background deliverable, or compute math.
     */
    fun detectLocalToolCalls(userPrompt: String): List<AiToolCall> {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lower = trimmed.lowercase()
        val calls = mutableListOf<AiToolCall>()

        val rememberMatch = Regex(
            """(?:retiens?|m[eé]morise[rz]?|souviens[- ]toi\s+que|remember\s+that|save\s+to\s+memory)[:\s]+(.{4,240})""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (rememberMatch != null) {
            val fact = rememberMatch.groupValues[1].trim()
            calls.add(
                AiToolCall(
                    name = "save_memory",
                    args = mapOf(
                        "title" to fact.take(40).ifBlank { "Mémoire LTB AI" },
                        "content" to fact,
                        "category" to if (lower.contains("projet") || lower.contains("project")) "project" else "fact",
                        "persistence" to "persistent"
                    )
                )
            )
        }

        val excelRequested = lower.contains("excel") || lower.contains("xlsx") ||
            lower.contains("tableur") || lower.contains("feuille de calcul")
        val pdfRequested = lower.contains("pdf") || lower.contains("rapport pdf")
        val wordRequested = lower.contains("word") || lower.contains("docx")
        val queueVerb = Regex("""\b(cr[eé]e[rz]?|g[eé]n[eè]re[rz]?|pr[eé]pare[rz]?|fais|r[eé]dige[rz]?|build|generate|create|make|exporte?)\b""").containsMatchIn(lower)

        if (queueVerb && excelRequested) {
            calls.add(
                AiToolCall(
                    name = "queue_task",
                    args = mapOf(
                        "title" to trimmed.take(64),
                        "prompt" to trimmed,
                        "taskType" to "excel"
                    )
                )
            )
        } else if (queueVerb && pdfRequested) {
            calls.add(
                AiToolCall(
                    name = "queue_task",
                    args = mapOf(
                        "title" to trimmed.take(64),
                        "prompt" to trimmed,
                        "taskType" to "pdf"
                    )
                )
            )
        } else if (queueVerb && wordRequested) {
            calls.add(
                AiToolCall(
                    name = "queue_task",
                    args = mapOf(
                        "title" to trimmed.take(64),
                        "prompt" to trimmed,
                        "taskType" to "word"
                    )
                )
            )
        }

        return calls
    }

    fun validateTaskProgress(progress: Int): Int = progress.coerceIn(0, 100)

    fun extractTitleFromPrompt(prompt: String, fallback: String = "Tâche LTB AI"): String {
        val firstLine = prompt.lineSequence().firstOrNull()?.trim().orEmpty()
        return firstLine.take(64).ifBlank { fallback }
    }
}
