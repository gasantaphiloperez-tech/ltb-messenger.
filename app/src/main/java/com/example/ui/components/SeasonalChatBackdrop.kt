package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.model.EuropeanSeason
import com.example.ui.theme.SeasonAutumnAccentDark
import com.example.ui.theme.SeasonAutumnAccentLight
import com.example.ui.theme.SeasonAutumnPrimaryDark
import com.example.ui.theme.SeasonAutumnPrimaryLight
import com.example.ui.theme.SeasonAutumnSecondaryDark
import com.example.ui.theme.SeasonAutumnSecondaryLight
import com.example.ui.theme.SeasonSpringAccentDark
import com.example.ui.theme.SeasonSpringAccentLight
import com.example.ui.theme.SeasonSpringPrimaryDark
import com.example.ui.theme.SeasonSpringPrimaryLight
import com.example.ui.theme.SeasonSpringSecondaryDark
import com.example.ui.theme.SeasonSpringSecondaryLight
import com.example.ui.theme.SeasonSummerAccentDark
import com.example.ui.theme.SeasonSummerAccentLight
import com.example.ui.theme.SeasonSummerPrimaryDark
import com.example.ui.theme.SeasonSummerPrimaryLight
import com.example.ui.theme.SeasonSummerSecondaryDark
import com.example.ui.theme.SeasonSummerSecondaryLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val BACKDROP_SNOW_CYCLE_MS = 22_000
private const val BACKDROP_AURORA_CYCLE_MS = 14_000
private const val BACKDROP_TWO_PI = (2.0 * PI).toFloat()

private data class BackdropFlake(
    val xFrac: Float,
    val phase: Float,
    val speed: Int,
    val swayFreq: Int,
    val swayAmp: Float,
    val radiusFrac: Float,
    val alpha: Float,
    val spinTurns: Int,
    val depthLayer: Int, // 0 = far, 1 = mid, 2 = near crystal
    val variant: Int
)

private data class PineSpec(
    val xFrac: Float,
    val heightFrac: Float,
    val widthFrac: Float,
    val layer: Int // 0 = far hill, 1 = mid hill
)

private data class StarSpec(
    val xFrac: Float,
    val yFrac: Float,
    val radiusPx: Float,
    val phase: Float
)

/**
 * Full-bleed atmospheric seasonal backdrop for chat list and conversation screens.
 * Renders an animated winter landscape (sky gradient, aurora glow, snow-covered hills,
 * frost-dusted pines, and multi-layer falling snow/ice crystals) during European winter,
 * or graceful ambient scenes for spring, summer, and autumn. Plain theme background when null.
 */
