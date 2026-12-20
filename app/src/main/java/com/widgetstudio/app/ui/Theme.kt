package com.widgetstudio.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.widgetstudio.app.data.AppTheme

object WS {
    val Black = Color(0xFF000000)
    val S1 = Color(0xFF101114)
    val S2 = Color(0xFF17191E)
    val S3 = Color(0xFF22252B)
    val White = Color(0xFFFFFFFF)
    val Grey = Color(0xFFA0A4AD)
    val Blue = Color(0xFF4D8DFF)
    val Purple = Color(0xFF8B5CF6)
    val Teal = Color(0xFF2DE1C2)
    val Silver = Color(0xFFC9CCD3)
    val Amber = Color(0xFFFFC24D)
    val accents = listOf("#4D8DFF", "#8B5CF6", "#2DE1C2", "#C9CCD3", "#FFC24D", "#FF5C7A", "#39FF88", "#FF8A3D", "#00E5FF", "#FFFFFF")
}

private val amoled = darkColorScheme(
    primary = WS.Blue, onPrimary = WS.White, secondary = WS.Purple, tertiary = WS.Teal,
    background = WS.Black, onBackground = WS.White, surface = WS.Black, onSurface = WS.White,
    surfaceVariant = WS.S2, onSurfaceVariant = WS.Grey, surfaceContainer = WS.S1, surfaceContainerHigh = WS.S2,
    surfaceContainerHighest = WS.S3, surfaceContainerLow = WS.S1, surfaceContainerLowest = WS.Black,
    outline = Color(0xFF2C3038), outlineVariant = Color(0xFF22252B),
)

private val darkPremium = amoled.copy(
    background = Color(0xFF0E1015), surface = Color(0xFF0E1015), surfaceContainer = Color(0xFF161922),
    surfaceContainerHigh = Color(0xFF1D212C), surfaceContainerHighest = Color(0xFF262B38), surfaceVariant = Color(0xFF1D212C),
)

private val light = lightColorScheme(
    primary = Color(0xFF2F6FE4), secondary = WS.Purple, tertiary = Color(0xFF0BAF95),
    background = Color(0xFFF6F7FA), surface = Color(0xFFF6F7FA), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEEF0F4), surfaceContainerHighest = Color(0xFFE4E7ED), surfaceVariant = Color(0xFFEEF0F4),
)

private val type = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 32.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.6.sp),
)

@Composable
fun WidgetStudioTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val scheme = when (theme) {
        AppTheme.AMOLED -> amoled
        AppTheme.DARK -> darkPremium
        AppTheme.LIGHT -> light
        AppTheme.SYSTEM -> if (isSystemInDarkTheme()) amoled else light
    }
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
