package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EdAcademyTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    primaryHex: String = "#21834B",
    secondaryHex: String = "#E8F5EC",
    backgroundHex: String = "#FFFFFF",
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val dynamicPrimary = parseHexColor(primaryHex, EmeraldPrimary)
    val dynamicSecondary = parseHexColor(secondaryHex, MintSecondary)
    val dynamicBg = parseHexColor(backgroundHex, PureWhite)

    val onPrimaryColor = if (dynamicPrimary.luminance() > 0.5f) CharcoalText else Color.White

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = EmeraldDarkModePrimary,
            onPrimary = Color(0xFF0A2415),
            primaryContainer = EmeraldDarkModeSecondary,
            onPrimaryContainer = DarkTextPrimary,
            secondary = SageAccent,
            onSecondary = Color(0xFF0C1E13),
            secondaryContainer = PineNightSurfaceVariant,
            onSecondaryContainer = DarkTextPrimary,
            tertiary = WarmGold,
            onTertiary = Color(0xFF1F1809),
            background = PineNightBg,
            onBackground = DarkTextPrimary,
            surface = PineNightSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = PineNightSurfaceVariant,
            onSurfaceVariant = DarkTextSecondary,
            outline = PineNightBorder,
            outlineVariant = Color(0xFF23342A),
            error = Color(0xFFEF6C6C),
            onError = Color(0xFF2B0B0B),
        )
    } else {
        lightColorScheme(
            primary = dynamicPrimary,
            onPrimary = onPrimaryColor,
            primaryContainer = dynamicSecondary,
            onPrimaryContainer = EmeraldPrimaryDark,
            secondary = SageAccent,
            onSecondary = Color.White,
            secondaryContainer = dynamicSecondary,
            onSecondaryContainer = CharcoalText,
            tertiary = WarmGold,
            onTertiary = Color.White,
            background = dynamicBg,
            onBackground = CharcoalText,
            surface = PureWhite,
            onSurface = CharcoalText,
            surfaceVariant = SoftIvory,
            onSurfaceVariant = MutedSlate,
            outline = LightBorder,
            outlineVariant = Color(0xFFEAF0EC),
            error = StatusError,
            onError = Color.White,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
