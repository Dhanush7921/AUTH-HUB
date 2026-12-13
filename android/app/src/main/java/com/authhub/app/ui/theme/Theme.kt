package com.authhub.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Hub {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF0A0D12)
    val SurfaceHigh = Color(0xFF121821)
    val Outline = Color(0xFF1E2A38)
    val Electric = Color(0xFF2E8BFF)
    val Cyan = Color(0xFF00D1FF)
    val Text = Color(0xFFE8F0FA)
    val Muted = Color(0xFF8C9BB0)
    val Warning = Color(0xFFFF5A6E)
    val Success = Color(0xFF2EE6A6)
}

private val scheme = darkColorScheme(
    primary = Hub.Electric, onPrimary = Color.White, primaryContainer = Color(0xFF0B2A52), onPrimaryContainer = Hub.Text,
    secondary = Hub.Cyan, onSecondary = Color.Black,
    background = Hub.Black, onBackground = Hub.Text,
    surface = Hub.Black, onSurface = Hub.Text, surfaceVariant = Hub.SurfaceHigh, onSurfaceVariant = Hub.Muted,
    surfaceContainer = Hub.Surface, surfaceContainerHigh = Hub.SurfaceHigh, surfaceContainerHighest = Hub.SurfaceHigh,
    surfaceContainerLow = Hub.Surface, surfaceContainerLowest = Hub.Black,
    outline = Hub.Outline, outlineVariant = Hub.Outline, error = Hub.Warning, onError = Color.Black,
)

val CodeStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, letterSpacing = 2.sp)

@Composable
fun AuthHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}
