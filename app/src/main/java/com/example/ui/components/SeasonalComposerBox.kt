package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.EuropeanSeason
import kotlin.math.abs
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

    val animationsEnabled = com.example.ui.theme.LocalLtbAppearance.current.animationsEnabled
    val progress: Float
    val shimmer: Float
    if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "seasonal_composer_${season.name}")
        val animProgress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = PARTICLE_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "seasonal_particles"
        )
        val animShimmer by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = SHIMMER_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "seasonal_shimmer"
        )
        progress = animProgress
        shimmer = animShimmer
    } else {
        progress = 0.25f
        shimmer = 0.35f
    }

    val borderAlpha = if (isActive) 0.95f else 0.78f
    val tintAlpha = if (isDark) 0.14f else 0.18f
    val iceCoverAlpha by animateFloatAsState(
        targetValue = if (season == EuropeanSeason.WINTER && !isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "composer_ice_melt"
    )
    val skaterHeadroom by animateDpAsState(
        targetValue = if (season == EuropeanSeason.WINTER && !isActive) 22.dp else 0.dp,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "composer_skater_headroom"
    )
    val iceClipPath = remember { Path() }
    val iciclePath = remember { Path() }
    val skaters = remember { buildIceSkaters() }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .padding(top = skaterHeadroom)
                .clip(shape)
                .background(baseContainer)
                .drawWithContent {
                    drawContent()
                    val strokePx = borderWidth.toPx()
                    val inset = strokePx * 0.5f
                    val radiusPx = (cornerRadius.toPx() - inset).coerceAtLeast(0f)

                    if (season == EuropeanSeason.WINTER && iceCoverAlpha > 0.01f) {
                        drawFrostedIceOverlay(
                            alpha = iceCoverAlpha,
                            shimmer = shimmer,
                            isDark = isDark,
                            cornerRadiusPx = radiusPx,
                            clipPath = iceClipPath,
                            iciclePath = iciclePath
                        )
                    }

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

        if (season == EuropeanSeason.WINTER && iceCoverAlpha > 0.02f) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .align(Alignment.TopCenter)
            ) {
                drawIceSkatersOnRim(
                    skaters = skaters,
                    progress = progress,
                    alpha = iceCoverAlpha,
                    isDark = isDark
                )
            }
        }
    }
}

private data class MiniIceSkater(
    val minX: Float,
    val maxX: Float,
    val speedCycles: Int,
    val phase: Float,
    val coatColor: Color,
    val beanieColor: Color,
    val scarfColor: Color,
    val scale: Float
)

private fun buildIceSkaters(): List<MiniIceSkater> = listOf(
    MiniIceSkater(
        minX = 0.09f,
        maxX = 0.42f,
        speedCycles = 1,
        phase = 0.05f,
        coatColor = Color(0xFFE05263),
        beanieColor = Color(0xFFB52B3E),
        scarfColor = Color(0xFFFFE082),
        scale = 1.0f
    ),
    MiniIceSkater(
        minX = 0.28f,
        maxX = 0.74f,
        speedCycles = 1,
        phase = 0.48f,
        coatColor = Color(0xFF2B82D9),
        beanieColor = Color(0xFF1A4F8A),
        scarfColor = Color(0xFFFFFFFF),
        scale = 0.94f
    ),
    MiniIceSkater(
        minX = 0.60f,
        maxX = 0.91f,
        speedCycles = 2,
        phase = 0.22f,
        coatColor = Color(0xFF1FA37C),
        beanieColor = Color(0xFF0E6E52),
        scarfColor = Color(0xFFF8BBD0),
        scale = 0.90f
    )
)

/**
 * Draws playful tiny winter characters ice-skating smoothly back and forth
 * across the top frozen rim of the composer pill, leaving delicate skate sparkles.
 */
