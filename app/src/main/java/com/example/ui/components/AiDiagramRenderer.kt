package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class AiDiagramNode(
    val label: String,
    val detail: String = "",
    val value: Double? = null
)

data class AiDiagramSpec(
    val type: String,
    val title: String,
    val nodes: List<AiDiagramNode>,
    val unit: String = ""
)

private fun Map<String, Any?>.str(key: String): String =
    (this[key] as? String)?.trim().orEmpty()

fun parseAiDiagramJson(rawJson: String): AiDiagramSpec? {
    val trimmed = rawJson.trim()
    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
    @Suppress("UNCHECKED_CAST")
    val obj = runCatching { MiniJsonParser(trimmed).parseValue() as? Map<String, Any?> }.getOrNull()
        ?: return null
    val type = obj.str("type").lowercase().ifBlank { "flowchart" }
    val title = obj.str("title").take(120)
    val unit = obj.str("unit").take(24)

    val rawItems = (obj["items"] ?: obj["nodes"] ?: obj["steps"] ?: obj["data"]) as? List<*>
        ?: return null

    val nodes = mutableListOf<AiDiagramNode>()
    for (item in rawItems.take(12)) {
        when (item) {
            is Map<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                val map = item as Map<String, Any?>
                val label = map.str("label")
                    .ifBlank { map.str("title") }
                    .ifBlank { map.str("name") }
                    .take(80)
                val detail = map.str("detail")
                    .ifBlank { map.str("description") }
                    .ifBlank { map.str("desc") }
                    .take(160)
                val value = when (val v = map["value"]) {
                    is Number -> v.toDouble().takeIf { it.isFinite() }
                    is String -> v.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                    else -> null
                }
                if (label.isNotBlank()) {
                    nodes.add(AiDiagramNode(label = label, detail = detail, value = value))
                }
            }
            is String -> {
                val clean = item.trim().take(80)
                if (clean.isNotBlank()) {
                    nodes.add(AiDiagramNode(label = clean))
                }
            }
        }
    }
    if (nodes.isEmpty()) return null
    return AiDiagramSpec(type = type, title = title, nodes = nodes, unit = unit)
}

private class MiniJsonParser(private val src: String) {
    private var idx = 0

