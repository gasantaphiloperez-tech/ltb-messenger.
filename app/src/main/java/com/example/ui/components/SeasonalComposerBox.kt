package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.EuropeanSeason
import com.example.ui.theme.SeasonAutumnAccentDark
import com.example.ui.theme.SeasonAutumnAccentLight
import com.example.ui.theme.SeasonAutumnPrimaryDark
import com.example.ui.theme.SeasonAutumnPrimaryLight
import com.example.ui.theme.SeasonAutumnSecondaryDark
import com.example.ui.theme.SeasonAutumnSecondaryLight
import com.example.ui.theme.SeasonAutumnTintDark
import com.example.ui.theme.SeasonAutumnTintLight
import com.example.ui.theme.SeasonSpringAccentDark
import com.example.ui.theme.SeasonSpringAccentLight
import com.example.ui.theme.SeasonSpringPrimaryDark
import com.example.ui.theme.SeasonSpringPrimaryLight
import com.example.ui.theme.SeasonSpringSecondaryDark
import com.example.ui.theme.SeasonSpringSecondaryLight
import com.example.ui.theme.SeasonSpringTintDark
import com.example.ui.theme.SeasonSpringTintLight
import com.example.ui.theme.SeasonSummerAccentDark
import com.example.ui.theme.SeasonSummerAccentLight
import com.example.ui.theme.SeasonSummerPrimaryDark
import com.example.ui.theme.SeasonSummerPrimaryLight
import com.example.ui.theme.SeasonSummerSecondaryDark
import com.example.ui.theme.SeasonSummerSecondaryLight
import com.example.ui.theme.SeasonSummerTintDark
import com.example.ui.theme.SeasonSummerTintLight
import com.example.ui.theme.SeasonWinterPrimaryDark
import com.example.ui.theme.SeasonWinterPrimaryLight
import com.example.ui.theme.SeasonWinterSecondaryDark
import com.example.ui.theme.SeasonWinterSecondaryLight
import com.example.ui.theme.SeasonWinterTintDark
import com.example.ui.theme.SeasonWinterTintLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class SeasonalPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val tint: Color,
    val borderColors: List<Color>
)

private data class SeasonParticle(
    val xFrac: Float,
    val phase: Float,
    val speed: Int,
    val swayFreq: Int,
    val swayAmp: Float,
    val spinTurns: Int,
    val baseTilt: Float,
    val sizeDp: Float,
    val alpha: Float,
    val variant: Int
)

private const val PARTICLE_CYCLE_MS = 14_000
private const val SHIMMER_CYCLE_MS = 5_600
private const val TWO_PI = (2.0 * PI).toFloat()

/**
 * Rounded message/prompt composer container with a subtle, seamless seasonal border glow
 * and ambient particles matching the active European season (winter, spring, summer, autumn).
 * When [season] is null, renders a clean static pill with no active animation.
 */