private fun DrawScope.drawIceSkatersOnRim(
    skaters: List<MiniIceSkater>,
    progress: Float,
    alpha: Float,
    isDark: Boolean
) {
    val w = size.width
    if (w <= 60f) return
    val feetY = size.height - 3.dp.toPx()

    // Soft glistening ice-track sheen right along the top rim
    drawLine(
        color = (if (isDark) Color(0xFFD6F1FF) else Color.White).copy(alpha = 0.72f * alpha),
        start = Offset(w * 0.06f, feetY + 0.8.dp.toPx()),
        end = Offset(w * 0.94f, feetY + 0.8.dp.toPx()),
        strokeWidth = 2.2.dp.toPx(),
        cap = StrokeCap.Round
    )

    val skinColor = Color(0xFFFFDFC4)
    val outlineColor = if (isDark) Color(0xFF0B1F33) else Color(0xFF1E3A5F)
    val bladeColor = if (isDark) Color(0xFFE3F6FF) else Color(0xFF607D8B)

    for (skater in skaters) {
        val raw = (progress * skater.speedCycles + skater.phase) * TWO_PI
        val osc = 0.5f - 0.5f * cos(raw) // smooth ping-pong 0..1..0
        val dir = if (sin(raw) >= 0f) 1f else -1f
        val x = w * (skater.minX + (skater.maxX - skater.minX) * osc)
        val s = skater.scale * 1.dp.toPx()
        val stride = sin(raw * 4f)
        val bob = abs(stride) * 1.3f * s
        val baseY = feetY - bob

        // Ice-shaving sparkle trail behind skates
        val trailColor = (if (isDark) Color(0xFFE1F5FE) else Color(0xFF81D4FA))
        for (i in 1..3) {
            val tx = x - dir * (6f + i * 5.5f) * s
            val ty = feetY - (i % 2) * 2.2f * s
            val tr = (1.6f - i * 0.35f).coerceAtLeast(0.5f) * s
            val ta = (0.72f - i * 0.2f).coerceAtLeast(0.15f) * alpha
            drawCircle(trailColor.copy(alpha = ta), radius = tr, center = Offset(tx, ty))
        }

        // Tiny contact shadow on the ice rim
        drawOval(
            color = outlineColor.copy(alpha = 0.18f * alpha),
            topLeft = Offset(x - 6.5f * s, feetY - 0.6f * s),
            size = Size(13f * s, 2.2f * s)
        )

        val hip = Offset(x, baseY - 6.5f * s)
        val shoulder = Offset(x + dir * 1.8f * s, baseY - 13.0f * s)
        val headCenter = Offset(x + dir * 2.3f * s, baseY - 17.2f * s)

        // Back leg + skate blade
        val backFoot = Offset(x - dir * (2.6f + stride * 2.8f) * s, baseY - 0.8f * s)
        drawLine(
            color = outlineColor.copy(alpha = alpha),
            start = hip,
            end = backFoot,
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = bladeColor.copy(alpha = alpha),
            start = Offset(backFoot.x - dir * 1.8f * s, backFoot.y + 0.7f * s),
            end = Offset(backFoot.x + dir * 3.0f * s, backFoot.y + 0.5f * s),
            strokeWidth = 1.2f * s,
            cap = StrokeCap.Round
        )

        // Front leg + skate blade
        val frontFoot = Offset(x + dir * (2.4f + stride * 2.8f) * s, baseY - 0.8f * s)
        drawLine(
            color = outlineColor.copy(alpha = alpha),
            start = hip,
            end = frontFoot,
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = bladeColor.copy(alpha = alpha),
            start = Offset(frontFoot.x - dir * 1.8f * s, frontFoot.y + 0.7f * s),
            end = Offset(frontFoot.x + dir * 3.2f * s, frontFoot.y + 0.3f * s),
            strokeWidth = 1.2f * s,
            cap = StrokeCap.Round
        )

        // Fluttering scarf tail trailing behind in the breeze
        val scarfWave = sin(raw * 6f) * 1.4f * s
        val scarfStart = Offset(shoulder.x - dir * 0.8f * s, shoulder.y + 0.2f * s)
        val scarfEnd = Offset(shoulder.x - dir * 7.8f * s, shoulder.y + 1.8f * s + scarfWave)
        drawLine(
            color = skater.scarfColor.copy(alpha = 0.96f * alpha),
            start = scarfStart,
            end = scarfEnd,
            strokeWidth = 2.2f * s,
            cap = StrokeCap.Round
        )

        // Cozy winter coat torso
        drawLine(
            color = skater.coatColor.copy(alpha = alpha),
            start = hip,
            end = shoulder,
            strokeWidth = 5.4f * s,
            cap = StrokeCap.Round
        )

        // Scarf neck wrap
        drawLine(
            color = skater.scarfColor.copy(alpha = alpha),
            start = Offset(shoulder.x - 2.6f * s, shoulder.y),
            end = Offset(shoulder.x + 2.6f * s, shoulder.y),
            strokeWidth = 2.1f * s,
            cap = StrokeCap.Round
        )

        // Swinging arms (cute balanced skating pose)
        val armSwing = stride * 2.4f * s
        drawLine(
            color = skater.coatColor.copy(alpha = alpha),
            start = shoulder,
            end = Offset(shoulder.x + dir * 4.8f * s + armSwing, shoulder.y + 2.0f * s),
            strokeWidth = 1.9f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = skater.coatColor.copy(alpha = alpha),
            start = shoulder,
            end = Offset(shoulder.x - dir * 4.6f * s + armSwing, shoulder.y + 2.6f * s),
            strokeWidth = 1.9f * s,
            cap = StrokeCap.Round
        )

        // Head
        drawCircle(
            color = skinColor.copy(alpha = alpha),
            radius = 3.5f * s,
            center = headCenter
        )
        // Tiny cheerful eye & rosy cheek facing skating direction
        drawCircle(
            color = outlineColor.copy(alpha = alpha),
            radius = 0.65f * s,
            center = Offset(headCenter.x + dir * 1.4f * s, headCenter.y - 0.3f * s)
        )
        drawCircle(
            color = Color(0xFFFF8A80).copy(alpha = 0.65f * alpha),
            radius = 0.75f * s,
            center = Offset(headCenter.x + dir * 1.0f * s, headCenter.y + 0.9f * s)
        )

        // Cozy knitted beanie dome
        drawArc(
            color = skater.beanieColor.copy(alpha = alpha),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(headCenter.x - 3.9f * s, headCenter.y - 4.4f * s),
            size = Size(7.8f * s, 5.6f * s)
        )
        // White beanie cuff
        drawLine(
            color = Color.White.copy(alpha = 0.95f * alpha),
            start = Offset(headCenter.x - 3.7f * s, headCenter.y - 1.5f * s),
            end = Offset(headCenter.x + 3.7f * s, headCenter.y - 1.5f * s),
            strokeWidth = 1.5f * s,
            cap = StrokeCap.Round
        )
        // Fluffy pom-pom on top!
        drawCircle(
            color = Color.White.copy(alpha = 0.98f * alpha),
            radius = 1.45f * s,
            center = Offset(headCenter.x - dir * 0.6f * s, headCenter.y - 4.8f * s)
        )
    }
}

