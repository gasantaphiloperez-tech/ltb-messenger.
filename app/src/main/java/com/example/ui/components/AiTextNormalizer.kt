package com.example.ui.components

import java.text.Normalizer

/**
 * Pure Kotlin text normalizer for LTB AI responses (no Android SDK imports so it runs in JVM tests).
 *
 * Goals:
 * - Normalize Unicode to NFC so French accents always render cleanly across Android fonts.
 * - Strip invisible control / BOM / replacement characters and internal reasoning tags (<think>...</think>).
 * - Convert LaTeX math ($...$, $$...$$, \(...\), \[...\], \frac, \times, \Omega, etc.) into readable Unicode.
 * - NEVER strip genuine currency values like "25 €", "10 $", "$50", or "12,50 €".
 * - Remove decorative symbol clutter ("$$$", "€€€", stray HTML tags like <br>, <b>, </b>).
 * - Preserve meaningful math symbols, emojis, and French accented characters.
 */
object AiTextNormalizer {

    private val THINK_BLOCK_CLOSED_REGEX = Regex("(?is)<think>.*?</think>")
    private val THINK_BLOCK_OPEN_REGEX = Regex("(?is)<think>.*$")
    private val HTML_COMMENT_REGEX = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val HTML_BR_REGEX = Regex("(?i)<br\\s*/?>")
    private val HTML_PARAGRAPH_END_REGEX = Regex("(?i)</(?:p|div|li|h[1-6]|tr)>")
    private val HTML_BOLD_REGEX = Regex("(?is)<(?:b|strong)>(.*?)</(?:b|strong)>")
    private val HTML_ITALIC_REGEX = Regex("(?is)<(?:i|em)>(.*?)</(?:i|em)>")
    private val HTML_CODE_REGEX = Regex("(?is)<code>(.*?)</code>")
    private val HTML_KNOWN_TAG_REGEX = Regex("(?i)</?(?:p|div|span|font|u|s|sub|sup|ul|ol|li|h[1-6]|table|thead|tbody|tr|th|td|section|article|header|footer|small|big|mark|pre|blockquote|hr)\\b[^>]*>")

