package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LtbEmerald
import com.example.ui.theme.LtbMidnight
import com.example.ui.theme.LtbSky
import com.example.ui.theme.SearchHighlightBg
import com.example.ui.theme.SearchHighlightText
import java.text.Normalizer

@Composable
fun LtbBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(LtbMidnight),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val w = this.size.width
            val h = this.size.height

            // Stylized chat frame
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.08f, h * 0.12f),
                size = Size(w * 0.84f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.09f)
            )

            // 4-point LTB AI star spark inside
            val cx = w * 0.50f
            val cy = h * 0.48f
            val rOuter = w * 0.24f
            val rInner = w * 0.07f
            val sparkPath = Path().apply {
                moveTo(cx, cy - rOuter)
                lineTo(cx + rInner, cy - rInner)
                lineTo(cx + rOuter, cy)
                lineTo(cx + rInner, cy + rInner)
                lineTo(cx, cy + rOuter)
                lineTo(cx - rInner, cy + rInner)
                lineTo(cx - rOuter, cy)
                lineTo(cx - rInner, cy - rInner)
                close()
            }
            drawPath(
                path = sparkPath,
                brush = Brush.linearGradient(listOf(LtbSky, LtbEmerald))
            )
        }
    }
}

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String?,
    size: Dp = 44.dp,
    isGroup: Boolean = false
) {
    val initials = name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { if (isGroup) "G" else "L" }

    val bgColor = if (isGroup) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
    val fgColor = if (isGroup) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank() && !isGroup) {
            AsyncImage(
                model = photoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
        }
    }
}

@Composable
fun MessageStatusTicks(
    isReadByPeer: Boolean,
    isDeliveredToPeer: Boolean,
    tintDefault: Color,
    readLabel: String,
    deliveredLabel: String,
    sentLabel: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when {
            isReadByPeer -> {
                Icon(
                    imageVector = Icons.Filled.DoneAll,
                    contentDescription = readLabel,
                    tint = LtbEmerald,
                    modifier = Modifier.size(15.dp)
                )
            }
            isDeliveredToPeer -> {
                Icon(
                    imageVector = Icons.Filled.DoneAll,
                    contentDescription = deliveredLabel,
                    tint = tintDefault,
                    modifier = Modifier.size(15.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Filled.Done,
                    contentDescription = sentLabel,
                    tint = tintDefault,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(2.dp))
    }
}

@Composable
fun HighlightedText(
    text: String,
    keywords: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val annotated = buildHighlightedAnnotatedString(text, keywords)
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

fun buildHighlightedAnnotatedString(text: String, keywords: String): AnnotatedString {
    val terms = keywords.trim()
        .split(Regex("\\s+"))
        .map { normalizeText(it) }
        .filter { it.isNotBlank() }
    if (terms.isEmpty()) return AnnotatedString(text)

    val normText = normalizeText(text)
    return buildAnnotatedString {
        append(text)
        if (normText.length == text.length) {
            for (term in terms) {
                var startIdx = 0
                while (startIdx < normText.length) {
                    val found = normText.indexOf(term, startIdx)
                    if (found < 0) break
                    addStyle(
                        style = SpanStyle(
                            background = SearchHighlightBg,
                            color = SearchHighlightText,
                            fontWeight = FontWeight.Bold
                        ),
                        start = found,
                        end = (found + term.length).coerceAtMost(text.length)
                    )
                    startIdx = found + term.length.coerceAtLeast(1)
                }
            }
        }
    }
}

private fun normalizeText(input: String): String {
    val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
}

@Composable
fun LtbPillBadge(
    label: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}
