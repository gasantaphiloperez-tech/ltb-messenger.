package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium),
    Font(R.font.outfit, FontWeight.SemiBold),
    Font(R.font.outfit, FontWeight.Bold)
)

val PlayfairDisplayFontFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Medium),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold)
)

val LoraFontFamily = FontFamily(
    Font(R.font.lora, FontWeight.Normal),
    Font(R.font.lora, FontWeight.Medium),
    Font(R.font.lora, FontWeight.SemiBold),
    Font(R.font.lora, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

fun typographyFor(fontStyle: com.example.data.model.AppFontStyle): Typography {
    val headingFont: FontFamily
    val bodyFont: FontFamily
    val sizeScale: Float
    when (fontStyle) {
        com.example.data.model.AppFontStyle.MODERN -> {
            headingFont = SpaceGroteskFontFamily
            bodyFont = PlusJakartaFontFamily
            sizeScale = 1f
        }
        com.example.data.model.AppFontStyle.ROUNDED -> {
            headingFont = OutfitFontFamily
            bodyFont = OutfitFontFamily
            sizeScale = 1.02f
        }
        com.example.data.model.AppFontStyle.EDITORIAL -> {
            headingFont = PlayfairDisplayFontFamily
            bodyFont = LoraFontFamily
            sizeScale = 1.0f
        }
        com.example.data.model.AppFontStyle.MINIMAL -> {
            headingFont = InterFontFamily
            bodyFont = InterFontFamily
            sizeScale = 0.99f
        }
        com.example.data.model.AppFontStyle.MONO -> {
            headingFont = JetBrainsMonoFontFamily
            bodyFont = JetBrainsMonoFontFamily
            sizeScale = 0.92f
        }
    }
    return Typography(
        displaySmall = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (32f * sizeScale).sp,
            lineHeight = (38f * sizeScale).sp,
            letterSpacing = (-0.5).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * sizeScale).sp,
            lineHeight = (30f * sizeScale).sp,
            letterSpacing = (-0.25).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * sizeScale).sp,
            lineHeight = (26f * sizeScale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * sizeScale).sp,
            lineHeight = (24f * sizeScale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * sizeScale).sp,
            lineHeight = (22f * sizeScale).sp
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * sizeScale).sp,
            lineHeight = (20f * sizeScale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * sizeScale).sp,
            lineHeight = (22f * sizeScale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * sizeScale).sp,
            lineHeight = (20f * sizeScale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * sizeScale).sp,
            lineHeight = (16f * sizeScale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * sizeScale).sp,
            lineHeight = (18f * sizeScale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * sizeScale).sp,
            lineHeight = (16f * sizeScale).sp
        ),
        labelSmall = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp
        )
    )
}

val LtbTypography: Typography = typographyFor(com.example.data.model.AppFontStyle.MODERN)

