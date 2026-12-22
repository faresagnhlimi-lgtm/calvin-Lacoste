package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppThemePack
import com.example.data.model.ThemeMode

private fun buildDarkScheme(pack: AppThemePack): ColorScheme = when (pack) {
    AppThemePack.VIOLET_CORE -> darkColorScheme(
        primary = VioletBright,
        onPrimary = Color.White,
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        secondary = DarkSecondary,
        onSecondary = Color(0xFF2B0036),
        secondaryContainer = DarkSecondaryContainer,
        onSecondaryContainer = DarkOnSecondaryContainer,
        tertiary = DarkTertiary,
        onTertiary = Color(0xFF101342),
        background = DarkBackground,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceContainerHigh,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainerLowest = Color(0xFF0A0713),
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkError,
        onError = Color(0xFF3E0012)
    )
    AppThemePack.MIDNIGHT_AURORA -> darkColorScheme(
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF00253A),
        primaryContainer = Color(0xFF0B3D5E),
        onPrimaryContainer = Color(0xFFCDEEFF),
        secondary = Color(0xFF818CF8),
        onSecondary = Color(0xFF101542),
        secondaryContainer = Color(0xFF252D6D),
        onSecondaryContainer = Color(0xFFE0E4FF),
        tertiary = Color(0xFF2DD4BF),
        background = Color(0xFF07111C),
        onBackground = Color(0xFFEBF5FF),
        surface = Color(0xFF0B1624),
        onSurface = Color(0xFFEBF5FF),
        surfaceContainerLow = Color(0xFF101E30),
        surfaceContainer = Color(0xFF15263D),
        surfaceContainerHigh = Color(0xFF1C304B),
        surfaceContainerHighest = Color(0xFF243D5E),
        onSurfaceVariant = Color(0xFF9EB6CE),
        outline = Color(0xFF3B5673),
        outlineVariant = Color(0xFF20354D),
        error = DarkError
    )
    AppThemePack.ROSE_VELVET -> darkColorScheme(
        primary = Color(0xFFF472B6),
        onPrimary = Color(0xFF420022),
        primaryContainer = Color(0xFF6B1540),
        onPrimaryContainer = Color(0xFFFFD9E8),
        secondary = Color(0xFFC084FC),
        onSecondary = Color(0xFF2F0052),
        secondaryContainer = Color(0xFF4B1A73),
        onSecondaryContainer = Color(0xFFF1DCFF),
        tertiary = Color(0xFFFB7185),
        background = Color(0xFF160913),
        onBackground = Color(0xFFFBEFF6),
        surface = Color(0xFF1C0C18),
        onSurface = Color(0xFFFBEFF6),
        surfaceContainerLow = Color(0xFF24101F),
        surfaceContainer = Color(0xFF2D1528),
        surfaceContainerHigh = Color(0xFF381C32),
        surfaceContainerHighest = Color(0xFF45243E),
        onSurfaceVariant = Color(0xFFC8A6BC),
        outline = Color(0xFF6A405B),
        outlineVariant = Color(0xFF412337),
        error = DarkError
    )
    AppThemePack.SOLAR_AMBER -> darkColorScheme(
        primary = Color(0xFFFBBF24),
        onPrimary = Color(0xFF332000),
        primaryContainer = Color(0xFF5C3800),
        onPrimaryContainer = Color(0xFFFFE7AD),
        secondary = Color(0xFFFB923C),
        onSecondary = Color(0xFF381500),
        secondaryContainer = Color(0xFF662A08),
        onSecondaryContainer = Color(0xFFFFDEC7),
        tertiary = Color(0xFFF472B6),
        background = Color(0xFF140D07),
        onBackground = Color(0xFFFBF3EA),
        surface = Color(0xFF1A1109),
        onSurface = Color(0xFFFBF3EA),
        surfaceContainerLow = Color(0xFF22160C),
        surfaceContainer = Color(0xFF2B1C10),
        surfaceContainerHigh = Color(0xFF352416),
        surfaceContainerHighest = Color(0xFF422E1E),
        onSurfaceVariant = Color(0xFFCBB59F),
        outline = Color(0xFF6A513B),
        outlineVariant = Color(0xFF3E2E1E),
        error = DarkError
    )
    AppThemePack.OCEAN_SAPPHIRE -> darkColorScheme(
        primary = Color(0xFF60A5FA),
        onPrimary = Color(0xFF001E4A),
        primaryContainer = Color(0xFF143C78),
        onPrimaryContainer = Color(0xFFD6E6FF),
        secondary = Color(0xFF22D3EE),
        onSecondary = Color(0xFF002B33),
        secondaryContainer = Color(0xFF0C4D5C),
        onSecondaryContainer = Color(0xFFCFF7FF),
        tertiary = Color(0xFF818CF8),
        background = Color(0xFF060E1C),
        onBackground = Color(0xFFEAF2FF),
        surface = Color(0xFF091426),
        onSurface = Color(0xFFEAF2FF),
        surfaceContainerLow = Color(0xFF0F1C33),
        surfaceContainer = Color(0xFF142542),
        surfaceContainerHigh = Color(0xFF1B3054),
        surfaceContainerHighest = Color(0xFF233B66),
        onSurfaceVariant = Color(0xFF9AB2D4),
        outline = Color(0xFF3C5578),
        outlineVariant = Color(0xFF20334F),
        error = DarkError
    )
    AppThemePack.SUNSET_CORAL -> darkColorScheme(
        primary = Color(0xFFFB7185),
        onPrimary = Color(0xFF430014),
        primaryContainer = Color(0xFF6E1A2D),
        onPrimaryContainer = Color(0xFFFFD9DF),
        secondary = Color(0xFFFB923C),
        onSecondary = Color(0xFF3B1400),
        secondaryContainer = Color(0xFF6B2C0A),
        onSecondaryContainer = Color(0xFFFFDEC9),
        tertiary = Color(0xFFFBBF24),
        background = Color(0xFF170B0E),
        onBackground = Color(0xFFFDF0F2),
        surface = Color(0xFF1E0F13),
        onSurface = Color(0xFFFDF0F2),
        surfaceContainerLow = Color(0xFF261318),
        surfaceContainer = Color(0xFF30181F),
        surfaceContainerHigh = Color(0xFF3B1F27),
        surfaceContainerHighest = Color(0xFF472730),
        onSurfaceVariant = Color(0xFFCDA8B0),
        outline = Color(0xFF6B424C),
        outlineVariant = Color(0xFF42252C),
        error = DarkError
    )
    AppThemePack.CRIMSON_NEBULA -> darkColorScheme(
        primary = Color(0xFFF43F5E),
        onPrimary = Color(0xFF40000F),
        primaryContainer = Color(0xFF6D1027),
        onPrimaryContainer = Color(0xFFFFD8DF),
        secondary = Color(0xFFD946EF),
        onSecondary = Color(0xFF370042),
        secondaryContainer = Color(0xFF591469),
        onSecondaryContainer = Color(0xFFF7D6FF),
        tertiary = Color(0xFFA855F7),
        background = Color(0xFF120711),
        onBackground = Color(0xFFFAEEF5),
        surface = Color(0xFF190A17),
        onSurface = Color(0xFFFAEEF5),
        surfaceContainerLow = Color(0xFF210E1F),
        surfaceContainer = Color(0xFF2B1328),
        surfaceContainerHigh = Color(0xFF361933),
        surfaceContainerHighest = Color(0xFF42203E),
        onSurfaceVariant = Color(0xFFC7A1B8),
        outline = Color(0xFF663C55),
        outlineVariant = Color(0xFF3F2134),
        error = DarkError
    )
}