@Composable
fun SeasonalComposerBox(
    season: EuropeanSeason?,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    cornerRadius: Dp = 26.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseContainer = MaterialTheme.colorScheme.surface
    val borderWidth by animateDpAsState(
        targetValue = if (isActive) 2.dp else 1.5.dp,
        animationSpec = tween(220),
        label = "composer_border_width"
    )

    if (season == null) {
        val staticBorder by animateColorAsState(
            targetValue = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
            animationSpec = tween(220),
            label = "composer_static_border"
        )
        Box(
            modifier = modifier
                .clip(shape)
                .background(baseContainer)
                .border(borderWidth, staticBorder, shape),
            content = content
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = remember(season, isDark) { paletteFor(season, isDark) }
    val particles = remember(season) { buildParticles(season) }
    val leafPath = remember { Path() }

    val transition = rememberInfiniteTransition(label = "seasonal_composer_${season.name}")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = PARTICLE_CYCLE_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seasonal_particles"
    )
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_CYCLE_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seasonal_shimmer"
    )

    val borderAlpha = if (isActive) 0.95f else 0.72f
    val tintAlpha = if (isDark) 0.14f else 0.18f

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseContainer)
            .drawWithContent {
                drawContent()
                val strokePx = borderWidth.toPx()
                val inset = strokePx * 0.5f
                val radiusPx = (cornerRadius.toPx() - inset).coerceAtLeast(0f)
                val angle = shimmer * TWO_PI
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val dx = cos(angle) * size.width * 0.55f
                val dy = sin(angle) * size.height * 0.95f
                val borderBrush = Brush.linearGradient(
                    colors = palette.borderColors.map { it.copy(alpha = it.alpha * borderAlpha) },
                    start = Offset(cx - dx, cy - dy),
                    end = Offset(cx + dx, cy + dy)
                )
                drawRoundRect(
                    brush = borderBrush,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = strokePx)
                )
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawSeasonalBackdrop(season, palette, tintAlpha, shimmer)
            drawSeasonalParticles(season, palette, particles, progress, leafPath)
        }
        content()
    }
}

private fun paletteFor(season: EuropeanSeason, isDark: Boolean): SeasonalPalette = when (season) {
    EuropeanSeason.WINTER -> if (isDark) {
        SeasonalPalette(
            primary = SeasonWinterPrimaryDark,
            secondary = SeasonWinterSecondaryDark,
            accent = SeasonWinterTintDark,
            tint = SeasonWinterTintDark,
            borderColors = listOf(
                SeasonWinterTintDark.copy(alpha = 0.45f),
                SeasonWinterSecondaryDark,
                SeasonWinterPrimaryDark,
                SeasonWinterTintDark.copy(alpha = 0.45f)
            )
        )
    } else {
        SeasonalPalette(
            primary = SeasonWinterPrimaryLight,
            secondary = SeasonWinterSecondaryLight,
            accent = SeasonWinterTintLight,
            tint = SeasonWinterTintLight,
            borderColors = listOf(
                SeasonWinterTintLight,
                SeasonWinterSecondaryLight,
                SeasonWinterPrimaryLight,
                SeasonWinterSecondaryLight.copy(alpha = 0.7f)
            )
        )
    }

    EuropeanSeason.SPRING -> if (isDark) {
        SeasonalPalette(
            primary = SeasonSpringPrimaryDark,
            secondary = SeasonSpringSecondaryDark,
            accent = SeasonSpringAccentDark,
            tint = SeasonSpringTintDark,
            borderColors = listOf(
                SeasonSpringAccentDark.copy(alpha = 0.55f),
                SeasonSpringSecondaryDark,
                SeasonSpringPrimaryDark,
                SeasonSpringTintDark.copy(alpha = 0.65f)
            )
        )
    } else {
        SeasonalPalette(
            primary = SeasonSpringPrimaryLight,
            secondary = SeasonSpringSecondaryLight,
            accent = SeasonSpringAccentLight,
            tint = SeasonSpringTintLight,
            borderColors = listOf(
                SeasonSpringAccentLight.copy(alpha = 0.65f),
                SeasonSpringSecondaryLight,
                SeasonSpringPrimaryLight,
                SeasonSpringTintLight
            )
        )
    }

    EuropeanSeason.SUMMER -> if (isDark) {
        SeasonalPalette(
            primary = SeasonSummerPrimaryDark,
            secondary = SeasonSummerSecondaryDark,
            accent = SeasonSummerAccentDark,
            tint = SeasonSummerTintDark,
            borderColors = listOf(
                SeasonSummerAccentDark.copy(alpha = 0.55f),
                SeasonSummerSecondaryDark,
                SeasonSummerPrimaryDark,
                SeasonSummerTintDark.copy(alpha = 0.6f)
            )
        )
    } else {
        SeasonalPalette(
            primary = SeasonSummerPrimaryLight,
            secondary = SeasonSummerSecondaryLight,
            accent = SeasonSummerAccentLight,
            tint = SeasonSummerTintLight,
            borderColors = listOf(
                SeasonSummerAccentLight.copy(alpha = 0.55f),
                SeasonSummerSecondaryLight,
                SeasonSummerPrimaryLight,
                SeasonSummerTintLight
            )
        )
    }

    EuropeanSeason.AUTUMN -> if (isDark) {
        SeasonalPalette(
            primary = SeasonAutumnPrimaryDark,
            secondary = SeasonAutumnSecondaryDark,
            accent = SeasonAutumnAccentDark,
            tint = SeasonAutumnTintDark,
            borderColors = listOf(
                SeasonAutumnAccentDark.copy(alpha = 0.55f),
                SeasonAutumnSecondaryDark,
                SeasonAutumnPrimaryDark,
                SeasonAutumnTintDark.copy(alpha = 0.6f)
            )
        )
    } else {
        SeasonalPalette(
            primary = SeasonAutumnPrimaryLight,
            secondary = SeasonAutumnSecondaryLight,
            accent = SeasonAutumnAccentLight,
            tint = SeasonAutumnTintLight,
            borderColors = listOf(
                SeasonAutumnTintLight,
                SeasonAutumnSecondaryLight,
                SeasonAutumnPrimaryLight,
                SeasonAutumnAccentLight.copy(alpha = 0.65f)
            )
        )
    }
}

