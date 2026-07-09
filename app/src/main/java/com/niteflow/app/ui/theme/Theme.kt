package com.niteflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AppColorScheme = darkColorScheme(
    primary = NiteflowAccent,
    background = NiteflowBackground,
    surface = NiteflowSurface,
    secondary = NiteflowSurfaceAlt,
    onPrimary = NiteflowBackground,
    onBackground = androidx.compose.ui.graphics.Color(0xFFF3F1ED),
    onSurface = androidx.compose.ui.graphics.Color(0xFFF3F1ED)
)

@Composable
fun NiteflowTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = Typography,
        content = content
    )
}
