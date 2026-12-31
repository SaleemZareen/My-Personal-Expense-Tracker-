package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeOption(val id: String, val label: String, val isDark: Boolean, val previewSwatch: Color, val previewBg: Color) {
    PEARL_WHITE("PEARL_WHITE", "Pearl White", false, Color(0xFF5E569E), Color(0xFFF6F7FA)),
    OCEAN_BLUE("OCEAN_BLUE", "Ocean Blue", false, Color(0xFF0D64B0), Color(0xFFEAF3FC)),
    EMERALD("EMERALD", "Emerald", false, Color(0xFF157A57), Color(0xFFE8F5EE)),
    WARM_SAND("WARM_SAND", "Warm Sand", false, Color(0xFFB45309), Color(0xFFF9EFE2)),
    MIDNIGHT("MIDNIGHT", "Midnight", true, Color(0xFF8393FF), Color(0xFF111827));

    companion object {
        fun fromId(id: String): AppThemeOption =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PEARL_WHITE
    }
}

data class AppThemePalette(
    val id: String,
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val cardTop: Color,
    val cardMid: Color,
    val cardBottom: Color,
    val cardRimTop: Color,
    val cardRimBottom: Color,
    val accent: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val divider: Color,
    val wellBg: Color,
    val wellBorder: Color,
    val colorScheme: ColorScheme
)

private val PearlWhitePalette = AppThemePalette(
    id = AppThemeOption.PEARL_WHITE.id,
    isDark = false,
    canvasTop = CanvasPearlTop,
    canvasBottom = CanvasPearlBottom,
    cardTop = Color(0xFFFFFFFF),
    cardMid = Color(0xFFFCFDFF),
    cardBottom = Color(0xFFF4F6FA),
    cardRimTop = Color.White,
    cardRimBottom = Color(0xFFD8DDE8),
    accent = GlassPurpleCore,
    accentDeep = GlassPurpleDeep,
    accentSoft = GlassPurpleSoft,
    inkPrimary = InkPrimary,
    inkSecondary = InkSecondary,
    inkMuted = InkMuted,
    divider = PearlBorderSubtle,
    wellBg = SoftWell,
    wellBorder = SoftWellBorder,
    colorScheme = lightColorScheme(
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
)

private val OceanBluePalette = AppThemePalette(
    id = AppThemeOption.OCEAN_BLUE.id,
    isDark = false,
    canvasTop = Color(0xFFF4F9FF),
    canvasBottom = Color(0xFFE4EFFA),
    cardTop = Color(0xFFFFFFFF),
    cardMid = Color(0xFFF9FCFF),
    cardBottom = Color(0xFFEEF5FD),
    cardRimTop = Color.White,
    cardRimBottom = Color(0xFFC5DAF0),
    accent = Color(0xFF0D64B0),
    accentDeep = Color(0xFF08427A),
    accentSoft = Color(0xFFE2F0FC),
    inkPrimary = Color(0xFF0F2744),
    inkSecondary = Color(0xFF3E5673),
    inkMuted = Color(0xFF6B819B),
    divider = Color(0xFFD5E4F4),
    wellBg = Color(0xFFEBF3FC),
    wellBorder = Color(0xFFCCE0F5),
    colorScheme = lightColorScheme(
        primary = Color(0xFF0D64B0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2F0FC),
        onPrimaryContainer = Color(0xFF08427A),
        secondary = Color(0xFF2B82C9),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2F0FC),
        onSecondaryContainer = Color(0xFF08427A),
        tertiary = Color(0xFF0F766E),
        onTertiary = Color.White,
        background = Color(0xFFF4F9FF),
        onBackground = Color(0xFF0F2744),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F2744),
        surfaceVariant = Color(0xFFEEF5FD),
        onSurfaceVariant = Color(0xFF3E5673),
        outline = Color(0xFFC5DAF0),
        outlineVariant = Color(0xFFD5E4F4),
        error = ExpenseRed,
        onError = Color.White,
        errorContainer = ExpenseRedSoft,
        onErrorContainer = ExpenseRed,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF8FBFF),
        surfaceContainer = Color(0xFFEEF5FD),
        surfaceContainerHigh = Color(0xFFE6F0FB),
        surfaceContainerHighest = Color(0xFFDDEAF9)
    )
)

