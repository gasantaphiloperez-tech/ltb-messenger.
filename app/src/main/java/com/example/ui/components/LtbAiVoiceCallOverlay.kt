package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class VoiceCallPhase {
    LISTENING,
    THINKING,
    SPEAKING,
    MUTED,
    IDLE,
    ERROR
}

@Composable
fun LtbAiVoiceCallOverlay(
    phase: VoiceCallPhase,
    rmsDb: Float,
    isMuted: Boolean,
    userTranscript: String,
    aiTranscript: String,
    errorMessage: String?,
    title: String,
    subtitle: String,
    statusLabel: String,
    hintLabel: String,
    languageNote: String?,
    muteLabel: String,
    unmuteLabel: String,
    speakLabel: String,
    interruptLabel: String,
    endCallLabel: String,
    onOrbTap: () -> Unit,
    onToggleMute: () -> Unit,
    onEndCall: () -> Unit
) {
    Dialog(
        onDismissRequest = onEndCall,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(onBack = onEndCall)

        val colorScheme = MaterialTheme.colorScheme
        val infinite = rememberInfiniteTransition(label = "voice_orb")
        val breathe by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (phase) {
                        VoiceCallPhase.SPEAKING -> 750
                        VoiceCallPhase.THINKING -> 1100
                        else -> 1800
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "voice_breathe"
        )
        val spinAngle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voice_spin"
        )
        val normalizedRms by animateFloatAsState(
            targetValue = if (phase == VoiceCallPhase.LISTENING && !isMuted) {
                ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
            } else {
                0f
            },
            animationSpec = tween(durationMillis = 120),
            label = "voice_rms"
        )

        val coreStart = when (phase) {
            VoiceCallPhase.LISTENING -> colorScheme.primary
            VoiceCallPhase.THINKING -> colorScheme.secondary
            VoiceCallPhase.SPEAKING -> colorScheme.primary
            VoiceCallPhase.MUTED, VoiceCallPhase.IDLE -> colorScheme.surfaceVariant
            VoiceCallPhase.ERROR -> colorScheme.errorContainer
        }
        val coreEnd = when (phase) {
            VoiceCallPhase.LISTENING -> colorScheme.tertiary
            VoiceCallPhase.THINKING -> colorScheme.primary
            VoiceCallPhase.SPEAKING -> colorScheme.tertiary
            VoiceCallPhase.MUTED, VoiceCallPhase.IDLE -> colorScheme.outlineVariant
            VoiceCallPhase.ERROR -> colorScheme.error
        }
        val haloColor = when (phase) {
            VoiceCallPhase.ERROR -> colorScheme.error
            VoiceCallPhase.MUTED, VoiceCallPhase.IDLE -> colorScheme.outline
            else -> colorScheme.primary
        }
        val iconTint = when (phase) {
            VoiceCallPhase.MUTED, VoiceCallPhase.IDLE -> colorScheme.onSurfaceVariant
            VoiceCallPhase.ERROR -> colorScheme.onErrorContainer
            else -> colorScheme.onPrimary
        }

        val transcriptScroll = rememberScrollState()
        LaunchedEffect(userTranscript, aiTranscript) {
            transcriptScroll.animateScrollTo(transcriptScroll.maxValue)
        }

        Surface(
            color = colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.statusBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                        )
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Header
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LtbBrandMark(size = 28.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        if (!languageNote.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = languageNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSecondaryContainer,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Center Orb & Status
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val orbActionLabel = if (phase == VoiceCallPhase.SPEAKING || phase == VoiceCallPhase.THINKING) {
                            interruptLabel
                        } else {
                            speakLabel
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(240.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true),
                                    role = Role.Button,
                                    onClickLabel = orbActionLabel,
                                    onClick = onOrbTap
                                )
                                .testTag("voice_call_orb_btn")
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val minDim = size.minDimension
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val baseRadius = minDim * 0.29f
                                val pulse = when (phase) {
                                    VoiceCallPhase.LISTENING -> 0.06f * breathe + 0.14f * normalizedRms
                                    VoiceCallPhase.SPEAKING -> 0.14f * breathe
                                    VoiceCallPhase.THINKING -> 0.08f * breathe
                                    else -> 0.02f * breathe
                                }
                                val coreRadius = baseRadius * (1f + pulse)

                                // Outer soft halo
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            haloColor.copy(alpha = 0.26f),
                                            haloColor.copy(alpha = 0.08f),
                                            haloColor.copy(alpha = 0f)
                                        ),
                                        center = center,
                                        radius = minDim * (0.46f + pulse * 0.25f)
                                    ),
                                    radius = minDim * (0.46f + pulse * 0.25f),
                                    center = center
                                )

                                // Mid reactive ring
                                drawCircle(
                                    color = haloColor.copy(alpha = 0.22f + normalizedRms * 0.25f),
                                    radius = coreRadius * 1.18f,
                                    center = center,
                                    style = Stroke(width = 3.dp.toPx())
                                )

                                // Thinking spinner arc
                                if (phase == VoiceCallPhase.THINKING) {
                                    val arcRadius = coreRadius * 1.32f
                                    drawArc(
                                        color = colorScheme.primary,
                                        startAngle = spinAngle,
                                        sweepAngle = 110f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                                        size = Size(arcRadius * 2f, arcRadius * 2f),
                                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                // Glowing core
                                drawCircle(
                                    brush = Brush.linearGradient(
                                        colors = listOf(coreStart, coreEnd),
                                        start = Offset(center.x - coreRadius, center.y - coreRadius),
                                        end = Offset(center.x + coreRadius, center.y + coreRadius)
                                    ),
                                    radius = coreRadius,
                                    center = center
                                )
                            }

                            Icon(
                                imageVector = when (phase) {
                                    VoiceCallPhase.LISTENING -> Icons.Filled.Mic
                                    VoiceCallPhase.THINKING -> Icons.Filled.AutoAwesome
                                    VoiceCallPhase.SPEAKING -> Icons.Filled.GraphicEq
                                    VoiceCallPhase.MUTED -> Icons.Filled.MicOff
                                    VoiceCallPhase.IDLE -> Icons.Filled.Mic
                                    VoiceCallPhase.ERROR -> Icons.Filled.Mic
                                },
                                contentDescription = orbActionLabel,
                                tint = iconTint,
                                modifier = Modifier.size(44.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (phase == VoiceCallPhase.ERROR) colorScheme.error else colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        if (hintLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = hintLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Live transcript
                        Surface(
                            color = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 84.dp, max = 180.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(transcriptScroll)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!errorMessage.isNullOrBlank()) {
                                    Text(
                                        text = errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.error,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (userTranscript.isNotBlank()) {
                                    Text(
                                        text = "« $userTranscript »",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontStyle = FontStyle.Italic,
                                        color = colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (aiTranscript.isNotBlank()) {
                                    Text(
                                        text = aiTranscript,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Call Controls (all >= 56.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(
                                onClick = onToggleMute,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (isMuted) colorScheme.secondaryContainer else colorScheme.surfaceVariant,
                                    contentColor = if (isMuted) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("voice_call_mute_btn")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = if (isMuted) unmuteLabel else muteLabel,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isMuted) unmuteLabel else muteLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        val isBusySpeaking = phase == VoiceCallPhase.SPEAKING || phase == VoiceCallPhase.THINKING
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(
                                onClick = onOrbTap,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("voice_call_interrupt_btn")
                            ) {
                                Icon(
                                    imageVector = if (isBusySpeaking) Icons.Filled.Stop else Icons.Filled.GraphicEq,
                                    contentDescription = if (isBusySpeaking) interruptLabel else speakLabel,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isBusySpeaking) interruptLabel else speakLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledIconButton(
                                onClick = onEndCall,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = colorScheme.error,
                                    contentColor = colorScheme.onError
                                ),
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("voice_call_end_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = endCallLabel,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = endCallLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
