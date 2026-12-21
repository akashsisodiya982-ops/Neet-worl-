package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = OxfordIndigo,
    onPrimary = IvoryBackground,
    primaryContainer = IndigoWash,
    onPrimaryContainer = OnIndigoWash,
    secondary = SurgicalTeal,
    onSecondary = Color.White,
    secondaryContainer = TealMist,
    onSecondaryContainer = OnTealMist,
    tertiary = TrapAmber,
    onTertiary = Color.White,
    tertiaryContainer = AmberCream,
    onTertiaryContainer = OnAmberCream,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = IvoryBackground,
    onSurface = InkPrimary,
    surfaceVariant = ParchmentMid,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ParchmentLowest,
    surfaceContainerLow = ParchmentLow,
    surfaceContainer = ParchmentMid,
    surfaceContainerHigh = ParchmentHigh,
    surfaceContainerHighest = ParchmentHighest,
    outline = InkOutline,
    outlineVariant = InkOutlineVariant,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = OnAlertCrimsonContainer,
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = MidnightBg,
    onBackground = DarkOnSurface,
    surface = MidnightBg,
    onSurface = DarkOnSurface,
    surfaceVariant = MidnightMid,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = MidnightLowest,
    surfaceContainerLow = MidnightLow,
    surfaceContainer = MidnightMid,
    surfaceContainerHigh = MidnightHigh,
    surfaceContainerHighest = MidnightHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = Color.Black,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

val ProfNeetShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ProfNeetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = ProfNeetShapes,
        content = content,
    )
}
