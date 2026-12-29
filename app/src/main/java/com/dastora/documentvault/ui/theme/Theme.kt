package com.dastora.documentvault.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.dastora.documentvault.AppTheme

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = ForestGreenLight,
    onPrimaryContainer = Color.White,
    secondary = Golden,
    onSecondary = Color.Black,
    secondaryContainer = Golden,
    onSecondaryContainer = Color(0xFF1F1805),
    tertiary = Mint,
    onTertiary = Color.Black,
    tertiaryContainer = Mint,
    onTertiaryContainer = Color(0xFF0D2D22),
    background = SkyBlue,
    onBackground = ForestGreen,
    surface = CardWhite,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF0F4F8),
    onSurfaceVariant = ForestGreen
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF121212),
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color.White,
    secondary = Golden,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF4D3F1E),
    onSecondaryContainer = Golden,
    tertiary = Mint,
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF234739),
    onTertiaryContainer = Mint,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCCCCCC)
)

@Composable
fun DastoraTheme(
    appTheme: AppTheme = AppTheme.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (appTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