private val EmeraldPalette = AppThemePalette(
    id = AppThemeOption.EMERALD.id,
    isDark = false,
    canvasTop = Color(0xFFF2FAF6),
    canvasBottom = Color(0xFFE2F2EA),
    cardTop = Color(0xFFFFFFFF),
    cardMid = Color(0xFFF8FCFA),
    cardBottom = Color(0xFFECF6F1),
    cardRimTop = Color.White,
    cardRimBottom = Color(0xFFC1DFD1),
    accent = Color(0xFF157A57),
    accentDeep = Color(0xFF0D523A),
    accentSoft = Color(0xFFDFF4EB),
    inkPrimary = Color(0xFF0F2B21),
    inkSecondary = Color(0xFF39594D),
    inkMuted = Color(0xFF668377),
    divider = Color(0xFFCFE6DB),
    wellBg = Color(0xFFE9F4EE),
    wellBorder = Color(0xFFC7E2D5),
    colorScheme = lightColorScheme(
        primary = Color(0xFF157A57),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDFF4EB),
        onPrimaryContainer = Color(0xFF0D523A),
        secondary = Color(0xFF2B9A74),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDFF4EB),
        onSecondaryContainer = Color(0xFF0D523A),
        tertiary = Color(0xFF0D64B0),
        onTertiary = Color.White,
        background = Color(0xFFF2FAF6),
        onBackground = Color(0xFF0F2B21),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F2B21),
        surfaceVariant = Color(0xFFECF6F1),
        onSurfaceVariant = Color(0xFF39594D),
        outline = Color(0xFFC1DFD1),
        outlineVariant = Color(0xFFCFE6DB),
        error = ExpenseRed,
        onError = Color.White,
        errorContainer = ExpenseRedSoft,
        onErrorContainer = ExpenseRed,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF6FBF8),
        surfaceContainer = Color(0xFFECF6F1),
        surfaceContainerHigh = Color(0xFFE3F2EA),
        surfaceContainerHighest = Color(0xFFD9EDE3)
    )
)

private val WarmSandPalette = AppThemePalette(
    id = AppThemeOption.WARM_SAND.id,
    isDark = false,
    canvasTop = Color(0xFFFDF8F1),
    canvasBottom = Color(0xFFF4E9D8),
    cardTop = Color(0xFFFFFEFC),
    cardMid = Color(0xFFFDF9F3),
    cardBottom = Color(0xFFF5ECE0),
    cardRimTop = Color.White,
    cardRimBottom = Color(0xFFE5D2BA),
    accent = Color(0xFFB45309),
    accentDeep = Color(0xFF7C3504),
    accentSoft = Color(0xFFFAE8D3),
    inkPrimary = Color(0xFF2B1E14),
    inkSecondary = Color(0xFF5D4B3B),
    inkMuted = Color(0xFF877463),
    divider = Color(0xFFE8D8C4),
    wellBg = Color(0xFFF5ECE0),
    wellBorder = Color(0xFFE2CEB5),
    colorScheme = lightColorScheme(
        primary = Color(0xFFB45309),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFAE8D3),
        onPrimaryContainer = Color(0xFF7C3504),
        secondary = Color(0xFFD97706),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFAE8D3),
        onSecondaryContainer = Color(0xFF7C3504),
        tertiary = Color(0xFF1E7850),
        onTertiary = Color.White,
        background = Color(0xFFFDF8F1),
        onBackground = Color(0xFF2B1E14),
        surface = Color(0xFFFFFEFC),
        onSurface = Color(0xFF2B1E14),
        surfaceVariant = Color(0xFFF5ECE0),
        onSurfaceVariant = Color(0xFF5D4B3B),
        outline = Color(0xFFE5D2BA),
        outlineVariant = Color(0xFFE8D8C4),
        error = ExpenseRed,
        onError = Color.White,
        errorContainer = ExpenseRedSoft,
        onErrorContainer = ExpenseRed,
        surfaceContainerLowest = Color(0xFFFFFEFC),
        surfaceContainerLow = Color(0xFFFCF6EE),
        surfaceContainer = Color(0xFFF5ECE0),
        surfaceContainerHigh = Color(0xFFEFE3D3),
        surfaceContainerHighest = Color(0xFFE8D8C4)
    )
)