@Composable
fun SeasonalChatBackdrop(
    season: EuropeanSeason?,
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    wallpaperStyle: com.example.data.model.AppWallpaperStyle = com.example.ui.theme.LocalLtbAppearance.current.wallpaperStyle,
    animationsEnabled: Boolean = com.example.ui.theme.LocalLtbAppearance.current.animationsEnabled
) {
    val bgColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    if (wallpaperStyle == com.example.data.model.AppWallpaperStyle.MINIMAL ||
        (wallpaperStyle == com.example.data.model.AppWallpaperStyle.SEASONAL && season == null)
    ) {
        Box(modifier = modifier.fillMaxSize().background(bgColor))
        return
    }

    val isDark = bgColor.luminance() < 0.5f
    val activeSeason = season ?: EuropeanSeason.WINTER
    val flakes = remember(activeSeason, subtle) { buildBackdropParticles(activeSeason, subtle) }
    val pines = remember { buildPineSpecs() }
    val stars = remember { buildStars() }
    val hillBackPath = remember { Path() }
    val hillFrontPath = remember { Path() }
    val treePath = remember { Path() }
    val leafPath = remember { Path() }
    val auroraPath = remember { Path() }

    val progress: Float
    val drift: Float
    if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "chat_backdrop_${wallpaperStyle.name}_${activeSeason.name}")
        val animProgress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BACKDROP_SNOW_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "backdrop_progress"
        )
        val animDrift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BACKDROP_AURORA_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "backdrop_drift"
        )
        progress = animProgress
        drift = animDrift
    } else {
        progress = 0.22f
        drift = 0.18f
    }

    val sceneStrength = if (subtle) 0.58f else 1f

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        when (wallpaperStyle) {
            com.example.data.model.AppWallpaperStyle.SEASONAL -> when (activeSeason) {
                EuropeanSeason.WINTER -> drawWinterScene(
                    isDark = isDark,
                    progress = progress,
                    drift = drift,
                    sceneStrength = sceneStrength,
                    flakes = flakes,
                    pines = pines,
                    stars = stars,
                    hillBackPath = hillBackPath,
                    hillFrontPath = hillFrontPath,
                    treePath = treePath,
                    auroraPath = auroraPath
                )
                else -> drawAmbientSeasonScene(
                    season = activeSeason,
                    bgColor = bgColor,
                    isDark = isDark,
                    progress = progress,
                    drift = drift,
                    sceneStrength = sceneStrength,
                    particles = flakes,
                    leafPath = leafPath
                )
            }
            com.example.data.model.AppWallpaperStyle.AURORA -> drawAuroraWallpaper(
                bgColor = bgColor,
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = tertiaryColor,
                isDark = isDark,
                drift = drift,
                sceneStrength = sceneStrength,
                stars = stars,
                auroraPath = auroraPath
            )
            com.example.data.model.AppWallpaperStyle.STARRY_NIGHT -> drawStarryNightWallpaper(
                isDark = isDark,
                drift = drift,
                sceneStrength = sceneStrength,
                stars = stars
            )
            com.example.data.model.AppWallpaperStyle.GEOMETRIC -> drawGeometricWallpaper(
                bgColor = bgColor,
                primary = primaryColor,
                secondary = secondaryColor,
                isDark = isDark,
                sceneStrength = sceneStrength
            )
            com.example.data.model.AppWallpaperStyle.STUDY_GRID -> drawStudyGridWallpaper(
                bgColor = bgColor,
                primary = primaryColor,
                isDark = isDark,
                sceneStrength = sceneStrength
            )
            com.example.data.model.AppWallpaperStyle.SOFT_GRADIENT -> drawSoftGradientWallpaper(
                bgColor = bgColor,
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = tertiaryColor,
                isDark = isDark,
                drift = drift,
                sceneStrength = sceneStrength
            )
            com.example.data.model.AppWallpaperStyle.MINIMAL -> drawRect(color = bgColor)
        }
    }
}

private fun DrawScope.drawAuroraWallpaper(
    bgColor: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    isDark: Boolean,
    drift: Float,
    sceneStrength: Float,
    stars: List<StarSpec>,
    auroraPath: Path
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(Color(0xFF071324), Color(0xFF0B2036), Color(0xFF0E2B3D))
            } else {
                listOf(bgColor, primary.copy(alpha = 0.08f), secondary.copy(alpha = 0.12f))
            }
        )
    )
    if (isDark) {
        for (star in stars) {
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(BACKDROP_TWO_PI * (drift + star.phase)))
            drawCircle(
                color = Color.White.copy(alpha = 0.45f * twinkle * sceneStrength),
                radius = star.radiusPx * density,
                center = Offset(star.xFrac * w, star.yFrac * h)
            )
        }
    }
    val shift = sin(drift * BACKDROP_TWO_PI) * h * 0.05f
    auroraPath.reset()
    auroraPath.moveTo(0f, h * 0.28f + shift)
    auroraPath.cubicTo(w * 0.32f, h * 0.12f - shift, w * 0.65f, h * 0.42f + shift, w, h * 0.18f - shift)
    auroraPath.lineTo(w, h * 0.54f - shift)
    auroraPath.cubicTo(w * 0.64f, h * 0.70f + shift, w * 0.28f, h * 0.34f - shift, 0f, h * 0.50f + shift)
    auroraPath.close()
    drawPath(
        path = auroraPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                primary.copy(alpha = (if (isDark) 0.28f else 0.18f) * sceneStrength),
                secondary.copy(alpha = (if (isDark) 0.34f else 0.20f) * sceneStrength),
                tertiary.copy(alpha = (if (isDark) 0.26f else 0.16f) * sceneStrength)
            )
        )
    )
}

