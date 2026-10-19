package com.example.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF00F2FF),         // Bright Electric Cyan / Cool Blue
            onPrimary = Color(0xFF001014),
            primaryContainer = Color(0xFF00B8D4),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFF00F2FF),
            onSecondary = Color(0xFF001014),
            background = Color(0xFF1C1C1E),        // Jarvis Deep Space Background
            onBackground = Color(0xFFE0F7FA),    // Jarvis Main Text Cyan-White
            surface = Color(0xFF10141D),           // Jarvis Dark Surface
            onSurface = Color(0xFFE0F7FA),
            surfaceVariant = Color(0xFF1C232E),  // Jarvis Surface Variant for AI bubbles
            onSurfaceVariant = Color(0xFF78909C), // Jarvis Secondary Text
            error = Color(0xFFFF5252)
        ),
        content = content
    )
}
