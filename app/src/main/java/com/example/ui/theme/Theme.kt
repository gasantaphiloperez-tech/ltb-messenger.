package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppAccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.AppWallpaperStyle
import com.example.data.model.SeasonalEffectMode

enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

data class LtbAppearance(
    val accentPalette: AppAccentPalette = AppAccentPalette.COBALT,
    val fontStyle: AppFontStyle = AppFontStyle.MODERN,
    val wallpaperStyle: AppWallpaperStyle = AppWallpaperStyle.SEASONAL,
    val seasonalEffectMode: SeasonalEffectMode = SeasonalEffectMode.AUTO,
    val animationsEnabled: Boolean = true
)

val LocalLtbAppearance = staticCompositionLocalOf { LtbAppearance() }

fun accentSwatchColor(palette: AppAccentPalette): Color = when (palette) {
    AppAccentPalette.COBALT -> PrimaryLight
    AppAccentPalette.EMERALD -> EmeraldPrimaryLight
    AppAccentPalette.INDIGO -> IndigoPrimaryLight
    AppAccentPalette.ROSE -> RosePrimaryLight
    AppAccentPalette.AMBER -> AmberPrimaryLight
    AppAccentPalette.TEAL -> TealPrimaryLight
    AppAccentPalette.SLATE -> SlatePrimaryLight
}

private val LightColors = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

fun colorSchemeFor(palette: AppAccentPalette, darkTheme: Boolean): ColorScheme {
    val base = if (darkTheme) DarkColors else LightColors
    return when (palette) {
        AppAccentPalette.COBALT -> base
        AppAccentPalette.EMERALD -> if (darkTheme) {
            base.copy(
                primary = EmeraldPrimaryDark,
                onPrimary = EmeraldOnPrimaryDark,
                primaryContainer = EmeraldContainerDark,
                onPrimaryContainer = EmeraldContainerLight
            )
        } else {
            base.copy(
                primary = EmeraldPrimaryLight,
                onPrimary = Color.White,
                primaryContainer = EmeraldContainerLight,
                onPrimaryContainer = EmeraldOnContainerLight
            )
        }
        AppAccentPalette.INDIGO -> if (darkTheme) {
            base.copy(
                primary = IndigoPrimaryDark,
                onPrimary = IndigoOnPrimaryDark,
                primaryContainer = IndigoContainerDark,
                onPrimaryContainer = IndigoContainerLight
            )
        } else {
            base.copy(
                primary = IndigoPrimaryLight,
                onPrimary = Color.White,
                primaryContainer = IndigoContainerLight,
                onPrimaryContainer = IndigoOnContainerLight
            )
        }
        AppAccentPalette.ROSE -> if (darkTheme) {
            base.copy(
                primary = RosePrimaryDark,
                onPrimary = RoseOnPrimaryDark,
                primaryContainer = RoseContainerDark,
                onPrimaryContainer = RoseContainerLight
            )
        } else {
            base.copy(
                primary = RosePrimaryLight,
                onPrimary = Color.White,
                primaryContainer = RoseContainerLight,
                onPrimaryContainer = RoseOnContainerLight
            )
        }
        AppAccentPalette.AMBER -> if (darkTheme) {
            base.copy(
                primary = AmberPrimaryDark,
                onPrimary = AmberOnPrimaryDark,
                primaryContainer = AmberContainerDark,
                onPrimaryContainer = AmberContainerLight
            )
        } else {
            base.copy(
                primary = AmberPrimaryLight,
                onPrimary = Color.White,
                primaryContainer = AmberContainerLight,
                onPrimaryContainer = AmberOnContainerLight
            )
        }
        AppAccentPalette.TEAL -> if (darkTheme) {
            base.copy(
                primary = TealPrimaryDark,
                onPrimary = TealOnPrimaryDark,
                primaryContainer = TealContainerDark,
                onPrimaryContainer = TealContainerLight
            )
        } else {
            base.copy(
                primary = TealPrimaryLight,
                onPrimary = Color.White,
                primaryContainer = TealContainerLight,
                onPrimaryContainer = TealOnContainerLight
            )
        }
        AppAccentPalette.SLATE -> if (darkTheme) {
            base.copy(
                primary = SlatePrimaryDark,
                onPrimary = SlateOnPrimaryDark,
                primaryContainer = SlateContainerDark,
                onPrimaryContainer = SlateContainerLight
            )
        } else {
            base.copy(
                primary = SlatePrimaryLight,
                onPrimary = Color.White,
                primaryContainer = SlateContainerLight,
                onPrimaryContainer = SlateOnContainerLight
            )
        }
    }
}

val LtbShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LtbMessengerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPalette: AppAccentPalette = AppAccentPalette.COBALT,
    fontStyle: AppFontStyle = AppFontStyle.MODERN,
    wallpaperStyle: AppWallpaperStyle = AppWallpaperStyle.SEASONAL,
    seasonalEffectMode: SeasonalEffectMode = SeasonalEffectMode.AUTO,
    animationsEnabled: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> colorSchemeFor(accentPalette, darkTheme)
    }

    val typography = typographyFor(fontStyle)
    val appearance = LtbAppearance(
        accentPalette = accentPalette,
        fontStyle = fontStyle,
        wallpaperStyle = wallpaperStyle,
        seasonalEffectMode = seasonalEffectMode,
        animationsEnabled = animationsEnabled
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalLtbAppearance provides appearance) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = LtbShapes,
            content = content
        )
    }
}