private fun buildParticles(season: EuropeanSeason): List<SeasonParticle> {
    val rng = Random(season.ordinal * 7919 + 42)
    val count = when (season) {
        EuropeanSeason.WINTER -> 22
        EuropeanSeason.SPRING -> 16
        EuropeanSeason.SUMMER -> 18
        EuropeanSeason.AUTUMN -> 15
    }
    return List(count) { idx ->
        val slotX = (idx + 0.15f + rng.nextFloat() * 0.7f) / count.toFloat()
        val rawSpin = rng.nextInt(1, 3) * if (rng.nextBoolean()) 1 else -1
        SeasonParticle(
            xFrac = slotX.coerceIn(0.02f, 0.98f),
            phase = rng.nextFloat(),
            speed = rng.nextInt(1, 3),
            swayFreq = rng.nextInt(1, 3),
            swayAmp = when (season) {
                EuropeanSeason.WINTER -> 0.025f + rng.nextFloat() * 0.025f
                EuropeanSeason.SPRING -> 0.035f + rng.nextFloat() * 0.04f
                EuropeanSeason.SUMMER -> 0.015f + rng.nextFloat() * 0.02f
                EuropeanSeason.AUTUMN -> 0.04f + rng.nextFloat() * 0.04f
            },
            spinTurns = rawSpin,
            baseTilt = rng.nextFloat() * 60f - 30f,
            sizeDp = when (season) {
                EuropeanSeason.WINTER -> 2.4f + rng.nextFloat() * 3.8f
                EuropeanSeason.SPRING -> 3.0f + rng.nextFloat() * 3.6f
                EuropeanSeason.SUMMER -> 2.0f + rng.nextFloat() * 3.0f
                EuropeanSeason.AUTUMN -> 3.6f + rng.nextFloat() * 3.8f
            },
            alpha = 0.28f + rng.nextFloat() * 0.36f,
            variant = idx % 3
        )
    }
}

