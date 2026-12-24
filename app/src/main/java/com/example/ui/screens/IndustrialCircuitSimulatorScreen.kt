package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tools.IndustrialCircuitEngine
import com.example.tools.IndustrialCircuitState
import com.example.tools.IndustrialComponentSpec
import com.example.tools.IndustrialStarterType
import com.example.tools.MotorDirection
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private enum class SchematicViewMode(val label: String) {
    BOTH("Puissance + Comm."),
    POWER("Puissance"),
    CONTROL("Commande")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IndustrialCircuitSimulatorScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var simState by remember { mutableStateOf(IndustrialCircuitState()) }
    var viewMode by remember { mutableStateOf(SchematicViewMode.BOTH) }

    // Real-time countdown for timer-based starters (Star-Delta & Stator Resistor)
    LaunchedEffect(simState.timerRemainingSec > 0f, simState.q1Closed, simState.f1Tripped, simState.starterType) {
        while (simState.timerRemainingSec > 0f && simState.q1Closed && !simState.f1Tripped) {
            delay(100L)
            simState = IndustrialCircuitEngine.stepTimer(simState, 0.1f)
        }
    }

    val transition = rememberInfiniteTransition(label = "circuit_anim")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "circuit_phase"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Simulateur Industriel",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Schémas IEC • Démarrages moteurs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("circuit_sim_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { simState = IndustrialCircuitEngine.switchStarter(simState, simState.starterType) },
                        modifier = Modifier.testTag("circuit_sim_reset_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Réinitialiser")
                    }
                },
                windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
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
                    .widthIn(max = 820.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Starter Mode Selector
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(IndustrialStarterType.entries) { starter ->
                            FilterChip(
                                selected = simState.starterType == starter,
                                onClick = { simState = IndustrialCircuitEngine.switchStarter(simState, starter) },
                                label = { Text(starter.shortTitle) },
                                modifier = Modifier.testTag("circuit_mode_${starter.name.lowercase()}")
                            )
                        }
                    }
                }

                // Header Summary
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.ElectricBolt, contentDescription = null)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = simState.starterType.fullTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = simState.starterType.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                if (simState.starterType == IndustrialStarterType.COMPONENTS) {
                    items(IndustrialCircuitEngine.catalog, key = { it.code }) { comp ->
                        ComponentCatalogCard(spec = comp)
                    }
                } else {
                    // View Mode Switch (Power / Control / Both)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SchematicViewMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = viewMode == mode,
                                    onClick = { viewMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }

                    // Live Schematic Canvas Card
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1726))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                // Indicator Lamps Bar (H1 Green, H3 Amber, H2 Red)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PilotLampBadge("H1 Marche", simState.h1RunGreen, Color(0xFF22C55E))
                                    PilotLampBadge(
                                        label = when (simState.starterType) {
                                            IndustrialStarterType.REV_2 -> "H3 Sens 2"
                                            IndustrialStarterType.STAR_DELTA -> "H3 Étoile Y"
                                            IndustrialStarterType.STATOR_RES -> "H3 Résist."
                                            else -> "H3 Veille"
                                        },
                                        active = simState.h3AuxAmber,
                                        color = Color(0xFFF59E0B)
                                    )
                                    PilotLampBadge("H2 Défaut F1", simState.h2FaultRed, Color(0xFFEF4444))
                                }

                                if (viewMode == SchematicViewMode.BOTH || viewMode == SchematicViewMode.POWER) {
                                    Text(
                                        text = "CIRCUIT DE PUISSANCE (L1 / L2 / L3 — 400V 3~)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(225.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF080F1B))
                                    ) {
                                        drawPowerSchematic(state = simState, phase = animPhase)
                                    }
                                }

                                if (viewMode == SchematicViewMode.BOTH) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                if (viewMode == SchematicViewMode.BOTH || viewMode == SchematicViewMode.CONTROL) {
                                    Text(
                                        text = "CIRCUIT DE COMMANDE (24V / 230V AC)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF080F1B))
                                    ) {
                                        drawControlSchematic(state = simState, phase = animPhase)
                                    }
                                }

                                // Live Telemetry Strip
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TelemetryChip(
                                        label = "Sens",
                                        value = when (simState.motorDirection) {
                                            MotorDirection.STOP -> "STOP"
                                            MotorDirection.FORWARD -> "AVANT →"
                                            MotorDirection.REVERSE -> "← ARRIÈRE"
                                        }
                                    )
                                    TelemetryChip(label = "Couplage", value = simState.coupling.label)
                                    TelemetryChip(
                                        label = "Courant",
                                        value = String.format(Locale.US, "%.1f A", simState.currentDrawA)
                                    )
                                    TelemetryChip(label = "Vitesse", value = "${simState.rpm} tr/m")
                                }
                            }
                        }
                    }

                    // Live Event / Teaching Feedback Banner
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (simState.f1Tripped) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = simState.lastEvent,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (simState.f1Tripped) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Timer control for Star-Delta / Stator Resistor
                    if (simState.starterType.usesTimer) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Temporisateur KT1",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (simState.timerRemainingSec > 0f) {
                                                String.format(Locale.US, "Reste %.1f s", simState.timerRemainingSec)
                                            } else {
                                                String.format(Locale.US, "Réglage %.1f s", simState.timerDurationSec)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = simState.timerDurationSec,
                                        onValueChange = { valSec ->
                                            simState = simState.copy(timerDurationSec = valSec)
                                        },
                                        valueRange = 1.5f..6.0f
                                    )
                                }
                            }
                        }
                    }

                    // Interactive Control Desk (Q1, S0, S1, S2, F1)
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Pupitre de commande interactif",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )

                                // Q1 & F1 Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { simState = IndustrialCircuitEngine.toggleQ1(simState) },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (simState.q1Closed) {
                                                Color(0xFFDCFCE7)
                                            } else {
                                                Color(0xFFFEE2E2)
                                            },
                                            contentColor = if (simState.q1Closed) {
                                                Color(0xFF166534)
                                            } else {
                                                Color(0xFF991B1B)
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("circuit_q1_btn")
                                    ) {
                                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (simState.q1Closed) "Q1 Fermé (ON)" else "Q1 Ouvert (OFF)")
                                    }

                                    OutlinedButton(
                                        onClick = { simState = IndustrialCircuitEngine.toggleThermalFaultF1(simState) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("circuit_f1_btn")
                                    ) {
                                        Icon(
                                            Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = if (simState.f1Tripped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (simState.f1Tripped) "Réarmer F1" else "Défaut F1")
                                    }
                                }

                                // S0, S1, (S2) Push-Button Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { simState = IndustrialCircuitEngine.pressStopS0(simState) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFDC2626),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("circuit_s0_btn")
                                    ) {
                                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("S0 Arrêt")
                                    }

                                    Button(
                                        onClick = { simState = IndustrialCircuitEngine.pressStartS1(simState) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF16A34A),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("circuit_s1_btn")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (simState.starterType.hasReverse) "S1 Avant" else "S1 Marche")
                                    }

                                    if (simState.starterType.hasReverse) {
                                        Button(
                                            onClick = { simState = IndustrialCircuitEngine.pressStartS2(simState) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFD97706),
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("circuit_s2_btn")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("S2 Arrière")
                                        }
                                    }
                                }

                                // Live Contactors Status Strip
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ContactorChip("KM1", simState.km1)
                                    if (simState.starterType != IndustrialStarterType.DOL_1) {
                                        ContactorChip(
                                            label = when (simState.starterType) {
                                                IndustrialStarterType.REV_2 -> "KM2 (Sens 2)"
                                                IndustrialStarterType.STAR_DELTA -> "KM2 (Étoile Y)"
                                                IndustrialStarterType.STATOR_RES -> "KM2 (Shunt R)"
                                                else -> "KM2"
                                            },
                                            active = simState.km2
                                        )
                                    }
                                    if (simState.starterType == IndustrialStarterType.STAR_DELTA) {
                                        ContactorChip("KM3 (Triangle Δ)", simState.km3)
                                    }
                                    if (simState.starterType.usesTimer) {
                                        ContactorChip("KT1", simState.timerRemainingSec > 0f)
                                    }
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
private fun PilotLampBadge(label: String, active: Boolean, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(if (active) color else color.copy(alpha = 0.22f))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else Color(0xFF94A3B8),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun TelemetryChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E293B)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
            Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ContactorChip(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) Color(0xFF16A34A).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0xFF22C55E) else Color(0xFF94A3B8))
            )
            Text(
                text = "$label : ${if (active) "FERMÉ" else "OUVERT"}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ComponentCatalogCard(spec: IndustrialComponentSpec) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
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
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0E1726),
                modifier = Modifier.size(64.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    drawMiniIecSymbol(spec.code)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = spec.code,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = spec.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(spec.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(spec.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "Bornes : ${spec.terminals}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun DrawScope.drawPowerSchematic(state: IndustrialCircuitState, phase: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.42f
    val phaseGap = 30.dp.toPx().coerceAtMost(w * 0.08f)
    val xs = floatArrayOf(cx - phaseGap, cx, cx + phaseGap)
    val lColors = listOf(Color(0xFFEF4444), Color(0xFFF59E0B), Color(0xFF38BDF8))
    val dim = Color(0xFF334155)

    // Top 3-phase busbars
    val yTop = 18f
    val yQ1 = h * 0.22f
    val yKmTop = h * 0.40f
    val yKmBot = h * 0.56f
    val yF1 = h * 0.72f
    val yMotor = h * 0.85f

    val q1Live = state.q1Closed
    val motorLive = state.isMotorRunning

    for (i in 0..2) {
        val x = xs[i]
        // Supply to Q1
        drawLine(lColors[i], Offset(x, yTop), Offset(x, yQ1 - 12f), strokeWidth = 3f, cap = StrokeCap.Round)
        // Q1 symbol (closed vertical or angled open switch blade)
        drawSwitchBlade(x, yQ1, state.q1Closed, if (q1Live) lColors[i] else dim)
        // Q1 to KM1
        drawLine(
            color = if (q1Live) lColors[i] else dim,
            start = Offset(x, yQ1 + 12f),
            end = Offset(x, yKmTop - 12f),
            strokeWidth = 2.8f
        )
        // KM1 main pole
        drawSwitchBlade(x, yKmTop, state.km1, if (state.km1 && q1Live) lColors[i] else dim)
        // Between KM and F1
        val midLive = q1Live && (state.km1 || (state.starterType == IndustrialStarterType.REV_2 && state.km2))
        val midColor = if (midLive) {
            if (state.starterType == IndustrialStarterType.REV_2 && state.km2 && i != 1) {
                lColors[2 - i]
            } else lColors[i]
        } else dim
        drawLine(midColor, Offset(x, yKmTop + 12f), Offset(x, yF1 - 14f), strokeWidth = 2.8f)

        // Energy flow pulse when motor running
        if (motorLive) {
            val pulseY = yTop + ((yMotor - yTop) * ((phase + i * 0.15f) % 1f))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 3.2f, center = Offset(x, pulseY))
        }

        // Stator resistor block visual
        if (state.starterType == IndustrialStarterType.STATOR_RES) {
            val rColor = if (state.km2) Color(0xFF475569) else if (state.km1) Color(0xFFF59E0B) else dim
            drawRect(
                color = rColor,
                topLeft = Offset(x - 6f, yKmBot - 16f),
                size = Size(12f, 22f),
                style = Stroke(width = 2.2f)
            )
            if (state.km2) {
                // Shunt bridge indicator around resistor
                drawLine(Color(0xFF22C55E), Offset(x + 9f, yKmBot - 19f), Offset(x + 9f, yKmBot + 9f), strokeWidth = 2f)
            }
        }

        // F1 thermal bilame zig-zag
        val fColor = if (state.f1Tripped) Color(0xFFEF4444) else midColor
        val bilame = Path().apply {
            moveTo(x, yF1 - 14f)
            lineTo(x + 7f, yF1 - 7f)
            lineTo(x - 7f, yF1 + 2f)
            lineTo(x, yF1 + 10f)
        }
        drawPath(bilame, fColor, style = Stroke(width = 2.5f))

        // F1 to Motor
        drawLine(
            color = if (motorLive) midColor else dim,
            start = Offset(x, yF1 + 10f),
            end = Offset(x, yMotor - 24f),
            strokeWidth = 2.8f
        )
    }

    // Phase-reversal crossing branch for 2-way starter (KM2 swaps L1 <-> L3)
    if (state.starterType == IndustrialStarterType.REV_2) {
        val revX = cx + phaseGap * 2.55f
        val branchColor = if (state.km2 && q1Live) Color(0xFFF59E0B) else Color(0xFF475569)
        drawLine(branchColor, Offset(xs[0], yQ1 + 20f), Offset(revX, yQ1 + 20f), strokeWidth = 2f)
        drawLine(branchColor, Offset(revX, yQ1 + 20f), Offset(revX, yKmBot + 8f), strokeWidth = 2f)
        drawSwitchBlade(revX, yKmTop, state.km2, branchColor)
        drawLine(branchColor, Offset(revX, yKmBot + 8f), Offset(xs[2], yKmBot + 8f), strokeWidth = 2f)
    }

    // Star-Delta auxiliary contactors panel on right side
    if (state.starterType == IndustrialStarterType.STAR_DELTA) {
        val boxX = w * 0.68f
        drawRect(
            color = if (state.km2) Color(0xFFF59E0B) else Color(0xFF475569),
            topLeft = Offset(boxX, yKmTop - 16f),
            size = Size(w * 0.25f, 34f),
            style = Stroke(width = 2.4f)
        )
        drawRect(
            color = if (state.km3) Color(0xFF22C55E) else Color(0xFF475569),
            topLeft = Offset(boxX, yKmBot + 4f),
            size = Size(w * 0.25f, 34f),
            style = Stroke(width = 2.4f)
        )
    }

    // Animated 3-phase Motor symbol
    val motorCenter = Offset(cx, yMotor)
    val motorR = 27.dp.toPx().coerceAtMost(h * 0.14f)
    val motorRingColor = when {
        state.f1Tripped -> Color(0xFFEF4444)
        state.motorDirection == MotorDirection.FORWARD -> Color(0xFF22C55E)
        state.motorDirection == MotorDirection.REVERSE -> Color(0xFFF59E0B)
        else -> Color(0xFF64748B)
    }
    drawCircle(color = Color(0xFF111827), radius = motorR, center = motorCenter)
    drawCircle(color = motorRingColor, radius = motorR, center = motorCenter, style = Stroke(width = 3.2f))

    // Spinning rotor bars & directional arrow
    val rotDeg = when (state.motorDirection) {
        MotorDirection.FORWARD -> phase * 360f
        MotorDirection.REVERSE -> -phase * 360f
        MotorDirection.STOP -> 0f
    }
    rotate(degrees = rotDeg, pivot = motorCenter) {
        for (arm in 0 until 4) {
            val rad = Math.toRadians(arm * 90.0)
            val dx = (cos(rad) * (motorR * 0.65f)).toFloat()
            val dy = (sin(rad) * (motorR * 0.65f)).toFloat()
            drawLine(
                color = motorRingColor.copy(alpha = 0.85f),
                start = motorCenter,
                end = Offset(motorCenter.x + dx, motorCenter.y + dy),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }
    drawCircle(color = Color.White, radius = 4f, center = motorCenter)

    // PE Ground wire beside motor
    val peX = cx + phaseGap * 1.45f
    drawLine(Color(0xFF84CC16), Offset(peX, yMotor), Offset(peX + 20f, yMotor), strokeWidth = 2f)
    drawLine(Color(0xFF84CC16), Offset(peX + 20f, yMotor), Offset(peX + 20f, yMotor + 10f), strokeWidth = 2f)
    drawLine(Color(0xFF84CC16), Offset(peX + 10f, yMotor + 10f), Offset(peX + 30f, yMotor + 10f), strokeWidth = 2f)
    drawLine(Color(0xFF84CC16), Offset(peX + 14f, yMotor + 15f), Offset(peX + 26f, yMotor + 15f), strokeWidth = 2f)
}

private fun DrawScope.drawControlSchematic(state: IndustrialCircuitState, phase: Float) {
    val w = size.width
    val h = size.height
    val topY = 20f
    val botY = h - 18f
    val xMain = w * 0.25f
    val xHold = w * 0.45f
    val xRev = w * 0.72f
    val dim = Color(0xFF334155)
    val live = Color(0xFF22C55E)
    val supply = if (state.q1Closed) Color(0xFFEF4444) else dim

    // Top control rail (L) and bottom neutral rail (N)
    drawLine(supply, Offset(20f, topY), Offset(w - 20f, topY), strokeWidth = 2.6f)
    drawLine(Color(0xFF38BDF8), Offset(20f, botY), Offset(w - 20f, botY), strokeWidth = 2.6f)

    // Main branch: F1 (95-96) -> S0 -> S1 -> KM1 coil
    val afterF1 = state.q1Closed && !state.f1Tripped
    val afterS0 = afterF1 && !state.s0Pressed
    val coil1Live = state.km1 && afterS0
    drawLine(supply, Offset(xMain, topY), Offset(xMain, h * 0.24f), strokeWidth = 2.4f)
    drawSwitchBlade(xMain, h * 0.30f, !state.f1Tripped, if (afterF1) live else Color(0xFFEF4444))
    drawLine(if (afterF1) live else dim, Offset(xMain, h * 0.36f), Offset(xMain, h * 0.45f), strokeWidth = 2.4f)
    drawSwitchBlade(xMain, h * 0.51f, !state.s0Pressed, if (afterS0) live else Color(0xFFEF4444))
    drawLine(if (afterS0) live else dim, Offset(xMain, h * 0.57f), Offset(xMain, h * 0.72f), strokeWidth = 2.4f)

    // Coil KM1 rectangle
    drawRect(
        color = if (coil1Live) live else Color(0xFF64748B),
        topLeft = Offset(xMain - 22f, h * 0.72f),
        size = Size(44f, 22f),
        style = Stroke(width = 2.5f)
    )
    drawLine(if (coil1Live) Color(0xFF38BDF8) else dim, Offset(xMain, h * 0.72f + 22f), Offset(xMain, botY), strokeWidth = 2.4f)

    // Auto-maintien KM1 (13-14) parallel branch
    drawLine(if (afterS0) live else dim, Offset(xMain, h * 0.42f), Offset(xHold, h * 0.42f), strokeWidth = 2.2f)
    drawSwitchBlade(xHold, h * 0.51f, state.km1, if (coil1Live) live else dim)
    drawLine(if (coil1Live) live else dim, Offset(xHold, h * 0.58f), Offset(xMain, h * 0.58f), strokeWidth = 2.2f)

    // Secondary branch (KM2 / KM3 / KT1)
    if (state.starterType != IndustrialStarterType.DOL_1) {
        val coil2Live = state.km2 && afterS0
        drawLine(if (afterS0) live else dim, Offset(xHold, h * 0.42f), Offset(xRev, h * 0.42f), strokeWidth = 2.2f)
        drawSwitchBlade(xRev, h * 0.54f, state.km2 || state.km3, if (coil2Live || state.km3) Color(0xFFF59E0B) else dim)
        drawRect(
            color = if (coil2Live) Color(0xFFF59E0B) else if (state.km3) live else Color(0xFF64748B),
            topLeft = Offset(xRev - 22f, h * 0.72f),
            size = Size(44f, 22f),
            style = Stroke(width = 2.5f)
        )
        drawLine(if (coil2Live || state.km3) Color(0xFF38BDF8) else dim, Offset(xRev, h * 0.72f + 22f), Offset(xRev, botY), strokeWidth = 2.4f)

        if (coil2Live || state.km3) {
            val dotY = h * 0.42f + (botY - h * 0.42f) * phase
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 3f, center = Offset(xRev, dotY))
        }
    }

    if (coil1Live) {
        val dotY = topY + (botY - topY) * phase
        drawCircle(Color.White.copy(alpha = 0.9f), radius = 3.2f, center = Offset(xMain, dotY))
    }
}

private fun DrawScope.drawSwitchBlade(x: Float, centerY: Float, closed: Boolean, color: Color) {
    drawCircle(color, radius = 3.5f, center = Offset(x, centerY - 10f))
    drawCircle(color, radius = 3.5f, center = Offset(x, centerY + 10f))
    if (closed) {
        drawLine(color, Offset(x, centerY - 10f), Offset(x, centerY + 10f), strokeWidth = 3f, cap = StrokeCap.Round)
    } else {
        drawLine(color, Offset(x, centerY + 10f), Offset(x - 11f, centerY - 8f), strokeWidth = 3f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawMiniIecSymbol(code: String) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val accent = Color(0xFF38BDF8)
    when {
        code.startsWith("Q") -> {
            drawLine(accent, Offset(cx, 2f), Offset(cx, cy - 10f), 3f)
            drawLine(Color(0xFFF59E0B), Offset(cx, cy + 10f), Offset(cx - 10f, cy - 8f), 3f)
            drawLine(accent, Offset(cx, cy + 10f), Offset(cx, size.height - 2f), 3f)
        }
        code.startsWith("KM") -> {
            drawRect(Color(0xFF22C55E), Offset(cx - 16f, cy - 10f), Size(32f, 20f), style = Stroke(3f))
            drawLine(Color(0xFF22C55E), Offset(cx, 2f), Offset(cx, cy - 10f), 2.5f)
            drawLine(Color(0xFF22C55E), Offset(cx, cy + 10f), Offset(cx, size.height - 2f), 2.5f)
        }
        code.startsWith("F") -> {
            val p = Path().apply {
                moveTo(cx, 2f)
                lineTo(cx, cy - 12f)
                lineTo(cx + 10f, cy - 4f)
                lineTo(cx - 10f, cy + 4f)
                lineTo(cx, cy + 12f)
                lineTo(cx, size.height - 2f)
            }
            drawPath(p, Color(0xFFEF4444), style = Stroke(3f))
        }
        code.startsWith("M") -> {
            drawCircle(Color(0xFF22C55E), radius = size.minDimension * 0.38f, center = Offset(cx, cy), style = Stroke(3f))
            drawLine(Color(0xFF22C55E), Offset(cx - 8f, cy + 7f), Offset(cx - 8f, cy - 7f), 2.5f)
            drawLine(Color(0xFF22C55E), Offset(cx - 8f, cy - 7f), Offset(cx, cy + 2f), 2.5f)
            drawLine(Color(0xFF22C55E), Offset(cx, cy + 2f), Offset(cx + 8f, cy - 7f), 2.5f)
            drawLine(Color(0xFF22C55E), Offset(cx + 8f, cy - 7f), Offset(cx + 8f, cy + 7f), 2.5f)
        }
        code.startsWith("R") -> {
            drawRect(Color(0xFFF59E0B), Offset(cx - 16f, cy - 8f), Size(32f, 16f), style = Stroke(3f))
            drawLine(Color(0xFFF59E0B), Offset(2f, cy), Offset(cx - 16f, cy), 2.5f)
            drawLine(Color(0xFFF59E0B), Offset(cx + 16f, cy), Offset(size.width - 2f, cy), 2.5f)
        }
        else -> {
            drawCircle(accent, radius = size.minDimension * 0.34f, center = Offset(cx, cy), style = Stroke(3f))
            drawLine(accent, Offset(cx - 9f, cy - 9f), Offset(cx + 9f, cy + 9f), 2.5f)
            drawLine(accent, Offset(cx + 9f, cy - 9f), Offset(cx - 9f, cy + 9f), 2.5f)
        }
    }
}
