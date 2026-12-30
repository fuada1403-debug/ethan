package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AhonaColorScheme = darkColorScheme(
    primary = CrimsonNeon,
    onPrimary = RoseText,
    primaryContainer = CrimsonDark,
    onPrimaryContainer = CrimsonGlow,
    secondary = CrimsonDeep,
    onSecondary = RoseText,
    secondaryContainer = ObsidianHigh,
    onSecondaryContainer = RoseText,
    tertiary = CrimsonBright,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = RoseText,
    surface = ObsidianSurface,
    onSurface = RoseText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = RoseMuted,
    outline = CrimsonBorder,
    outlineVariant = CrimsonBorderSubtle,
    error = CrimsonGlow,
    onError = VoidBlack
)

val AhonaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AhonaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AhonaColorScheme,
        typography = AhonaTypography,
        shapes = AhonaShapes,
        content = content
    )
}