private fun DrawScope.drawSeasonalBackdrop(
    season: EuropeanSeason,
    palette: SeasonalPalette,
    tintAlpha: Float,
    shimmer: Float
) {
    if (size.width <= 0f || size.height <= 0f) return
    val topWash = Brush.verticalGradient(
        colors = listOf(palette.tint.copy(alpha = tintAlpha), Color.Transparent),
        startY = 0f,
        endY = size.height * 0.78f
    )
    drawRect(brush = topWash)

    val glowCenterX = when (season) {
        EuropeanSeason.SUMMER -> size.width * (0.78f + 0.12f * sin(shimmer * TWO_PI))
        else -> size.width * (0.5f + 0.32f * cos(shimmer * TWO_PI))
    }
    val glowRadius = size.width * 0.42f
    val glowAlpha = if (season == EuropeanSeason.SUMMER) tintAlpha * 1.15f else tintAlpha * 0.75f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.secondary.copy(alpha = glowAlpha), Color.Transparent),
            center = Offset(glowCenterX, 0f),
            radius = glowRadius
        ),
        radius = glowRadius,
        center = Offset(glowCenterX, 0f)
    )
}

private fun DrawScope.drawSeasonalParticles(
    season: EuropeanSeason,
    palette: SeasonalPalette,
    particles: List<SeasonParticle>,
    progress: Float,
    leafPath: Path
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val margin = 8.dp.toPx()
    val spanY = h + margin * 2f

    for (p in particles) {
        val rawY = (p.phase + progress * p.speed) % 1f
        val yNorm = if (season == EuropeanSeason.SUMMER) 1f - rawY else rawY
        val edgeFade = (min(yNorm, 1f - yNorm) * 6f).coerceIn(0f, 1f)
        if (edgeFade <= 0.01f) continue

        val sway = sin(TWO_PI * (progress * p.swayFreq + p.phase)) * p.swayAmp
        val x = (p.xFrac + sway).coerceIn(0.01f, 0.99f) * w
        val y = yNorm * spanY - margin
        val r = p.sizeDp.dp.toPx()
        val alpha = p.alpha * edgeFade

        when (season) {
            EuropeanSeason.WINTER -> drawWinterParticle(Offset(x, y), r, alpha, p, progress, palette)
            EuropeanSeason.SPRING -> drawSpringParticle(Offset(x, y), r, alpha, p, progress, palette)
            EuropeanSeason.SUMMER -> drawSummerParticle(Offset(x, y), r, alpha, p, progress, palette)
            EuropeanSeason.AUTUMN -> drawAutumnParticle(Offset(x, y), r, alpha, p, progress, palette, leafPath)
        }
    }
}