    fun parseValue(): Any? {
        skipWs()
        if (idx >= src.length) error("Unexpected end of JSON")
        return when (val ch = src[idx]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> consume("true", true)
            'f' -> consume("false", false)
            'n' -> consume("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> error("Unexpected char '$ch' at $idx")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        idx++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (idx < src.length && src[idx] == '}') {
            idx++
            return map
        }
        while (idx < src.length) {
            skipWs()
            if (src[idx] != '"') error("Expected string key at $idx")
            val key = parseString()
            skipWs()
            if (idx >= src.length || src[idx] != ':') error("Expected ':' at $idx")
            idx++
            val value = parseValue()
            map[key] = value
            skipWs()
            if (idx >= src.length) error("Unterminated object")
            when (src[idx++]) {
                ',' -> continue
                '}' -> return map
                else -> error("Expected ',' or '}' at ${idx - 1}")
            }
        }
        error("Unterminated object")
    }

    private fun parseArray(): List<Any?> {
        idx++ // '['
        val list = mutableListOf<Any?>()
        skipWs()
        if (idx < src.length && src[idx] == ']') {
            idx++
            return list
        }
        while (idx < src.length) {
            list.add(parseValue())
            skipWs()
            if (idx >= src.length) error("Unterminated array")
            when (src[idx++]) {
                ',' -> continue
                ']' -> return list
                else -> error("Expected ',' or ']' at ${idx - 1}")
            }
        }
        error("Unterminated array")
    }

    private fun parseString(): String {
        idx++ // '"'
        val sb = StringBuilder()
        while (idx < src.length) {
            val ch = src[idx++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) error("Unterminated escape")
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (idx + 4 > src.length) error("Bad unicode escape")
                            val hex = src.substring(idx, idx + 4)
                            idx += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> error("Bad escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        error("Unterminated string")
    }

    private fun parseNumber(): Double {
        val start = idx
        if (src[idx] == '-') idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
        if (idx < src.length && src[idx] == '.') {
            idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
            idx++
            if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        return src.substring(start, idx).toDouble()
    }

    private fun consume(literal: String, value: Any?): Any? {
        if (!src.startsWith(literal, idx)) error("Expected $literal at $idx")
        idx += literal.length
        return value
    }

    private fun skipWs() {
        while (idx < src.length && (src[idx] == ' ' || src[idx] == '\t' || src[idx] == '\n' || src[idx] == '\r')) {
            idx++
        }
    }
}

@Composable
fun AiDiagramCard(
    spec: AiDiagramSpec,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color(0xFFF59E0B),
        Color(0xFFEC4899),
        Color(0xFF06B6D4)
    )

    val icon = when (spec.type) {
        "bar" -> Icons.Filled.BarChart
        "pie", "donut" -> Icons.Filled.PieChart
        "cycle" -> Icons.Filled.Loop
        "timeline" -> Icons.Filled.Timeline
        "comparison", "compare" -> Icons.AutoMirrored.Filled.CompareArrows
        "circuit", "electrical", "electric", "schematic" -> Icons.Filled.ElectricBolt
        else -> Icons.Filled.AccountTree
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = spec.title.ifBlank {
                        when (spec.type) {
                            "bar" -> "Graphique"
                            "pie", "donut" -> "Répartition"
                            "cycle" -> "Cycle"
                            "timeline" -> "Frise chronologique"
                            "hierarchy", "tree" -> "Organigramme"
                            "comparison", "compare" -> "Comparaison"
                            "circuit", "electrical", "electric", "schematic" -> "Schéma électrique"
                            else -> "Schéma"
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            when (spec.type) {
                "bar" -> BarChartDiagram(spec = spec, palette = palette)
                "pie", "donut" -> PieChartDiagram(spec = spec, palette = palette)
                "cycle" -> CycleDiagram(spec = spec, palette = palette)
                "timeline" -> TimelineDiagram(spec = spec, palette = palette)
                "hierarchy", "tree" -> HierarchyDiagram(spec = spec, palette = palette)
                "comparison", "compare" -> ComparisonDiagram(spec = spec, palette = palette)
                "circuit", "electrical", "electric", "schematic" -> ElectricalCircuitDiagram(spec = spec, palette = palette)
                else -> FlowchartDiagram(spec = spec, palette = palette)
            }
        }
    }
}

@Composable
private fun FlowchartDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val arrowColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        spec.nodes.forEachIndexed { idx, node ->
            val accent = palette[idx % palette.size]
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = node.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (node.detail.isNotBlank()) {
                            Text(
                                text = node.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (idx < spec.nodes.lastIndex) {
                Canvas(
                    modifier = Modifier
                        .width(24.dp)
                        .height(18.dp)
                ) {
                    val cx = size.width * 0.5f
                    drawLine(
                        color = arrowColor,
                        start = Offset(cx, 1.dp.toPx()),
                        end = Offset(cx, size.height - 3.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val head = Path().apply {
                        moveTo(cx - 5.dp.toPx(), size.height - 7.dp.toPx())
                        lineTo(cx, size.height - 1.dp.toPx())
                        lineTo(cx + 5.dp.toPx(), size.height - 7.dp.toPx())
                    }
                    drawPath(head, color = arrowColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
private fun CycleDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val count = spec.nodes.size.coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(164.dp)
                .padding(6.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = (size.minDimension * 0.42f).coerceAtLeast(24f)
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val sweepPerNode = 360f / count
                for (i in 0 until count) {
                    val startAngle = -90f + i * sweepPerNode + 14f
                    val arcSweep = (sweepPerNode - 28f).coerceAtLeast(12f)
                    drawArc(
                        color = ringColor,
                        startAngle = startAngle,
                        sweepAngle = arcSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Node badge dot
                    val rad = ((-90f + i * sweepPerNode) * PI / 180.0).toFloat()
                    val nx = center.x + cos(rad) * radius
                    val ny = center.y + sin(rad) * radius
                    val dotColor = palette[i % palette.size]
                    drawCircle(color = dotColor, radius = 11.dp.toPx(), center = Offset(nx, ny))
                    drawCircle(color = Color.White.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = Offset(nx, ny), style = Stroke(width = 1.5.dp.toPx()))
                }
            }
            Text(
                text = "Cycle\n($count)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            spec.nodes.forEachIndexed { idx, node ->
                val accent = palette[idx % palette.size]
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(accent)
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = node.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (node.detail.isNotBlank()) {
                            Text(
                                text = node.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarChartDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val maxVal = spec.nodes.mapNotNull { it.value?.let { v -> kotlin.math.abs(v) } }.maxOrNull()
        ?.takeIf { it > 0.0 } ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        spec.nodes.forEachIndexed { idx, node ->
            val v = (node.value ?: 0.0).coerceAtLeast(0.0)
            val fraction = (v / maxVal).toFloat().coerceIn(0.02f, 1f)
            val accent = palette[idx % palette.size]
            val valueLabel = formatDiagramValue(v, spec.unit)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = node.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun PieChartDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val safeValues = spec.nodes.map { (it.value ?: 1.0).coerceAtLeast(0.0) }
    val total = safeValues.sum().takeIf { it > 0.0 } ?: spec.nodes.size.toDouble().coerceAtLeast(1.0)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(104.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokeWidth = 18.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset((size.width - diameter) * 0.5f, (size.height - diameter) * 0.5f)
                var startAngle = -90f
                safeValues.forEachIndexed { idx, value ->
                    val sweep = ((value / total) * 360.0).toFloat()
                    if (sweep > 0.5f) {
                        drawArc(
                            color = palette[idx % palette.size],
                            startAngle = startAngle,
                            sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += sweep
                }
            }
            Text(
                text = formatDiagramValue(total, spec.unit),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            spec.nodes.forEachIndexed { idx, node ->
                val pct = ((safeValues[idx] / total) * 100.0).roundToInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(palette[idx % palette.size])
                    )
                    Text(
                        text = "${node.label} ($pct%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    Column(modifier = Modifier.fillMaxWidth()) {
        spec.nodes.forEachIndexed { idx, node ->
            val accent = palette[idx % palette.size]
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    if (idx < spec.nodes.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(34.dp)
                                .background(lineColor)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.padding(bottom = 10.dp).weight(1f)) {
                    Text(
                        text = node.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (node.detail.isNotBlank()) {
                        Text(
                            text = node.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HierarchyDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val root = spec.nodes.firstOrNull() ?: return
    val children = spec.nodes.drop(1)
    val lineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.first().copy(alpha = 0.16f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, palette.first(), RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = root.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (root.detail.isNotBlank()) {
                    Text(
                        text = root.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (children.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(12.dp)
                    .background(lineColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                children.forEachIndexed { idx, child ->
                    val accent = palette[(idx + 1) % palette.size]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(2.dp)
                                .background(lineColor)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = child.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (child.detail.isNotBlank()) {
                                    Text(
                                        text = child.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        spec.nodes.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEachIndexed { colIdx, node ->
                    val accent = palette[(rowIdx * 2 + colIdx) % palette.size]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = node.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            if (node.detail.isNotBlank()) {
                                Text(
                                    text = node.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private enum class CircuitSymbol {
    BATTERY, RESISTOR, LAMP, SWITCH, CAPACITOR, DIODE, AMMETER, VOLTMETER, MOTOR, GROUND
}

private fun detectCircuitSymbol(label: String, detail: String): CircuitSymbol {
    val text = "$label $detail".lowercase()
    return when {
        "batter" in text || "pile" in text || "source" in text || "générat" in text || "generat" in text || "alim" in text || "cell" in text -> CircuitSymbol.BATTERY
        "lamp" in text || "ampoule" in text || "bulb" in text -> CircuitSymbol.LAMP
        "interrupteur" in text || "switch" in text || "bouton" in text -> CircuitSymbol.SWITCH
        "condens" in text || "capacit" in text -> CircuitSymbol.CAPACITOR
        "diode" in text || "led" in text || "del" in text -> CircuitSymbol.DIODE
        "ampèrem" in text || "amperem" in text || "ammeter" in text -> CircuitSymbol.AMMETER
        "voltm" in text || "voltmeter" in text -> CircuitSymbol.VOLTMETER
        "moteur" in text || "motor" in text -> CircuitSymbol.MOTOR
        "masse" in text || "terre" in text || "ground" in text || "gnd" in text -> CircuitSymbol.GROUND
        else -> CircuitSymbol.RESISTOR
    }
}

@Composable
private fun ElectricalCircuitDiagram(spec: AiDiagramSpec, palette: List<Color>) {
    val nodes = spec.nodes.take(6)
    val wireColor = MaterialTheme.colorScheme.onSurface
    val cardBg = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    val warmAccent = Color(0xFFF59E0B)
    val dangerAccent = Color(0xFFEF4444)
    val mintAccent = Color(0xFF10B981)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        // Vector closed-loop schematic canvas
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .padding(18.dp)
            ) {
                val left = size.width * 0.08f
                val right = size.width * 0.92f
                val top = size.height * 0.22f
                val bottom = size.height * 0.80f
                val midY = (top + bottom) / 2f
                val stroke = 2.4.dp.toPx()

                // Closed rectangular schematic loop
                drawLine(wireColor, Offset(left, top), Offset(right, top), stroke, StrokeCap.Round)
                drawLine(wireColor, Offset(left, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
                drawLine(wireColor, Offset(left, top), Offset(left, bottom), stroke, StrokeCap.Round)
                drawLine(wireColor, Offset(right, top), Offset(right, bottom), stroke, StrokeCap.Round)

                // Corner dots
                val dotR = 3.2.dp.toPx()
                listOf(
                    Offset(left, top), Offset(right, top),
                    Offset(left, bottom), Offset(right, bottom)
                ).forEach { drawCircle(accent, dotR, it) }

                // Direction current arrow on bottom wire
                val arrowX = (left + right) / 2f
                val arrowPath = Path().apply {
                    moveTo(arrowX + 7.dp.toPx(), bottom)
                    lineTo(arrowX - 5.dp.toPx(), bottom - 5.dp.toPx())
                    lineTo(arrowX - 5.dp.toPx(), bottom + 5.dp.toPx())
                    close()
                }
                drawPath(arrowPath, accent)

                // Place components around loop: first node on left side (usually battery),
                // remaining distributed along top branch (and right branch if >4 nodes)
                val leftNode = nodes.firstOrNull()
                val leftSymbol = if (leftNode != null) detectCircuitSymbol(leftNode.label, leftNode.detail) else CircuitSymbol.BATTERY
                drawCircuitSymbolOnWire(
                    symbol = leftSymbol,
                    center = Offset(left, midY),
                    vertical = true,
                    wireColor = wireColor,
                    bgColor = cardBg,
                    accent = if (leftSymbol == CircuitSymbol.BATTERY) dangerAccent else accent,
                    warmAccent = warmAccent,
                    mintAccent = mintAccent,
                    stroke = stroke
                )

                val topNodes = nodes.drop(1).take(3)
                topNodes.forEachIndexed { i, node ->
                    val frac = (i + 1f) / (topNodes.size + 1f)
                    val cx = left + (right - left) * frac
                    val sym = detectCircuitSymbol(node.label, node.detail)
                    drawCircuitSymbolOnWire(
                        symbol = sym,
                        center = Offset(cx, top),
                        vertical = false,
                        wireColor = wireColor,
                        bgColor = cardBg,
                        accent = palette[(i + 1) % palette.size],
                        warmAccent = warmAccent,
                        mintAccent = mintAccent,
                        stroke = stroke
                    )
                }

                val extraRightNodes = nodes.drop(4).take(1)
                if (extraRightNodes.isNotEmpty()) {
                    val sym = detectCircuitSymbol(extraRightNodes[0].label, extraRightNodes[0].detail)
                    drawCircuitSymbolOnWire(
                        symbol = sym,
                        center = Offset(right, midY),
                        vertical = true,
                        wireColor = wireColor,
                        bgColor = cardBg,
                        accent = palette[4 % palette.size],
                        warmAccent = warmAccent,
                        mintAccent = mintAccent,
                        stroke = stroke
                    )
                }

                // Ground symbol if any node mentions ground/masse
                if (nodes.any { detectCircuitSymbol(it.label, it.detail) == CircuitSymbol.GROUND }) {
                    val gx = left + (right - left) * 0.25f
                    drawLine(wireColor, Offset(gx, bottom), Offset(gx, bottom + 12.dp.toPx()), stroke, StrokeCap.Round)
                    drawLine(wireColor, Offset(gx - 12.dp.toPx(), bottom + 12.dp.toPx()), Offset(gx + 12.dp.toPx(), bottom + 12.dp.toPx()), stroke, StrokeCap.Round)
                    drawLine(wireColor, Offset(gx - 8.dp.toPx(), bottom + 17.dp.toPx()), Offset(gx + 8.dp.toPx(), bottom + 17.dp.toPx()), stroke, StrokeCap.Round)
                    drawLine(wireColor, Offset(gx - 4.dp.toPx(), bottom + 22.dp.toPx()), Offset(gx + 4.dp.toPx(), bottom + 22.dp.toPx()), stroke, StrokeCap.Round)
                }
            }
        }

        // Component legend cards with values & functions
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            nodes.forEachIndexed { idx, node ->
                val color = palette[idx % palette.size]
                val symbol = detectCircuitSymbol(node.label, node.detail)
                val code = when (symbol) {
                    CircuitSymbol.BATTERY -> "U"
                    CircuitSymbol.RESISTOR -> "R"
                    CircuitSymbol.LAMP -> "L"
                    CircuitSymbol.SWITCH -> "K"
                    CircuitSymbol.CAPACITOR -> "C"
                    CircuitSymbol.DIODE -> "D"
                    CircuitSymbol.AMMETER -> "A"
                    CircuitSymbol.VOLTMETER -> "V"
                    CircuitSymbol.MOTOR -> "M"
                    CircuitSymbol.GROUND -> "GND"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.16f))
                    ) {
                        Text(
                            text = code,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = node.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (node.detail.isNotBlank()) {
                            Text(
                                text = node.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    node.value?.let { v ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = color.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = formatDiagramValue(v, spec.unit),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = color,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCircuitSymbolOnWire(
    symbol: CircuitSymbol,
    center: Offset,
    vertical: Boolean,
    wireColor: Color,
    bgColor: Color,
    accent: Color,
    warmAccent: Color,
    mintAccent: Color,
    stroke: Float
) {
    val halfW = if (vertical) 16.dp.toPx() else 24.dp.toPx()
    val halfH = if (vertical) 22.dp.toPx() else 14.dp.toPx()
    // Clear wire segment underneath symbol
    drawRect(
        color = bgColor,
        topLeft = Offset(center.x - halfW, center.y - halfH),
        size = Size(halfW * 2f, halfH * 2f)
    )
    when (symbol) {
        CircuitSymbol.BATTERY -> {
            if (vertical) {
                drawLine(accent, Offset(center.x - 14.dp.toPx(), center.y - 6.dp.toPx()), Offset(center.x + 14.dp.toPx(), center.y - 6.dp.toPx()), stroke * 1.15f, StrokeCap.Round)
                drawLine(wireColor, Offset(center.x - 7.dp.toPx(), center.y + 6.dp.toPx()), Offset(center.x + 7.dp.toPx(), center.y + 6.dp.toPx()), stroke * 1.75f, StrokeCap.Round)
                // + mark
                val px = center.x + 16.dp.toPx()
                val py = center.y - 16.dp.toPx()
                drawLine(accent, Offset(px - 4.dp.toPx(), py), Offset(px + 4.dp.toPx(), py), 1.8.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(px, py - 4.dp.toPx()), Offset(px, py + 4.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
            } else {
                drawLine(accent, Offset(center.x - 6.dp.toPx(), center.y - 14.dp.toPx()), Offset(center.x - 6.dp.toPx(), center.y + 14.dp.toPx()), stroke * 1.15f, StrokeCap.Round)
                drawLine(wireColor, Offset(center.x + 6.dp.toPx(), center.y - 7.dp.toPx()), Offset(center.x + 6.dp.toPx(), center.y + 7.dp.toPx()), stroke * 1.75f, StrokeCap.Round)
            }
        }
        CircuitSymbol.RESISTOR -> {
            if (vertical) {
                drawRect(
                    color = accent.copy(alpha = 0.14f),
                    topLeft = Offset(center.x - 9.dp.toPx(), center.y - 18.dp.toPx()),
                    size = Size(18.dp.toPx(), 36.dp.toPx())
                )
                drawRect(
                    color = accent,
                    topLeft = Offset(center.x - 9.dp.toPx(), center.y - 18.dp.toPx()),
                    size = Size(18.dp.toPx(), 36.dp.toPx()),
                    style = Stroke(stroke)
                )
            } else {
                drawRect(
                    color = accent.copy(alpha = 0.14f),
                    topLeft = Offset(center.x - 20.dp.toPx(), center.y - 9.dp.toPx()),
                    size = Size(40.dp.toPx(), 18.dp.toPx())
                )
                drawRect(
                    color = accent,
                    topLeft = Offset(center.x - 20.dp.toPx(), center.y - 9.dp.toPx()),
                    size = Size(40.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(stroke)
                )
            }
        }
        CircuitSymbol.LAMP -> {
            val r = 13.dp.toPx()
            drawCircle(warmAccent.copy(alpha = 0.22f), r, center)
            drawCircle(warmAccent, r, center, style = Stroke(stroke))
            val d = r * 0.68f
            drawLine(warmAccent, Offset(center.x - d, center.y - d), Offset(center.x + d, center.y + d), stroke, StrokeCap.Round)
            drawLine(warmAccent, Offset(center.x - d, center.y + d), Offset(center.x + d, center.y - d), stroke, StrokeCap.Round)
        }
        CircuitSymbol.SWITCH -> {
            val r = 3.5.dp.toPx()
            val p1 = Offset(center.x - 16.dp.toPx(), center.y)
            val p2 = Offset(center.x + 16.dp.toPx(), center.y)
            drawCircle(accent, r, p1)
            drawCircle(accent, r, p2)
            drawLine(accent, p1, Offset(center.x + 12.dp.toPx(), center.y - 12.dp.toPx()), stroke, StrokeCap.Round)
        }
        CircuitSymbol.CAPACITOR -> {
            drawLine(accent, Offset(center.x - 4.dp.toPx(), center.y - 13.dp.toPx()), Offset(center.x - 4.dp.toPx(), center.y + 13.dp.toPx()), stroke * 1.15f, StrokeCap.Round)
            drawLine(accent, Offset(center.x + 4.dp.toPx(), center.y - 13.dp.toPx()), Offset(center.x + 4.dp.toPx(), center.y + 13.dp.toPx()), stroke * 1.15f, StrokeCap.Round)
        }
        CircuitSymbol.DIODE -> {
            val tri = Path().apply {
                moveTo(center.x - 10.dp.toPx(), center.y - 10.dp.toPx())
                lineTo(center.x - 10.dp.toPx(), center.y + 10.dp.toPx())
                lineTo(center.x + 10.dp.toPx(), center.y)
                close()
            }
            drawPath(tri, mintAccent.copy(alpha = 0.25f))
            drawPath(tri, mintAccent, style = Stroke(stroke))
            drawLine(mintAccent, Offset(center.x + 10.dp.toPx(), center.y - 10.dp.toPx()), Offset(center.x + 10.dp.toPx(), center.y + 10.dp.toPx()), stroke, StrokeCap.Round)
        }
        CircuitSymbol.AMMETER, CircuitSymbol.VOLTMETER, CircuitSymbol.MOTOR -> {
            val r = 13.dp.toPx()
            drawCircle(accent.copy(alpha = 0.16f), r, center)
            drawCircle(accent, r, center, style = Stroke(stroke))
            drawCircle(accent, 3.dp.toPx(), center)
        }
        CircuitSymbol.GROUND -> {
            drawLine(wireColor, Offset(center.x, center.y - 6.dp.toPx()), Offset(center.x, center.y + 4.dp.toPx()), stroke, StrokeCap.Round)
            drawLine(wireColor, Offset(center.x - 10.dp.toPx(), center.y + 4.dp.toPx()), Offset(center.x + 10.dp.toPx(), center.y + 4.dp.toPx()), stroke, StrokeCap.Round)
        }
    }
}

private fun formatDiagramValue(value: Double, unit: String): String {
    val num = if (kotlin.math.abs(value - value.roundToInt()) < 0.001) {
        value.roundToInt().toString()
    } else {
        String.format(java.util.Locale.getDefault(), "%.1f", value)
    }
    return if (unit.isNotBlank()) "$num $unit" else num
}
