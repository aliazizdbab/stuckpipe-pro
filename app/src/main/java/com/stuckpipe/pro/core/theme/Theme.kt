package com.stuckpipe.pro.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable

@Serializable
enum class AppThemeMode {
    LIGHT,
    DARK,
    RIG_FLOOR_HIGH_CONTRAST
}

// Color-coded palette for Live Equation Variable Substitution Chips
object FormulaPalette {
    val VarBlue = Color(0xFF1D4ED8)
    val VarTeal = Color(0xFF0F766E)
    val VarAmber = Color(0xFFB45309)
    val VarPurple = Color(0xFF7E22CE)
    val VarCrimson = Color(0xFFBE123C)
    val VarGreen = Color(0xFF15803D)

    val SafeGreen = Color(0xFF16A34A)
    val WarningAmber = Color(0xFFD97706)
    val DangerRed = Color(0xFFDC2626)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D3B66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E7F8),
    onPrimaryContainer = Color(0xFF061E36),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF0F766E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF042F2E),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6EDF5),
    onSurfaceVariant = Color(0xFF334155),
    error = Color(0xFFDC2626),
    onError = Color.White,
    outline = Color(0xFF94A3B8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF041C32),
    primaryContainer = Color(0xFF163554),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFF59E0B),
    onSecondary = Color(0xFF291400),
    secondaryContainer = Color(0xFF4A2B04),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF114B46),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF131D30),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    outline = Color(0xFF475569)
)

// High-Contrast Sunlight / Rig-Floor Theme (Black + High-Vis Safety Yellow + Pure White)
private val RigFloorColors = darkColorScheme(
    primary = Color(0xFFFFD600),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF332B00),
    onPrimaryContainer = Color(0xFFFFEA00),
    secondary = Color(0xFF00E5FF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF00363D),
    onSecondaryContainer = Color(0xFF84FFFF),
    tertiary = Color(0xFF00E676),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF00331A),
    onTertiaryContainer = Color(0xFF69F0AE),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF212121),
    onSurfaceVariant = Color(0xFFEEEEEE),
    error = Color(0xFFFF3D00),
    onError = Color(0xFF000000),
    outline = Color(0xFFFFD600)
)

private val StuckPipeTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
)

@Composable
fun StuckPipeTheme(
    mode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val scheme = when (mode) {
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.RIG_FLOOR_HIGH_CONTRAST -> RigFloorColors
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = StuckPipeTypography,
        content = content
    )
}
