package com.remotetoggle.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AmoledColors {
    val Primary = Color(0xFF00E5A0)
    val OnPrimary = Color(0xFF002114)
    val PrimaryContainer = Color(0xFF003824)
    val OnPrimaryContainer = Color(0xFF6EFFC0)
    val Secondary = Color(0xFF94D4B2)
    val OnSecondary = Color(0xFF003824)

    val Background = Color(0xFF000000)
    val OnBackground = Color(0xFFFFFFFF)
    val Surface = Color(0xFF000000)
    val SurfaceCard = Color(0xFF121212)
    val SurfaceContainer = Color(0xFF18181B)
    val SurfaceContainerHigh = Color(0xFF222226)
    val OnSurface = Color(0xFFFFFFFF)
    val OnSurfaceVariant = Color(0xFF9CA3AF)

    val Outline = Color(0xFF3F3F46)
    val OutlineVariant = Color(0xFF242426)

    val Success = Color(0xFF00E5A0)
    val Warning = Color(0xFFFFB020)
    val WarningContainer = Color(0xFF2D2106)
    val Error = Color(0xFFFF4D4F)
    val ErrorContainer = Color(0xFF3B1214)
    val OnErrorContainer = Color(0xFFFFB4AB)
}

private val DarkAmoledColorScheme = darkColorScheme(
    primary = AmoledColors.Primary,
    onPrimary = AmoledColors.OnPrimary,
    primaryContainer = AmoledColors.PrimaryContainer,
    onPrimaryContainer = AmoledColors.OnPrimaryContainer,
    secondary = AmoledColors.Secondary,
    onSecondary = AmoledColors.OnSecondary,
    background = AmoledColors.Background,
    onBackground = AmoledColors.OnBackground,
    surface = AmoledColors.Surface,
    onSurface = AmoledColors.OnSurface,
    surfaceVariant = AmoledColors.SurfaceCard,
    onSurfaceVariant = AmoledColors.OnSurfaceVariant,
    outline = AmoledColors.Outline,
    outlineVariant = AmoledColors.OutlineVariant,
    error = AmoledColors.Error,
    errorContainer = AmoledColors.ErrorContainer,
    onErrorContainer = AmoledColors.OnErrorContainer
)

val RemoteToggleTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
        color = AmoledColors.OnBackground
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
        color = AmoledColors.OnBackground
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = AmoledColors.OnSurface
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = AmoledColors.OnSurfaceVariant
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        color = AmoledColors.OnSurfaceVariant
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = AmoledColors.OnSurfaceVariant
    )
)

@Composable
fun RemoteToggleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkAmoledColorScheme,
        typography = RemoteToggleTypography,
        content = content
    )
}