private fun DrawScope.drawStarryNightWallpaper(
    isDark: Boolean,
    drift: Float,
    sceneStrength: Float,
    stars: List<StarSpec>
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(Color(0xFF060B19), Color(0xFF0F1B3B), Color(0xFF1A2852))
            } else {
                listOf(Color(0xFFE3ECFA), Color(0xFFEDF3FC), Color(0xFFF7FAFF))
            }
        )
    )
    val starColor = if (isDark) Color(0xFFEAF4FF) else Color(0xFF476999)
    for (star in stars) {
        val twinkle = 0.28f + 0.72f * (0.5f + 0.5f * sin(BACKDROP_TWO_PI * (drift * 2f + star.phase)))
        drawCircle(
            color = starColor.copy(alpha = (if (isDark) 0.68f else 0.22f) * twinkle * sceneStrength),
            radius = star.radiusPx * density * 1.15f,
            center = Offset(star.xFrac * w, (star.yFrac * 1.8f).coerceAtMost(0.95f) * h)
        )
    }
    val moon = Offset(w * 0.80f, h * 0.16f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                (if (isDark) Color(0xFFFFF8D6) else Color(0xFF93C5FD)).copy(alpha = 0.32f * sceneStrength),
                Color.Transparent
            ),
            center = moon,
            radius = w * 0.35f
        ),
        radius = w * 0.35f,
        center = moon
    )
    drawCircle(
        color = (if (isDark) Color(0xFFFFFBEB) else Color.White).copy(alpha = 0.72f * sceneStrength),
        radius = w * 0.055f,
        center = moon
    )
}

private fun DrawScope.drawGeometricWallpaper(
    bgColor: Color,
    primary: Color,
    secondary: Color,
    isDark: Boolean,
    sceneStrength: Float
) {
    val w = size.width
    val h = size.height
    drawRect(color = bgColor)
    val step = 52.dp.toPx()
    val strokeColor = primary.copy(alpha = (if (isDark) 0.12f else 0.09f) * sceneStrength)
    val accentFill = secondary.copy(alpha = (if (isDark) 0.08f else 0.06f) * sceneStrength)
    var row = 0
    var y = 0f
    while (y < h + step) {
        var col = 0
        var x = if (row % 2 == 0) 0f else step * 0.5f
        while (x < w + step) {
            if ((row + col) % 4 == 0) {
                drawCircle(
                    color = accentFill,
                    radius = step * 0.24f,
                    center = Offset(x, y)
                )
            }
            drawLine(
                color = strokeColor,
                start = Offset(x - step * 0.25f, y),
                end = Offset(x, y - step * 0.25f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = strokeColor,
                start = Offset(x, y - step * 0.25f),
                end = Offset(x + step * 0.25f, y),
                strokeWidth = 1.dp.toPx()
            )
            x += step
            col++
        }
        y += step * 0.85f
        row++
    }
}

private fun DrawScope.drawStudyGridWallpaper(
    bgColor: Color,
    primary: Color,
    isDark: Boolean,
    sceneStrength: Float
) {
    val w = size.width
    val h = size.height
    drawRect(color = if (isDark) bgColor else Color(0xFFFAFBFD))
    val step = 28.dp.toPx()
    val lineColor = primary.copy(alpha = (if (isDark) 0.11f else 0.09f) * sceneStrength)
    val majorColor = primary.copy(alpha = (if (isDark) 0.20f else 0.15f) * sceneStrength)
    var x = 0f
    var xi = 0
    while (x <= w) {
        drawLine(
            color = if (xi % 4 == 0) majorColor else lineColor,
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = if (xi % 4 == 0) 1.2.dp.toPx() else 0.7.dp.toPx()
        )
        x += step
        xi++
    }
    var y = 0f
    var yi = 0
    while (y <= h) {
        drawLine(
            color = if (yi % 4 == 0) majorColor else lineColor,
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = if (yi % 4 == 0) 1.2.dp.toPx() else 0.7.dp.toPx()
        )
        y += step
        yi++
    }
    // Notebook margin line
    drawLine(
        color = Color(0xFFEF4444).copy(alpha = (if (isDark) 0.22f else 0.18f) * sceneStrength),
        start = Offset(34.dp.toPx(), 0f),
        end = Offset(34.dp.toPx(), h),
        strokeWidth = 1.4.dp.toPx()
    )
}

private fun DrawScope.drawSoftGradientWallpaper(
    bgColor: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    isDark: Boolean,
    drift: Float,
    sceneStrength: Float
) {
    val w = size.width
    val h = size.height
    val offset = sin(drift * BACKDROP_TWO_PI) * w * 0.08f
    drawRect(color = bgColor)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = (if (isDark) 0.22f else 0.14f) * sceneStrength),
                secondary.copy(alpha = (if (isDark) 0.16f else 0.10f) * sceneStrength),
                tertiary.copy(alpha = (if (isDark) 0.20f else 0.12f) * sceneStrength)
            ),
            start = Offset(offset, 0f),
            end = Offset(w - offset, h)
        )
    )
}

