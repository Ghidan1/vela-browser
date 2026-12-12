package com.ahmed.vela.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.vela.data.ThemeMode

/**
 * Vela design tokens (Ember spec). Every color in the app comes from
 * here or from MaterialTheme.colorScheme — no hardcoded hex in screens.
 */
object VelaColors {
    // Dark
    val DarkBackground = Color(0xFF0B0F14)
    val DarkSurface = Color(0xFF121A22)
    val DarkSurfaceVariant = Color(0xFF1C2733)
    val DarkSurfaceContainer = Color(0xFF18222E)
    val DarkPrimary = Color(0xFF5EEAD4)
    val DarkOnSurface = Color(0xFFEDF3F7)
    val DarkOnSurfaceVariant = Color(0xFF9AB0C0)
    val DarkOutline = Color(0xFF2A3A4A)
    val DarkError = Color(0xFFFF6B6B)
    val Success = Color(0xFF34D399)
    val OnPrimary = Color(0xFF04211D)
    val PrivatePurple = Color(0xFF3B2F63)
    val PrivatePurpleLight = Color(0xFF8B7FD4)

    // Light
    val LightBackground = Color(0xFFF6F8FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFE8EEF2)
    val LightPrimary = Color(0xFF0F766E)
    val LightOnSurface = Color(0xFF0F172A)
    val LightOnSurfaceVariant = Color(0xFF5B6B7A)
    val LightOutline = Color(0xFFD3DEE6)
    val LightError = Color(0xFFDC2626)
}

/** Extra semantic colors that Material3 has no slot for. */
data class VelaExtraColors(
    val success: Color,
    val privateContainer: Color,
    val privateContent: Color
)

val LocalVelaExtraColors = staticCompositionLocalOf {
    VelaExtraColors(
        success = VelaColors.Success,
        privateContainer = VelaColors.PrivatePurple,
        privateContent = Color.White
    )
}

private val DarkScheme = darkColorScheme(
    primary = VelaColors.DarkPrimary,
    onPrimary = VelaColors.OnPrimary,
    background = VelaColors.DarkBackground,
    onBackground = VelaColors.DarkOnSurface,
    surface = VelaColors.DarkSurface,
    onSurface = VelaColors.DarkOnSurface,
    surfaceVariant = VelaColors.DarkSurfaceVariant,
    onSurfaceVariant = VelaColors.DarkOnSurfaceVariant,
    surfaceContainer = VelaColors.DarkSurfaceContainer,
    surfaceContainerHigh = VelaColors.DarkSurfaceVariant,
    surfaceContainerHighest = VelaColors.DarkSurfaceVariant,
    outline = VelaColors.DarkOutline,
    outlineVariant = VelaColors.DarkOutline,
    error = VelaColors.DarkError,
    onError = Color(0xFF2B0A0A)
)

private val LightScheme = lightColorScheme(
    primary = VelaColors.LightPrimary,
    onPrimary = Color.White,
    background = VelaColors.LightBackground,
    onBackground = VelaColors.LightOnSurface,
    surface = VelaColors.LightSurface,
    onSurface = VelaColors.LightOnSurface,
    surfaceVariant = VelaColors.LightSurfaceVariant,
    onSurfaceVariant = VelaColors.LightOnSurfaceVariant,
    surfaceContainer = VelaColors.LightSurface,
    surfaceContainerHigh = VelaColors.LightSurfaceVariant,
    surfaceContainerHighest = VelaColors.LightSurfaceVariant,
    outline = VelaColors.LightOutline,
    outlineVariant = VelaColors.LightOutline,
    error = VelaColors.LightError,
    onError = Color.White
)

/**
 * System font family with careful weights (bundling IBM Plex Sans Arabic
 * + Inter would add ~1 MB and needs font files we cannot fetch in CI;
 * Android's system Arabic font is clean and scales correctly).
 * Sizes follow the spec and survive 1.3x font scale.
 */
private val VelaTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

private val VelaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VelaTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val extra = if (dark) {
        VelaExtraColors(
            success = VelaColors.Success,
            privateContainer = VelaColors.PrivatePurple,
            privateContent = Color.White
        )
    } else {
        VelaExtraColors(
            success = Color(0xFF059669),
            privateContainer = VelaColors.PrivatePurpleLight,
            privateContent = Color.White
        )
    }
    CompositionLocalProvider(LocalVelaExtraColors provides extra) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = VelaTypography,
            shapes = VelaShapes,
            content = content
        )
    }
}
