package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VseDarkColorScheme =
  darkColorScheme(
    primary = NavyAccent,
    onPrimary = TextPrimary,
    secondary = HighlightBlue,
    onSecondary = StudioBackground,
    background = StudioBackground,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
  )

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = VseDarkColorScheme, typography = Typography, content = content)
}