private fun DrawScope.drawWinterScene(
    isDark: Boolean,
    progress: Float,
    drift: Float,
    sceneStrength: Float,
    flakes: List<BackdropFlake>,
    pines: List<PineSpec>,
    stars: List<StarSpec>,
    hillBackPath: Path,
    hillFrontPath: Path,
    treePath: Path,
    auroraPath: Path
) {
    val w = size.width
    val h = size.height

    // 1. Atmospheric winter sky gradient
    val skyColors = if (isDark) {
        listOf(
            Color(0xFF0A1424),
            Color(0xFF10243C),
            Color(0xFF183652),
            Color(0xFF1D4363)
        )
    } else {
        listOf(
            Color(0xFFD6E9FA),
            Color(0xFFE6F2FC),
            Color(0xFFF2F8FD),
            Color(0xFFFCFEFF)
        )
    }
    drawRect(
        brush = Brush.verticalGradient(colors = skyColors, startY = 0f, endY = h)
    )

    // 2. Soft twinkling winter stars (dark mode) or crisp arctic sun halo (light mode)
    if (isDark) {
        for (star in stars) {
            val twinkle = 0.28f + 0.72f * (0.5f + 0.5f * sin(BACKDROP_TWO_PI * (drift * 2f + star.phase)))
            drawCircle(
                color = Color(0xFFE8F6FF).copy(alpha = 0.52f * twinkle * sceneStrength),
                radius = star.radiusPx * density,
                center = Offset(star.xFrac * w, star.yFrac * h)
            )
        }
        // Subtle moon glow
        val moonCenter = Offset(w * 0.80f, h * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFD7F0FF).copy(alpha = 0.22f * sceneStrength),
                    Color(0xFF81D4FA).copy(alpha = 0.08f * sceneStrength),
                    Color.Transparent
                ),
                center = moonCenter,
                radius = w * 0.34f
            ),
            radius = w * 0.34f,
            center = moonCenter
        )
        drawCircle(
            color = Color(0xFFEDF7FF).copy(alpha = 0.62f * sceneStrength),
            radius = w * 0.048f,
            center = moonCenter
        )
    } else {
        val sunCenter = Offset(w * 0.78f, h * 0.13f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.82f * sceneStrength),
                    Color(0xFFB3E5FC).copy(alpha = 0.28f * sceneStrength),
                    Color.Transparent
                ),
                center = sunCenter,
                radius = w * 0.42f
            ),
            radius = w * 0.42f,
            center = sunCenter
        )
    }

    // 3. Drifting aurora / ice-mist ribbon
    val waveShift = sin(drift * BACKDROP_TWO_PI) * h * 0.03f
    auroraPath.reset()
    auroraPath.moveTo(0f, h * 0.24f + waveShift)
    auroraPath.cubicTo(
        w * 0.28f, h * 0.14f - waveShift * 1.4f,
        w * 0.62f, h * 0.32f + waveShift * 1.2f,
        w, h * 0.20f - waveShift
    )
    auroraPath.lineTo(w, h * 0.44f - waveShift)
    auroraPath.cubicTo(
        w * 0.68f, h * 0.50f + waveShift,
        w * 0.30f, h * 0.30f - waveShift,
        0f, h * 0.40f + waveShift
    )
    auroraPath.close()
    drawPath(
        path = auroraPath,
        brush = Brush.horizontalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF4FC3F7).copy(alpha = 0.05f * sceneStrength),
                    Color(0xFF80DEEA).copy(alpha = 0.13f * sceneStrength),
                    Color(0xFF81D4FA).copy(alpha = 0.06f * sceneStrength),
                    Color(0xFFB3E5FC).copy(alpha = 0.11f * sceneStrength)
                )
            } else {
                listOf(
                    Color(0xFFB3E5FC).copy(alpha = 0.14f * sceneStrength),
                    Color.White.copy(alpha = 0.34f * sceneStrength),
                    Color(0xFF81D4FA).copy(alpha = 0.12f * sceneStrength)
                )
            }
        )
    )

    // 4. Far snow-covered rolling hills
    val farBaseY = h * 0.72f
    hillBackPath.reset()
    hillBackPath.moveTo(0f, h)
    hillBackPath.lineTo(0f, farBaseY)
    hillBackPath.cubicTo(
        w * 0.22f, farBaseY - h * 0.07f,
        w * 0.46f, farBaseY + h * 0.03f,
        w * 0.72f, farBaseY - h * 0.05f
    )
    hillBackPath.cubicTo(
        w * 0.86f, farBaseY - h * 0.08f,
        w * 0.94f, farBaseY - h * 0.02f,
        w, farBaseY - h * 0.04f
    )
    hillBackPath.lineTo(w, h)
    hillBackPath.close()
    drawPath(
        path = hillBackPath,
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF234766).copy(alpha = 0.85f * sceneStrength),
                    Color(0xFF152D42).copy(alpha = 0.96f * sceneStrength)
                )
            } else {
                listOf(
                    Color(0xFFCEE5F7).copy(alpha = 0.76f * sceneStrength),
                    Color(0xFFE4F1FB).copy(alpha = 0.92f * sceneStrength)
                )
            },
            startY = farBaseY - h * 0.08f,
            endY = h
        )
    )

    // Distant pine silhouettes
    val farPineColor = if (isDark) {
        Color(0xFF132A40).copy(alpha = 0.82f * sceneStrength)
    } else {
        Color(0xFF9AC0DC).copy(alpha = 0.45f * sceneStrength)
    }
    val frostCapColor = if (isDark) {
        Color(0xFFD9F1FF).copy(alpha = 0.26f * sceneStrength)
    } else {
        Color.White.copy(alpha = 0.70f * sceneStrength)
    }
    for (pine in pines) {
        if (pine.layer != 0) continue
        val px = pine.xFrac * w
        val py = farBaseY - h * 0.01f
        drawFrostedPine(treePath, px, py, pine.widthFrac * w, pine.heightFrac * h, farPineColor, frostCapColor)
    }

    // 5. Foreground snowbank
    val nearBaseY = h * 0.83f
    hillFrontPath.reset()
    hillFrontPath.moveTo(0f, h)
    hillFrontPath.lineTo(0f, nearBaseY - h * 0.03f)
    hillFrontPath.cubicTo(
        w * 0.30f, nearBaseY + h * 0.04f,
        w * 0.62f, nearBaseY - h * 0.06f,
        w, nearBaseY - h * 0.01f
    )
    hillFrontPath.lineTo(w, h)
    hillFrontPath.close()
    drawPath(
        path = hillFrontPath,
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF2E597A).copy(alpha = 0.88f * sceneStrength),
                    Color(0xFF102233).copy(alpha = 0.98f * sceneStrength)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.92f * sceneStrength),
                    Color(0xFFE1F0FB).copy(alpha = 0.98f * sceneStrength)
                )
            },
            startY = nearBaseY - h * 0.06f,
            endY = h
        )
    )

    // Foreground pines on side margins so chat center stays uncluttered
    val nearPineColor = if (isDark) {
        Color(0xFF0E2133).copy(alpha = 0.90f * sceneStrength)
    } else {
        Color(0xFF7CA7C8).copy(alpha = 0.50f * sceneStrength)
    }
    for (pine in pines) {
        if (pine.layer != 1) continue
        val px = pine.xFrac * w
        val py = nearBaseY + h * 0.01f
        drawFrostedPine(treePath, px, py, pine.widthFrac * w, pine.heightFrac * h, nearPineColor, frostCapColor)
    }

    // 6. Multi-layer parallax falling snowflakes & 6-point ice crystals
    val flakeCore = if (isDark) Color(0xFFF0F9FF) else Color(0xFFFFFFFF)
    val flakeGlow = if (isDark) Color(0xFF81D4FA) else Color(0xFF90CAF9)
    val margin = 20f * density
    val spanY = h + margin * 2f

    for (f in flakes) {
        val yNorm = (f.phase + progress * f.speed) % 1f
        val edgeFade = (min(yNorm, 1f - yNorm) * 8f).coerceIn(0f, 1f)
        if (edgeFade <= 0.01f) continue

        val sway = sin(BACKDROP_TWO_PI * (progress * f.swayFreq + f.phase)) * f.swayAmp
        val x = (f.xFrac + sway).coerceIn(-0.04f, 1.04f) * w
        val y = yNorm * spanY - margin
        val r = f.radiusFrac * density
        val alpha = (f.alpha * edgeFade * sceneStrength).coerceIn(0f, 1f)
        val center = Offset(x, y)

        if (f.depthLayer == 2 && f.variant == 0) {
            val angleDeg = f.phase * 360f + progress * 360f * f.spinTurns
            val stroke = (r * 0.19f).coerceAtLeast(1.1f)
            val color = flakeCore.copy(alpha = alpha * 0.92f)
            rotate(degrees = angleDeg, pivot = center) {
                for (arm in 0 until 3) {
                    val rad = (arm * 60.0 * PI / 180.0).toFloat()
                    val ax = cos(rad) * r
                    val ay = sin(rad) * r
                    drawLine(
                        color = color,
                        start = Offset(x - ax, y - ay),
                        end = Offset(x + ax, y + ay),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    val branchDist = r * 0.56f
                    val branchLen = r * 0.32f
                    for (dir in listOf(-1f, 1f)) {
                        val bx = x + cos(rad) * branchDist * dir
                        val by = y + sin(rad) * branchDist * dir
                        for (side in listOf(-0.68f, 0.68f)) {
                            val br = rad + side
                            drawLine(
                                color = color,
                                start = Offset(bx, by),
                                end = Offset(bx + cos(br) * branchLen * dir, by + sin(br) * branchLen * dir),
                                strokeWidth = stroke * 0.8f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        } else {
            if (f.depthLayer >= 1) {
                drawCircle(
                    color = flakeGlow.copy(alpha = alpha * 0.25f),
                    radius = r * 1.45f,
                    center = center
                )
            }
            drawCircle(
                color = flakeCore.copy(alpha = alpha),
                radius = r * 0.58f,
                center = center
            )
        }
    }

    // 7. Gentle top frost vignette
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                (if (isDark) Color(0xFFB3E5FC) else Color.White).copy(alpha = 0.08f * sceneStrength),
                Color.Transparent
            ),
            startY = 0f,
            endY = h * 0.18f
        ),
        size = Size(w, h * 0.18f)
    )
}

private fun DrawScope.drawFrostedPine(
    path: Path,
    centerX: Float,
    baseY: Float,
    width: Float,
    height: Float,
    treeColor: Color,
    frostColor: Color
) {
    val tiers = 3
    for (t in 0 until tiers) {
        val ratio = t / tiers.toFloat()
        val tierBottom = baseY - height * (ratio * 0.55f)
        val tierTop = baseY - height * (0.48f + ratio * 0.52f)
        val tierHalfW = width * 0.5f * (1f - ratio * 0.28f)

        path.reset()
        path.moveTo(centerX, tierTop)
        path.lineTo(centerX + tierHalfW, tierBottom)
        path.lineTo(centerX - tierHalfW, tierBottom)
        path.close()
        drawPath(path = path, color = treeColor)

        // Subtle snow cap on top third of each pine tier
        path.reset()
        path.moveTo(centerX, tierTop)
        path.lineTo(centerX + tierHalfW * 0.48f, tierTop + (tierBottom - tierTop) * 0.42f)
        path.lineTo(centerX, tierTop + (tierBottom - tierTop) * 0.30f)
        path.lineTo(centerX - tierHalfW * 0.48f, tierTop + (tierBottom - tierTop) * 0.42f)
        path.close()
        drawPath(path = path, color = frostColor)
    }
}

private fun DrawScope.drawAmbientSeasonScene(
    season: EuropeanSeason,
    bgColor: Color,
    isDark: Boolean,
    progress: Float,
    drift: Float,
    sceneStrength: Float,
    particles: List<BackdropFlake>,
    leafPath: Path
) {
    val w = size.width
    val h = size.height
    val (p1, p2, p3) = when (season) {
        EuropeanSeason.SPRING -> if (isDark) {
            Triple(SeasonSpringPrimaryDark, SeasonSpringSecondaryDark, SeasonSpringAccentDark)
        } else {
            Triple(SeasonSpringPrimaryLight, SeasonSpringSecondaryLight, SeasonSpringAccentLight)
        }
        EuropeanSeason.SUMMER -> if (isDark) {
            Triple(SeasonSummerPrimaryDark, SeasonSummerSecondaryDark, SeasonSummerAccentDark)
        } else {
            Triple(SeasonSummerPrimaryLight, SeasonSummerSecondaryLight, SeasonSummerAccentLight)
        }
        else -> if (isDark) {
            Triple(SeasonAutumnPrimaryDark, SeasonAutumnSecondaryDark, SeasonAutumnAccentDark)
        } else {
            Triple(SeasonAutumnPrimaryLight, SeasonAutumnSecondaryLight, SeasonAutumnAccentLight)
        }
    }

    drawRect(color = bgColor)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                p2.copy(alpha = (if (isDark) 0.14f else 0.16f) * sceneStrength),
                p1.copy(alpha = (if (isDark) 0.06f else 0.07f) * sceneStrength),
                Color.Transparent
            )
        )
    )

    val glowX = w * (0.72f + 0.14f * sin(drift * BACKDROP_TWO_PI))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p3.copy(alpha = 0.14f * sceneStrength), Color.Transparent),
            center = Offset(glowX, h * 0.14f),
            radius = w * 0.5f
        ),
        radius = w * 0.5f,
        center = Offset(glowX, h * 0.14f)
    )

    val margin = 16f * density
    val spanY = h + margin * 2f
    for (p in particles) {
        val rawY = (p.phase + progress * p.speed) % 1f
        val yNorm = if (season == EuropeanSeason.SUMMER) 1f - rawY else rawY
        val edgeFade = (min(yNorm, 1f - yNorm) * 6f).coerceIn(0f, 1f)
        if (edgeFade <= 0.01f) continue
        val sway = sin(BACKDROP_TWO_PI * (progress * p.swayFreq + p.phase)) * p.swayAmp
        val x = (p.xFrac + sway).coerceIn(0f, 1f) * w
        val y = yNorm * spanY - margin
        val r = p.radiusFrac * density
        val alpha = p.alpha * edgeFade * sceneStrength
        val center = Offset(x, y)

        if (season == EuropeanSeason.AUTUMN) {
            val angle = p.phase * 120f + sin(BACKDROP_TWO_PI * (progress + p.phase)) * 45f
            leafPath.reset()
            leafPath.moveTo(x, y - r * 1.1f)
            leafPath.quadraticTo(x + r * 0.65f, y, x, y + r * 1.1f)
            leafPath.quadraticTo(x - r * 0.65f, y, x, y - r * 1.1f)
            leafPath.close()
            rotate(angle, pivot = center) {
                drawPath(leafPath, (if (p.variant == 0) p1 else p3).copy(alpha = alpha))
            }
        } else {
            drawCircle(
                color = (if (p.variant == 0) p1 else p2).copy(alpha = alpha),
                radius = r * 0.62f,
                center = center
            )
        }
    }
}

