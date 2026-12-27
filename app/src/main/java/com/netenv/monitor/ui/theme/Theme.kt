package com.netenv.monitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF070B14)
val Surface = Color(0xFF101826)
val SurfaceAlt = Color(0xFF162033)
val Stroke = Color(0xFF243149)
val Cyan = Color(0xFF3DDCFF)
val Teal = Color(0xFF2EE6A6)
val Amber = Color(0xFFFFC857)
val Red = Color(0xFFFF6B7A)
val TextPrimary = Color(0xFFE8EEF8)
val TextSecondary = Color(0xFF93A0B8)

private val DarkColors = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF003544),
    secondary = Teal,
    onSecondary = Color(0xFF003828),
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = TextSecondary,
    error = Red,
    outline = Stroke,
)

@Composable
fun NetEnvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content,
    )
}
