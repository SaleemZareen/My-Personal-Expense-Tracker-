package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MilkyLightColorScheme = lightColorScheme(
    primary = GlassPurpleCore,
    onPrimary = InkOnPurple,
    primaryContainer = GlassPurpleSoft,
    onPrimaryContainer = GlassPurpleDeep,
    secondary = GlassPurpleBright,
    onSecondary = InkOnPurple,
    secondaryContainer = GlassPurpleSoft,
    onSecondaryContainer = GlassPurpleDeep,
    tertiary = IncomeGreen,
    onTertiary = InkOnPurple,
    background = MilkyWhite,
    onBackground = InkPrimary,
    surface = MilkyWhite,
    onSurface = InkPrimary,
    surfaceVariant = WarmMilkyWhite,
    onSurfaceVariant = InkSecondary,
    outline = PearlRim,
    outlineVariant = PearlBorderSubtle,
    error = ExpenseRed,
    onError = InkOnPurple,
    errorContainer = ExpenseRedSoft,
    onErrorContainer = ExpenseRed,
    surfaceContainerLowest = MilkyWhite,
    surfaceContainerLow = MilkyWhite,
    surfaceContainer = WarmMilkyWhite,
    surfaceContainerHigh = WarmMilkyWhite,
    surfaceContainerHighest = SoftWell
)

val FinanceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MyFinanceManagerTheme(
    content: @Composable () -> Unit
) {
    // Strictly defaults to pure milky white light theme per absolute design requirement
    MaterialTheme(
        colorScheme = MilkyLightColorScheme,
        typography = FinanceTypography,
        shapes = FinanceShapes,
        content = content
    )
}