private fun buildBackdropParticles(season: EuropeanSeason, subtle: Boolean): List<BackdropFlake> {
    val rng = Random(season.ordinal * 3571 + if (subtle) 19 else 7)
    val count = when (season) {
        EuropeanSeason.WINTER -> if (subtle) 36 else 56
        EuropeanSeason.SPRING -> if (subtle) 18 else 28
        EuropeanSeason.SUMMER -> if (subtle) 18 else 28
        EuropeanSeason.AUTUMN -> if (subtle) 16 else 26
    }
    return List(count) { idx ->
        val layer = when {
            idx % 6 == 0 -> 2
            idx % 2 == 0 -> 1
            else -> 0
        }
        val radius = when (layer) {
            2 -> 5.2f + rng.nextFloat() * 4.2f
            1 -> 2.8f + rng.nextFloat() * 2.2f
            else -> 1.5f + rng.nextFloat() * 1.5f
        }
        BackdropFlake(
            xFrac = rng.nextFloat(),
            phase = rng.nextFloat(),
            speed = when (layer) {
                2 -> 2 + rng.nextInt(2)
                1 -> 2
                else -> 1
            },
            swayFreq = 1 + rng.nextInt(2),
            swayAmp = 0.02f + rng.nextFloat() * 0.038f,
            radiusFrac = radius,
            alpha = when (layer) {
                2 -> 0.56f + rng.nextFloat() * 0.30f
                1 -> 0.42f + rng.nextFloat() * 0.28f
                else -> 0.25f + rng.nextFloat() * 0.22f
            },
            spinTurns = if (rng.nextBoolean()) 1 else -1,
            depthLayer = layer,
            variant = idx % 3
        )
    }
}

private fun buildPineSpecs(): List<PineSpec> = listOf(
    PineSpec(0.06f, 0.13f, 0.10f, 0),
    PineSpec(0.14f, 0.10f, 0.08f, 0),
    PineSpec(0.24f, 0.09f, 0.07f, 0),
    PineSpec(0.76f, 0.10f, 0.08f, 0),
    PineSpec(0.86f, 0.14f, 0.10f, 0),
    PineSpec(0.95f, 0.11f, 0.08f, 0),
    PineSpec(0.04f, 0.16f, 0.12f, 1),
    PineSpec(0.94f, 0.15f, 0.11f, 1)
)

private fun buildStars(): List<StarSpec> {
    val rng = Random(202612)
    return List(28) {
        StarSpec(
            xFrac = rng.nextFloat(),
            yFrac = rng.nextFloat() * 0.48f,
            radiusPx = 0.8f + rng.nextFloat() * 1.4f,
            phase = rng.nextFloat()
        )
    }
}
