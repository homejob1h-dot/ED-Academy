package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Ed Academy / Edu Library Signature Palette
val EmeraldPrimary = Color(0xFF21834B)
val EmeraldPrimaryDark = Color(0xFF176036)
val MintSecondary = Color(0xFFE8F5EC)
val SageAccent = Color(0xFF56A376)
val WarmGold = Color(0xFFB8974A)

// Light Surfaces
val PureWhite = Color(0xFFFFFFFF)
val SoftIvory = Color(0xFFF6F9F7)
val LightBorder = Color(0xFFDCE7DF)
val CharcoalText = Color(0xFF1F2933)
val MutedSlate = Color(0xFF5B6B62)

// Dark Surfaces
val PineNightBg = Color(0xFF0E1611)
val PineNightSurface = Color(0xFF15211A)
val PineNightSurfaceVariant = Color(0xFF1F2F25)
val PineNightBorder = Color(0xFF2B4033)
val DarkTextPrimary = Color(0xFFEAF3EC)
val DarkTextSecondary = Color(0xFFA8BDB0)
val EmeraldDarkModePrimary = Color(0xFF5CCB89)
val EmeraldDarkModeSecondary = Color(0xFF1D3B2A)

// Semantic
val StatusSuccess = Color(0xFF1F7A46)
val StatusWarning = Color(0xFFC27B1A)
val StatusError = Color(0xFFC63D3D)

fun parseHexColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val cleaned = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
        if (!cleaned.matches(Regex("^#[0-9A-Fa-f]{6}$"))) fallback
        else Color(android.graphics.Color.parseColor(cleaned))
    } catch (_: Exception) {
        fallback
    }
}