private fun DrawScope.drawWinterParticle(
    center: Offset,
    radius: Float,
    alpha: Float,
    p: SeasonParticle,
    progress: Float,
    palette: SeasonalPalette
) {
    when (p.variant) {
        0 -> {
            val angleDeg = p.phase * 360f + progress * 360f * p.spinTurns
            val color = palette.primary.copy(alpha = alpha)
            val stroke = (radius * 0.2f).coerceAtLeast(1f)
            rotate(degrees = angleDeg, pivot = center) {
                for (arm in 0 until 3) {
                    val rad = (arm * 60.0 * PI / 180.0).toFloat()
                    val ax = cos(rad) * radius
                    val ay = sin(rad) * radius
                    drawLine(
                        color = color,
                        start = Offset(center.x - ax, center.y - ay),
                        end = Offset(center.x + ax, center.y + ay),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    if (radius >= 4.dp.toPx()) {
                        val branchDist = radius * 0.58f
                        val branchLen = radius * 0.34f
                        for (dir in listOf(-1f, 1f)) {
                            val bx = center.x + cos(rad) * branchDist * dir
                            val by = center.y + sin(rad) * branchDist * dir
                            for (side in listOf(-0.65f, 0.65f)) {
                                val br = rad + side
                                drawLine(
                                    color = color,
                                    start = Offset(bx, by),
                                    end = Offset(bx + cos(br) * branchLen * dir, by + sin(br) * branchLen * dir),
                                    strokeWidth = stroke * 0.85f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }
        1 -> drawCircle(
            color = palette.secondary.copy(alpha = alpha * 0.9f),
            radius = radius * 0.55f,
            center = center
        )
        else -> {
            drawCircle(
                color = palette.secondary.copy(alpha = alpha * 0.28f),
                radius = radius * 1.1f,
                center = center
            )
            drawCircle(
                color = palette.primary.copy(alpha = alpha * 0.9f),
                radius = radius * 0.45f,
                center = center
            )
        }
    }
}

private fun DrawScope.drawSpringParticle(
    center: Offset,
    radius: Float,
    alpha: Float,
    p: SeasonParticle,
    progress: Float,
    palette: SeasonalPalette
) {
    if (p.variant == 2) {
        drawCircle(
            color = palette.accent.copy(alpha = alpha * 0.7f),
            radius = radius * 0.38f,
            center = center
        )
        return
    }
    val angleDeg = p.baseTilt + sin(TWO_PI * (progress * p.swayFreq + p.phase)) * 45f
    val color = if (p.variant == 0) palette.primary else palette.secondary
    val pw = radius * 1.55f
    val ph = radius * 0.88f
    rotate(degrees = angleDeg, pivot = center) {
        drawOval(
            color = color.copy(alpha = alpha),
            topLeft = Offset(center.x - pw * 0.5f, center.y - ph * 0.5f),
            size = Size(pw, ph)
        )
        drawOval(
            color = Color.White.copy(alpha = alpha * 0.35f),
            topLeft = Offset(center.x - pw * 0.25f, center.y - ph * 0.25f),
            size = Size(pw * 0.42f, ph * 0.35f)
        )
    }
}

private fun DrawScope.drawSummerParticle(
    center: Offset,
    radius: Float,
    alpha: Float,
    p: SeasonParticle,
    progress: Float,
    palette: SeasonalPalette
) {
    val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(TWO_PI * (progress * (p.swayFreq + 1) + p.phase)))
    val effectiveAlpha = alpha * twinkle
    if (p.variant == 2) {
        val color = palette.primary.copy(alpha = effectiveAlpha)
        val stroke = (radius * 0.26f).coerceAtLeast(1f)
        drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), stroke, StrokeCap.Round)
        drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), stroke, StrokeCap.Round)
        drawCircle(palette.secondary.copy(alpha = effectiveAlpha * 0.35f), radius * 0.85f, center)
    } else {
        val halo = if (p.variant == 0) palette.secondary else palette.accent
        drawCircle(halo.copy(alpha = effectiveAlpha * 0.3f), radius * 1.35f, center)
        drawCircle(palette.primary.copy(alpha = effectiveAlpha * 0.95f), radius * 0.48f, center)
    }
}

private fun DrawScope.drawAutumnParticle(
    center: Offset,
    radius: Float,
    alpha: Float,
    p: SeasonParticle,
    progress: Float,
    palette: SeasonalPalette,
    leafPath: Path
) {
    if (p.variant == 2) {
        drawCircle(
            color = palette.secondary.copy(alpha = alpha * 0.72f),
            radius = radius * 0.36f,
            center = center
        )
        return
    }
    val rockDeg = p.baseTilt + sin(TWO_PI * (progress * p.swayFreq + p.phase)) * 40f
    val color = if (p.variant == 0) palette.primary else palette.accent
    val halfW = radius * 0.62f
    val halfH = radius * 1.15f
    leafPath.reset()
    leafPath.moveTo(center.x, center.y - halfH)
    leafPath.quadraticTo(center.x + halfW, center.y - halfH * 0.15f, center.x, center.y + halfH)
    leafPath.quadraticTo(center.x - halfW, center.y - halfH * 0.15f, center.x, center.y - halfH)
    leafPath.close()

    rotate(degrees = rockDeg, pivot = center) {
        drawPath(path = leafPath, color = color.copy(alpha = alpha))
        drawLine(
            color = palette.secondary.copy(alpha = alpha * 0.7f),
            start = Offset(center.x, center.y - halfH * 0.7f),
            end = Offset(center.x, center.y + halfH * 0.95f),
            strokeWidth = (radius * 0.14f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
    }
}
