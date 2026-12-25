package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = OnElectricBlueContainer,
    secondary = DeepNavy,
    onSecondary = PureWhite,
    secondaryContainer = NavyContainer,
    onSecondaryContainer = DeepNavy,
    tertiary = ElectricBlueBright,
    onTertiary = PureWhite,
    background = StudioBackground,
    onBackground = DeepNavy,
    surface = PureWhite,
    onSurface = DeepNavy,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = NavyMuted,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorRed,
)

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlueBright,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlueDark,
    onPrimaryContainer = PureWhite,
    secondary = PureWhite,
    onSecondary = DeepNavy,
    secondaryContainer = NavySlate,
    onSecondaryContainer = PureWhite,
    tertiary = ElectricBlue,
    onTertiary = PureWhite,
    background = DeepNavy,
    onBackground = PureWhite,
    surface = NavySlate,
    onSurface = PureWhite,
    surfaceVariant = NavySlate,
    onSurfaceVariant = StudioOutline,
    outline = NavyMuted,
    outlineVariant = NavySlate,
    error = ErrorRed,
    onError = PureWhite,
)

val AjmeriShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AjmeriEditorTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AjmeriTypography,
        shapes = AjmeriShapes,
        content = content,
    )
}