private fun buildLightScheme(pack: AppThemePack): ColorScheme = when (pack) {
    AppThemePack.VIOLET_CORE -> lightColorScheme(
        primary = LightPrimary,
        onPrimary = LightOnPrimary,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        secondary = LightSecondary,
        onSecondary = Color.White,
        secondaryContainer = LightSecondaryContainer,
        onSecondaryContainer = LightOnSecondaryContainer,
        tertiary = LightTertiary,
        onTertiary = Color.White,
        background = LightBackground,
        onBackground = LightOnSurface,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceContainerHigh,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = LightError,
        onError = Color.White
    )
    AppThemePack.MIDNIGHT_AURORA -> lightColorScheme(
        primary = Color(0xFF0284C7),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD6EEFF),
        onPrimaryContainer = Color(0xFF002741),
        secondary = Color(0xFF4F46E5),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0E2FF),
        background = Color(0xFFF2F8FF),
        onBackground = Color(0xFF0E1D2C),
        surface = Color(0xFFF7FBFF),
        onSurface = Color(0xFF0E1D2C),
        surfaceContainerLow = Color(0xFFEAF3FC),
        surfaceContainer = Color(0xFFE0ECF9),
        surfaceContainerHigh = Color(0xFFD5E5F4),
        surfaceContainerHighest = Color(0xFFC8DCF0),
        onSurfaceVariant = Color(0xFF465C73),
        outline = Color(0xFF7289A1),
        outlineVariant = Color(0xFFBFD2E5),
        error = LightError
    )
    AppThemePack.ROSE_VELVET -> lightColorScheme(
        primary = Color(0xFFBE185D),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFD8E8),
        onPrimaryContainer = Color(0xFF3E001C),
        secondary = Color(0xFF7E22CE),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF3E2FF),
        background = Color(0xFFFFF4F9),
        onBackground = Color(0xFF28101C),
        surface = Color(0xFFFFF9FC),
        onSurface = Color(0xFF28101C),
        surfaceContainerLow = Color(0xFFFDEDF5),
        surfaceContainer = Color(0xFFF7E2ED),
        surfaceContainerHigh = Color(0xFFF1D6E4),
        surfaceContainerHighest = Color(0xFFE9C9D9),
        onSurfaceVariant = Color(0xFF6B4759),
        outline = Color(0xFF946E81),
        outlineVariant = Color(0xFFE0C0CF),
        error = LightError
    )
    AppThemePack.SOLAR_AMBER -> lightColorScheme(
        primary = Color(0xFFB45309),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE5B8),
        onPrimaryContainer = Color(0xFF381900),
        secondary = Color(0xFFC2410C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFDFCE),
        background = Color(0xFFFFF8F0),
        onBackground = Color(0xFF26170A),
        surface = Color(0xFFFFFCF7),
        onSurface = Color(0xFF26170A),
        surfaceContainerLow = Color(0xFFFAF0E3),
        surfaceContainer = Color(0xFFF4E6D4),
        surfaceContainerHigh = Color(0xFFECDBC5),
        surfaceContainerHighest = Color(0xFFE3CFB5),
        onSurfaceVariant = Color(0xFF6E5338),
        outline = Color(0xFF97795C),
        outlineVariant = Color(0xFFE0CCB4),
        error = LightError
    )
    AppThemePack.OCEAN_SAPPHIRE -> lightColorScheme(
        primary = Color(0xFF1D4ED8),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD9E6FF),
        onPrimaryContainer = Color(0xFF001A4C),
        secondary = Color(0xFF0891B2),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCFF4FC),
        background = Color(0xFFF3F7FF),
        onBackground = Color(0xFF0D1B30),
        surface = Color(0xFFF7FAFF),
        onSurface = Color(0xFF0D1B30),
        surfaceContainerLow = Color(0xFFEBF2FE),
        surfaceContainer = Color(0xFFE0EBFB),
        surfaceContainerHigh = Color(0xFFD5E3F7),
        surfaceContainerHighest = Color(0xFFC9DAF2),
        onSurfaceVariant = Color(0xFF465B7A),
        outline = Color(0xFF7187A8),
        outlineVariant = Color(0xFFBFCEE5),
        error = LightError
    )
    AppThemePack.SUNSET_CORAL -> lightColorScheme(
        primary = Color(0xFFE11D48),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDCE2),
        onPrimaryContainer = Color(0xFF3F0012),
        secondary = Color(0xFFEA580C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE2D1),
        background = Color(0xFFFFF6F4),
        onBackground = Color(0xFF2B1215),
        surface = Color(0xFFFFFAF9),
        onSurface = Color(0xFF2B1215),
        surfaceContainerLow = Color(0xFFFCEEEF),
        surfaceContainer = Color(0xFFF7E4E6),
        surfaceContainerHigh = Color(0xFFF1D9DC),
        surfaceContainerHighest = Color(0xFFE9CDD1),
        onSurfaceVariant = Color(0xFF6E474C),
        outline = Color(0xFF966E73),
        outlineVariant = Color(0xFFE0BFC3),
        error = LightError
    )
    AppThemePack.CRIMSON_NEBULA -> lightColorScheme(
        primary = Color(0xFFBE123C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFD8DF),
        onPrimaryContainer = Color(0xFF3F0010),
        secondary = Color(0xFFA21CAF),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF9D9FF),
        background = Color(0xFFFFF4F7),
        onBackground = Color(0xFF2A0F1A),
        surface = Color(0xFFFFF9FB),
        onSurface = Color(0xFF2A0F1A),
        surfaceContainerLow = Color(0xFFFCECF2),
        surfaceContainer = Color(0xFFF6E2EB),
        surfaceContainerHigh = Color(0xFFF0D6E2),
        surfaceContainerHighest = Color(0xFFE8CAD8),
        onSurfaceVariant = Color(0xFF6B4555),
        outline = Color(0xFF946C7C),
        outlineVariant = Color(0xFFE0BECB),
        error = LightError
    )
}

private val SpotymeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SpotymeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    themePack: AppThemePack = AppThemePack.VIOLET_CORE,
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) buildDarkScheme(themePack) else buildLightScheme(themePack)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildSpotymeTypography(isArabic),
        shapes = SpotymeShapes,
        content = content
    )
}
