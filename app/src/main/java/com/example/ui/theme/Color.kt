package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Original Spotyme palette — deep obsidian plum & electric violet-orchid gradient
// (Distinct from Spotify green/black)

// Primary Violet Gradient Stops
val VioletCore = Color(0xFF8B5CF6)
val VioletBright = Color(0xFFA855F7)
val OrchidMagenta = Color(0xFFD946EF)
val IndigoDeep = Color(0xFF6366F1)

// Dark Obsidian-Plum Surfaces
val DarkBackground = Color(0xFF0E0A19)
val DarkSurface = Color(0xFF130E22)
val DarkSurfaceContainerLow = Color(0xFF181229)
val DarkSurfaceContainer = Color(0xFF1F1735)
val DarkSurfaceContainerHigh = Color(0xFF281F44)
val DarkSurfaceContainerHighest = Color(0xFF332856)
val DarkOnSurface = Color(0xFFF4F1FA)
val DarkOnSurfaceVariant = Color(0xFFB5A9CC)
val DarkOutline = Color(0xFF473A6B)
val DarkOutlineVariant = Color(0xFF2B2246)
val DarkPrimaryContainer = Color(0xFF3B1F7A)
val DarkOnPrimaryContainer = Color(0xFFECDCFF)
val DarkSecondary = Color(0xFFE879F9)
val DarkSecondaryContainer = Color(0xFF531B62)
val DarkOnSecondaryContainer = Color(0xFFFAD8FF)
val DarkTertiary = Color(0xFF818CF8)
val DarkError = Color(0xFFFF6B8A)

// Light Lavender-Pearl Surfaces
val LightBackground = Color(0xFFF8F5FF)
val LightSurface = Color(0xFFFCF9FF)
val LightSurfaceContainerLow = Color(0xFFF3EDFF)
val LightSurfaceContainer = Color(0xFFECE4FC)
val LightSurfaceContainerHigh = Color(0xFFE3D8F8)
val LightSurfaceContainerHighest = Color(0xFFD8CBF3)
val LightPrimary = Color(0xFF6D28D9)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFEADDFD)
val LightOnPrimaryContainer = Color(0xFF260058)
val LightSecondary = Color(0xFFA21CAF)
val LightSecondaryContainer = Color(0xFFFCE0FF)
val LightOnSecondaryContainer = Color(0xFF3B0043)
val LightTertiary = Color(0xFF4338CA)
val LightOnSurface = Color(0xFF1B142C)
val LightOnSurfaceVariant = Color(0xFF5B4E73)
val LightOutline = Color(0xFF82739E)
val LightOutlineVariant = Color(0xFFD5C8EB)
val LightError = Color(0xFFBA1A47)

// Shared Brand Gradients
val SpotymePrimaryGradient = Brush.linearGradient(
    colors = listOf(IndigoDeep, VioletBright, OrchidMagenta)
)

val SpotymeAccentGradient = Brush.horizontalGradient(
    colors = listOf(VioletCore, OrchidMagenta)
)

val SpotymeDarkHeroBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF2D165E),
        Color(0xFF160E2B),
        DarkBackground
    )
)

val SpotymeLightHeroBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFE3D3FF),
        Color(0xFFF4EEFF),
        LightBackground
    )
)