private val MidnightPalette = AppThemePalette(
    id = AppThemeOption.MIDNIGHT.id,
    isDark = true,
    canvasTop = Color(0xFF0E131F),
    canvasBottom = Color(0xFF161E30),
    cardTop = Color(0xFF1E273B),
    cardMid = Color(0xFF1A2234),
    cardBottom = Color(0xFF151C2B),
    cardRimTop = Color(0xFF33415C),
    cardRimBottom = Color(0xFF111726),
    accent = Color(0xFF8393FF),
    accentDeep = Color(0xFFB4BEFF),
    accentSoft = Color(0xFF253052),
    inkPrimary = Color(0xFFEDF2FC),
    inkSecondary = Color(0xFFB4C0D8),
    inkMuted = Color(0xFF8291AD),
    divider = Color(0xFF2A354D),
    wellBg = Color(0xFF131A29),
    wellBorder = Color(0xFF2B3752),
    colorScheme = darkColorScheme(
        primary = Color(0xFF8393FF),
        onPrimary = Color(0xFF0E131F),
        primaryContainer = Color(0xFF253052),
        onPrimaryContainer = Color(0xFFD9E0FF),
        secondary = Color(0xFF56B4E9),
        onSecondary = Color(0xFF0E131F),
        secondaryContainer = Color(0xFF1E3248),
        onSecondaryContainer = Color(0xFFCCE8FA),
        tertiary = Color(0xFF34D399),
        onTertiary = Color(0xFF0A241A),
        background = Color(0xFF0E131F),
        onBackground = Color(0xFFEDF2FC),
        surface = Color(0xFF182032),
        onSurface = Color(0xFFEDF2FC),
        surfaceVariant = Color(0xFF1F2A40),
        onSurfaceVariant = Color(0xFFB4C0D8),
        outline = Color(0xFF33415C),
        outlineVariant = Color(0xFF2A354D),
        error = Color(0xFFFF6B7A),
        onError = Color(0xFF2C0910),
        errorContainer = Color(0xFF421922),
        onErrorContainer = Color(0xFFFFC7CD),
        surfaceContainerLowest = Color(0xFF0B101A),
        surfaceContainerLow = Color(0xFF141B2A),
        surfaceContainer = Color(0xFF192234),
        surfaceContainerHigh = Color(0xFF212B42),
        surfaceContainerHighest = Color(0xFF28344E)
    )
)

fun paletteForTheme(themeId: String): AppThemePalette = when (AppThemeOption.fromId(themeId)) {
    AppThemeOption.PEARL_WHITE -> PearlWhitePalette
    AppThemeOption.OCEAN_BLUE -> OceanBluePalette
    AppThemeOption.EMERALD -> EmeraldPalette
    AppThemeOption.WARM_SAND -> WarmSandPalette
    AppThemeOption.MIDNIGHT -> MidnightPalette
}

val LocalAppPalette = staticCompositionLocalOf { PearlWhitePalette }

val FinanceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MyFinanceManagerTheme(
    themeId: String = AppThemeOption.PEARL_WHITE.id,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(themeId)
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            typography = financeTypography(
                inkPrimary = palette.inkPrimary,
                inkSecondary = palette.inkSecondary,
                inkMuted = palette.inkMuted
            ),
            shapes = FinanceShapes,
            content = content
        )
    }
}
