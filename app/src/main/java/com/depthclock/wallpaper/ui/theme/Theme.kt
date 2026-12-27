package com.depthclock.wallpaper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AmoledDarkScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF06162B),
    primaryContainer = Color(0xFF172B4D),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF062030),
    background = Color(0xFF07090E),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF101521),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1A2233),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2B354B)
)

@Composable
fun DepthClockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledDarkScheme,
        content = content
    )
}