    private val CONTROL_CHARS_REGEX = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F\\uFEFF\\u200B\\u200C\\u200D\\u2060\\uFFFD]")
    private val DECORATIVE_CURRENCY_RUN_REGEX = Regex("(?<![\\dA-Za-z])(?:[$]{2,}|€{2,})(?![\\dA-Za-z])")
    private val DECORATIVE_CURRENCY_LINE_REGEX = Regex("(?m)^\\s*(?:[\$€=~]{3,}|[\$€]\\s+[\$€](?:\\s+[\$€])*)\\s*$")

    private val LATEX_DISPLAY_DOLLAR_REGEX = Regex("\\$\\$([\\s\\S]+?)\\$\\$")
    private val LATEX_DISPLAY_BRACKET_REGEX = Regex("\\\\\\[([\\s\\S]+?)\\\\\\]")
    private val LATEX_INLINE_PAREN_REGEX = Regex("\\\\\\(([\\s\\S]+?)\\\\\\)")
    private val LATEX_INLINE_DOLLAR_REGEX = Regex("(?<![\\\\\\d$])\\$([^\\$\\n]{1,200}?)\\$(?![\\d$])")

    private val PLAIN_NUMBER_REGEX = Regex("^\\s*\\d+(?:[.,\\s]\\d+)*\\s*$")
    private val LATEX_COMMAND_PRESENT_REGEX = Regex("\\\\[a-zA-Z]+")
    private val MATH_SIGNAL_REGEX = Regex("[=^_+/×÷√±≤≥≠≈≡∞πΔΩαβγθλμσωφρη∑∏∫→⇒←⇔∀∃∈∉⊂∪∩∅°]|\\b(?:sin|cos|tan|log|ln|lim|sqrt|frac)\\b")
    private val SINGLE_MATH_VAR_REGEX = Regex("^[A-Za-z](?:['’])?$")

    private val INLINE_CODE_SPLIT_REGEX = Regex("(`[^`\\n]+`)")

    private val LATEX_TEXT_WRAP_REGEX = Regex("\\\\(?:text|mathrm|mathbf|mathit|operatorname|boldsymbol|textbf|textit)\\{([^{}]*)\\}")
    private val LATEX_FRAC_REGEX = Regex("\\\\d?frac\\{([^{}]+)\\}\\{([^{}]+)\\}")
    private val LATEX_SQRT_N_REGEX = Regex("\\\\sqrt\\[([^\\]]+)\\]\\{([^{}]+)\\}")
    private val LATEX_SQRT_REGEX = Regex("\\\\sqrt\\{([^{}]+)\\}")
    private val LATEX_BRACE_GROUP_REGEX = Regex("\\{([^{}]*)\\}")
    private val SUPERSCRIPT_BRACED_REGEX = Regex("\\^\\{([0-9+\\-=()n]+)\\}")
    private val SUPERSCRIPT_SINGLE_REGEX = Regex("\\^([0-9n])(?![0-9A-Za-z])")
    private val SUBSCRIPT_BRACED_REGEX = Regex("_\\{([0-9a-zA-Z+\\-]+)\\}")
    private val SUBSCRIPT_SINGLE_DIGIT_REGEX = Regex("(?<=[A-Za-zΑ-Ωα-ω])_([0-9])(?![0-9])")
    private val SUBSCRIPT_SHORT_LABEL_REGEX = Regex("(?<=[A-Za-zΑ-Ωα-ω])_([a-zA-Z]{1,4})(?![A-Za-z0-9])")
    private val MULTI_SPACE_REGEX = Regex("[ \\t]{2,}")

    private val HTML_ENTITIES = listOf(
        "&nbsp;" to " ",
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&#39;" to "'",
        "&apos;" to "'",
        "&euro;" to "€",
        "&times;" to "×",
        "&divide;" to "÷",
        "&plusmn;" to "±",
        "&le;" to "≤",
        "&ge;" to "≥",
        "&ne;" to "≠",
        "&deg;" to "°",
        "&Omega;" to "Ω",
        "&micro;" to "µ",
        "&middot;" to "·",
        "&mdash;" to "—",
        "&ndash;" to "–",
        "&hellip;" to "…"
    )

    private val LATEX_SYMBOLS = listOf(
        "\\longrightarrow" to "→",
        "\\longleftarrow" to "←",
        "\\Longrightarrow" to "⇒",
        "\\Longleftarrow" to "⇐",
        "\\Longleftrightarrow" to "⇔",
        "\\leftrightarrow" to "↔",
        "\\Leftrightarrow" to "⇔",
        "\\rightarrow" to "→",
        "\\leftarrow" to "←",
        "\\Rightarrow" to "⇒",
        "\\Leftarrow" to "⇐",
        "\\mapsto" to "↦",
        "\\times" to "×",
        "\\cdotp" to "·",
        "\\cdot" to "·",
        "\\div" to "÷",
        "\\pm" to "±",
        "\\mp" to "∓",
        "\\leq" to "≤",
        "\\geq" to "≥",
        "\\neq" to "≠",
        "\\approx" to "≈",
        "\\equiv" to "≡",
        "\\propto" to "∝",
        "\\infty" to "∞",
        "\\partial" to "∂",
        "\\nabla" to "∇",
        "\\sum" to "∑",
        "\\prod" to "∏",
        "\\int" to "∫",
        "\\forall" to "∀",
        "\\exists" to "∃",
        "\\notin" to "∉",
        "\\in" to "∈",
        "\\subseteq" to "⊆",
        "\\supseteq" to "⊇",
        "\\subset" to "⊂",
        "\\supset" to "⊃",
        "\\cup" to "∪",
        "\\cap" to "∩",
        "\\emptyset" to "∅",
        "\\varnothing" to "∅",
        "\\angle" to "∠",
        "\\perp" to "⊥",
        "\\parallel" to "∥",
        "\\triangle" to "△",
        "\\degree" to "°",
        "\\circ" to "°",
        "\\Omega" to "Ω",
        "\\omega" to "ω",
        "\\Delta" to "Δ",
        "\\delta" to "δ",
        "\\Sigma" to "Σ",
        "\\sigma" to "σ",
        "\\Theta" to "Θ",
        "\\theta" to "θ",
        "\\Lambda" to "Λ",
        "\\lambda" to "λ",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\varepsilon" to "ε",
        "\\epsilon" to "ε",
        "\\varphi" to "φ",
        "\\phi" to "φ",
        "\\pi" to "π",
        "\\mu" to "μ",
        "\\rho" to "ρ",
        "\\tau" to "τ",
        "\\eta" to "η",
        "\\psi" to "ψ",
        "\\nu" to "ν",
        "\\kappa" to "κ",
        "\\zeta" to "ζ",
        "\\le" to "≤",
        "\\ge" to "≥",
        "\\ne" to "≠",
        "\\to" to "→",
        "\\sin" to "sin",
        "\\cos" to "cos",
        "\\tan" to "tan",
        "\\cot" to "cot",
        "\\log" to "log",
        "\\ln" to "ln",
        "\\exp" to "exp",
        "\\lim" to "lim",
        "\\max" to "max",
        "\\min" to "min",
        "\\left" to "",
        "\\right" to "",
        "\\qquad" to "  ",
        "\\quad" to " ",
        "\\," to " ",
        "\\;" to " ",
        "\\:" to " ",
        "\\!" to "",
        "\\%" to "%",
        "\\$" to "$",
        "\\€" to "€",
        "\\{" to "{",
        "\\}" to "}",
        "\\_" to "_",
        "\\&" to "&",
        "\\#" to "#"
    )

    private val SUPERSCRIPT_MAP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ'
    )

    private val SUBSCRIPT_MAP = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋'
    )

    /**
     * Strips internal reasoning blocks (<think>...</think>), normalizes line breaks & NFC accents,
     * and cleans invisible control chars across the whole message before block splitting.
     */
    fun prepareRawMessage(raw: String, isStreaming: Boolean = false): String {
        if (raw.isEmpty()) return ""
        var text = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(CONTROL_CHARS_REGEX, "")
            .replace(THINK_BLOCK_CLOSED_REGEX, "")
        if (isStreaming) {
            text = text.replace(THINK_BLOCK_OPEN_REGEX, "")
        } else {
            text = text.replace(Regex("(?i)</?think>"), "")
        }
        return Normalizer.normalize(text, Normalizer.Form.NFC)
    }

    /**
     * Normalizes ordinary prose (outside fenced code blocks and diagram JSON blocks).
     * Inline code spans (`...`) are preserved verbatim.
     */
    fun normalizeProse(input: String): String {
        if (input.isBlank()) return input
        val parts = mutableListOf<String>()
        var cursor = 0
        for (match in INLINE_CODE_SPLIT_REGEX.findAll(input)) {
            if (match.range.first > cursor) {
                parts.add(normalizePlainSegment(input.substring(cursor, match.range.first), preserveFinalSpace = true))
            }
            // Keep inline code intact
            parts.add(match.value)
            cursor = match.range.last + 1
        }
        if (cursor < input.length) {
            parts.add(normalizePlainSegment(input.substring(cursor), preserveFinalSpace = false))
        }
        return parts.joinToString("")
    }

    private fun normalizePlainSegment(segment: String, preserveFinalSpace: Boolean): String {
        if (segment.isEmpty()) return segment
        var s = segment
            .replace(HTML_COMMENT_REGEX, "")
            .replace(HTML_BR_REGEX, "\n")
            .replace(HTML_PARAGRAPH_END_REGEX, "\n")
            .replace(HTML_BOLD_REGEX, "**$1**")
            .replace(HTML_ITALIC_REGEX, "*$1*")
            .replace(HTML_CODE_REGEX, "`$1`")
            .replace(HTML_KNOWN_TAG_REGEX, "")

        for ((entity, replacement) in HTML_ENTITIES) {
            if (s.contains(entity, ignoreCase = true)) {
                s = s.replace(entity, replacement, ignoreCase = true)
            }
        }

        // Convert display/bracket LaTeX formulas first
        s = LATEX_DISPLAY_DOLLAR_REGEX.replace(s) { m ->
            convertLatexToUnicode(m.groupValues[1]).trim()
        }
        s = LATEX_DISPLAY_BRACKET_REGEX.replace(s) { m ->
            convertLatexToUnicode(m.groupValues[1]).trim()
        }
        s = LATEX_INLINE_PAREN_REGEX.replace(s) { m ->
            convertLatexToUnicode(m.groupValues[1]).trim()
        }

        // Smart currency-safe single-dollar LaTeX unwrap
        s = LATEX_INLINE_DOLLAR_REGEX.replace(s) { m ->
            val inner = m.groupValues[1]
            if (looksLikeLatexMath(inner)) {
                convertLatexToUnicode(inner).trim()
            } else {
                m.value
            }
        }

        // Convert any stray standalone LaTeX commands (e.g. "100 \Omega", "U = R \times I")
        if (s.contains('\\')) {
            s = convertLatexCommandsOnly(s)
        }

        // Remove decorative currency-symbol separator lines or runs (e.g. "$$$", "€€€")
        s = s.replace(DECORATIVE_CURRENCY_LINE_REGEX, "---")
        s = s.replace(DECORATIVE_CURRENCY_RUN_REGEX, "")

        // Clean escaped prose asterisks/hashes left by models (keep multiplication)
        s = s.replace("\\*", "")

        // Clean excess horizontal spaces while keeping line breaks and spaces before inline code
        val lines = s.lines()
        s = lines.mapIndexed { idx, line ->
            val collapsed = line.replace(MULTI_SPACE_REGEX, " ")
            if (preserveFinalSpace && idx == lines.lastIndex) collapsed else collapsed.trimEnd()
        }.joinToString("\n")

        return Normalizer.normalize(s, Normalizer.Form.NFC)
    }

    internal fun looksLikeLatexMath(inner: String): Boolean {
        if (inner.isEmpty()) return false
        if (inner.first().isWhitespace() || inner.last().isWhitespace()) return false
        if (PLAIN_NUMBER_REGEX.matches(inner)) return false
        if (LATEX_COMMAND_PRESENT_REGEX.containsMatchIn(inner)) return true
        if (MATH_SIGNAL_REGEX.containsMatchIn(inner)) return true
        if (SINGLE_MATH_VAR_REGEX.matches(inner)) return true
        // Simple short algebraic token like "2x" or "R1" or "U_AB"
        if (Regex("^[0-9]*[A-Za-z][A-Za-z0-9']{0,3}$").matches(inner) && inner.any { it.isLetter() }) return true
        return false
    }

    fun convertLatexToUnicode(rawExpr: String): String {
        var expr = rawExpr.trim()
        if (expr.isEmpty()) return ""

        // Repeatedly unwrap \text{...}, \mathrm{...}, \frac{a}{b}, \sqrt{x} from innermost outward
        var previous: String
        var guard = 0
        do {
            previous = expr
            expr = LATEX_TEXT_WRAP_REGEX.replace(expr) { it.groupValues[1] }
            expr = LATEX_FRAC_REGEX.replace(expr) { m ->
                val num = m.groupValues[1].trim()
                val den = m.groupValues[2].trim()
                val numOut = if (num.length <= 2 && !num.contains(' ')) num else "($num)"
                val denOut = if (den.length <= 2 && !den.contains(' ')) den else "($den)"
                "$numOut/$denOut"
            }
            expr = LATEX_SQRT_N_REGEX.replace(expr) { m ->
                "(${m.groupValues[2].trim()})^(1/${m.groupValues[1].trim()})"
            }
            expr = LATEX_SQRT_REGEX.replace(expr) { m ->
                val inside = m.groupValues[1].trim()
                if (inside.length == 1) "√$inside" else "√($inside)"
            }
            guard++
        } while (expr != previous && guard < 6)

        expr = expr.replace("\\^\\circ", "°").replace("^\\circ", "°")
        expr = convertLatexCommandsOnly(expr)

        // Superscripts & subscripts
        expr = SUPERSCRIPT_BRACED_REGEX.replace(expr) { m ->
            m.groupValues[1].map { SUPERSCRIPT_MAP[it] ?: it }.joinToString("")
        }
        expr = SUPERSCRIPT_SINGLE_REGEX.replace(expr) { m ->
            val ch = m.groupValues[1].firstOrNull() ?: return@replace m.value
            SUPERSCRIPT_MAP[ch]?.toString() ?: m.value
        }
        expr = SUBSCRIPT_BRACED_REGEX.replace(expr) { m ->
            val inside = m.groupValues[1]
            if (inside.all { it in SUBSCRIPT_MAP }) {
                inside.map { SUBSCRIPT_MAP[it]!! }.joinToString("")
            } else {
                inside
            }
        }
        expr = SUBSCRIPT_SINGLE_DIGIT_REGEX.replace(expr) { m ->
            val ch = m.groupValues[1].firstOrNull() ?: return@replace m.value
            SUBSCRIPT_MAP[ch]?.toString() ?: m.value
        }
        expr = SUBSCRIPT_SHORT_LABEL_REGEX.replace(expr) { m ->
            m.groupValues[1]
        }

        // Remove any remaining empty/wrapper LaTeX braces
        guard = 0
        do {
            previous = expr
            expr = LATEX_BRACE_GROUP_REGEX.replace(expr) { it.groupValues[1] }
            guard++
        } while (expr != previous && guard < 4)

        // Remove stray backslashes before spaces
        expr = expr.replace("\\ ", " ")
            .replace(Regex("\\\\(?=[.,;:!?])"), "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        return expr
    }

    private fun convertLatexCommandsOnly(input: String): String {
        var s = input
        // Handle \frac, \sqrt, \text even when used outside $...$
        if (s.contains("\\frac") || s.contains("\\dfrac") || s.contains("\\sqrt") || s.contains("\\text{") || s.contains("\\mathrm{")) {
            s = LATEX_TEXT_WRAP_REGEX.replace(s) { it.groupValues[1] }
            s = LATEX_FRAC_REGEX.replace(s) { m ->
                val num = m.groupValues[1].trim()
                val den = m.groupValues[2].trim()
                val numOut = if (num.length <= 2 && !num.contains(' ')) num else "($num)"
                val denOut = if (den.length <= 2 && !den.contains(' ')) den else "($den)"
                "$numOut/$denOut"
            }
            s = LATEX_SQRT_REGEX.replace(s) { m ->
                val inside = m.groupValues[1].trim()
                if (inside.length == 1) "√$inside" else "√($inside)"
            }
        }
        for ((cmd, replacement) in LATEX_SYMBOLS) {
            if (s.contains(cmd)) {
                s = if (cmd.length > 2 && cmd[1].isLetter()) {
                    // Word boundary so \in doesn't corrupt \infty or \int
                    s.replace(Regex(Regex.escape(cmd) + "(?![A-Za-z])"), replacement)
                } else {
                    s.replace(cmd, replacement)
                }
            }
        }
        return s
    }
}
