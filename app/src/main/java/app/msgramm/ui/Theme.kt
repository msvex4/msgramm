package app.msgramm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun MsgrammTheme(accent: Color, content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF00243F),
        primaryContainer = Color(0xFF16507A),
        onPrimaryContainer = Color(0xFFE6F2FF),
        background = Color(0xFF0D1117),
        onBackground = Color(0xFFE6EDF3),
        surface = Color(0xFF111827),
        onSurface = Color(0xFFE6EDF3),
        surfaceVariant = Color(0xFF161E2C),
        onSurfaceVariant = Color(0xFF9AA7B8),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