/**
 * Draws a translucent frosted glacier-ice sheet over the idle winter composer pill
 * with crystalline corner frost ferns, hanging icicles, a soft top snow rim, and a
 * sweeping specular sheen. Does not intercept touch events, so tapping melts it smoothly.
 */
private fun DrawScope.drawFrostedIceOverlay(
    alpha: Float,
    shimmer: Float,
    isDark: Boolean,
    cornerRadiusPx: Float,
    clipPath: Path,
    iciclePath: Path
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    clipPath.reset()
    clipPath.addRoundRect(
        RoundRect(
            left = 0f,
            top = 0f,
            right = w,
            bottom = h,
            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
        )
    )

    clipPath(clipPath) {
        // 1. Translucent frosted glacier pane
        val baseFrostTop = if (isDark) Color(0xFFD6F1FF) else Color(0xFFFFFFFF)
        val baseFrostMid = if (isDark) Color(0xFF9AD9F7) else Color(0xFFE3F4FD)
        val baseFrostBot = if (isDark) Color(0xFF5FB8E6) else Color(0xFFC4E6FA)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    baseFrostTop.copy(alpha = (if (isDark) 0.34f else 0.48f) * alpha),
                    baseFrostMid.copy(alpha = (if (isDark) 0.24f else 0.38f) * alpha),
                    baseFrostBot.copy(alpha = (if (isDark) 0.28f else 0.42f) * alpha)
                )
            )
        )

        // 2. Sweeping crystalline diagonal specular sheen
        val sweepPos = (shimmer * 1.6f - 0.3f) * w
        val bandW = w * 0.28f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = (if (isDark) 0.36f else 0.56f) * alpha),
                    Color.Transparent
                ),
                start = Offset(sweepPos - bandW, 0f),
                end = Offset(sweepPos + bandW, h)
            )
        )

        // 3. Soft snow-drift cap resting across top inner rim
        val snowColor = Color.White.copy(alpha = (if (isDark) 0.46f else 0.72f) * alpha)
        iciclePath.reset()
        iciclePath.moveTo(0f, 0f)
        iciclePath.lineTo(w, 0f)
        iciclePath.lineTo(w, h * 0.14f)
        iciclePath.cubicTo(w * 0.80f, h * 0.20f, w * 0.65f, h * 0.08f, w * 0.48f, h * 0.16f)
        iciclePath.cubicTo(w * 0.30f, h * 0.24f, w * 0.14f, h * 0.09f, 0f, h * 0.16f)
        iciclePath.close()
        drawPath(path = iciclePath, color = snowColor)

        // 4. Delicate glinting icicles hanging from the upper border
        val icicleColor = (if (isDark) Color(0xFFE3F6FF) else Color(0xFFB3E5FC))
            .copy(alpha = (if (isDark) 0.58f else 0.68f) * alpha)
        val icicleHighlight = Color.White.copy(alpha = 0.75f * alpha)
        val icicleXFracs = floatArrayOf(0.11f, 0.18f, 0.32f, 0.47f, 0.63f, 0.77f, 0.88f)
        val icicleLengths = floatArrayOf(0.24f, 0.34f, 0.20f, 0.28f, 0.19f, 0.31f, 0.22f)
        for (i in icicleXFracs.indices) {
            val ix = w * icicleXFracs[i]
            val halfW = (2.8f + (i % 2) * 1.3f).dp.toPx()
            val len = h * icicleLengths[i]
            iciclePath.reset()
            iciclePath.moveTo(ix - halfW, 0f)
            iciclePath.lineTo(ix + halfW, 0f)
            iciclePath.lineTo(ix, len)
            iciclePath.close()
            drawPath(path = iciclePath, color = icicleColor)
            drawLine(
                color = icicleHighlight,
                start = Offset(ix - halfW * 0.35f, 2f),
                end = Offset(ix, len * 0.88f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // 5. Branching frost-fern crystals spreading inward from all four corners
        val fernColor = Color.White.copy(alpha = (if (isDark) 0.60f else 0.82f) * alpha)
        val fernSize = (h * 0.44f).coerceAtMost(32.dp.toPx())
        drawFrostCorner(Offset(6.dp.toPx(), 6.dp.toPx()), 35f, fernSize, fernColor)
        drawFrostCorner(Offset(w - 6.dp.toPx(), 6.dp.toPx()), 145f, fernSize, fernColor)
        drawFrostCorner(Offset(6.dp.toPx(), h - 6.dp.toPx()), -35f, fernSize, fernColor)
        drawFrostCorner(Offset(w - 6.dp.toPx(), h - 6.dp.toPx()), -145f, fernSize, fernColor)

        // 6. Inner ice-edge frost glow
        drawRoundRect(
            color = Color.White.copy(alpha = (if (isDark) 0.42f else 0.72f) * alpha),
            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
            size = Size((w - 4.dp.toPx()).coerceAtLeast(0f), (h - 4.dp.toPx()).coerceAtLeast(0f)),
            cornerRadius = CornerRadius((cornerRadiusPx - 2.dp.toPx()).coerceAtLeast(0f)),
            style = Stroke(width = 1.2.dp.toPx())
        )
    }
}

private fun DrawScope.drawFrostCorner(
    origin: Offset,
    baseAngleDeg: Float,
    length: Float,
    color: Color
) {
    val rad = baseAngleDeg * PI.toFloat() / 180f
    val stroke = 1.1.dp.toPx()
    val endX = origin.x + cos(rad) * length
    val endY = origin.y + sin(rad) * length
    drawLine(color, origin, Offset(endX, endY), stroke, StrokeCap.Round)

    val steps = floatArrayOf(0.35f, 0.62f, 0.84f)
    for (t in steps) {
        val bx = origin.x + cos(rad) * (length * t)
        val by = origin.y + sin(rad) * (length * t)
        val branchLen = length * (0.42f - t * 0.16f)
        for (side in floatArrayOf(-0.62f, 0.62f)) {
            val br = rad + side
            drawLine(
                color = color.copy(alpha = color.alpha * 0.85f),
                start = Offset(bx, by),
                end = Offset(bx + cos(br) * branchLen, by + sin(br) * branchLen),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round
            )
        }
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
