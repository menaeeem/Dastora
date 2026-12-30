package com.dastora.documentvault

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun AppBackground(appTheme: AppTheme, content: @Composable () -> Unit) {
    val isDark = when (appTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }
    val darkColor = MaterialTheme.colorScheme.background
    val brush = Brush.verticalGradient(
        if (isDark) listOf(darkColor, darkColor)
        else listOf(Color(0xFFEAFCF5), Color(0xFFD3F5E8))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(brush)
    ) {
        if (!isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    Color(0xFF8FE6C6).copy(alpha = 0.55f),
                    105.dp.toPx(),
                    Offset(size.width + 10.dp.toPx(), 40.dp.toPx())
                )
                drawCircle(
                    Color(0xFF7FDCBB).copy(alpha = 0.5f),
                    125.dp.toPx(),
                    Offset(-10.dp.toPx(), size.height + 10.dp.toPx())
                )
                drawCircle(
                    Color(0xFFF9D56E).copy(alpha = 0.45f),
                    34.dp.toPx(),
                    Offset(48.dp.toPx(), size.height * 0.22f)
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content
        )
    }
}