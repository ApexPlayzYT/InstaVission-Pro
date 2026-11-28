package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val InstaVissionColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color.Black,
    primaryContainer = DeepCardSurface,
    onPrimaryContainer = ElectricCyan,
    secondary = NeonMagenta,
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFF33112A),
    onSecondaryContainer = NeonMagenta,
    tertiary = AzureAccent,
    onTertiary = CrispWhite,
    background = ObsidianBg,
    onBackground = CrispWhite,
    surface = MidnightSurface,
    onSurface = CrispWhite,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SoftSlate,
    outline = SubtleOutline,
    error = CoralError,
    onError = Color.Black
)

private val InstaVissionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun InstaVissionTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = InstaVissionColorScheme,
        typography = Typography,
        shapes = InstaVissionShapes,
        content = content
    )
}
