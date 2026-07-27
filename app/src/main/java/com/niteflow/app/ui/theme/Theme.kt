package com.niteflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val AppColorScheme = darkColorScheme(
    primary = NiteflowAccent,
    background = NiteflowBackground,
    surface = NiteflowSurface,
    secondary = NiteflowSurfaceAlt,
    onPrimary = NiteflowBackground,
    onBackground = NiteflowTextPrimary,
    onSurface = NiteflowTextPrimary,
    surfaceVariant = NiteflowSurfaceAlt,
    onSurfaceVariant = NiteflowTextSecondary,
    outline = CardBorder,
    outlineVariant = NiteflowDivider,
    error = NiteflowDanger
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NiteflowTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
