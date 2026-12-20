package com.garajsaya.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF4F46E5), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF), onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0EA5E9), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE), onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF10B981), tertiaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFFF6F7FB), onBackground = Color(0xFF111827),
    surface = Color(0xFFF6F7FB), onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF0F7), onSurfaceVariant = Color(0xFF6B7280),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F2F8),
    surfaceContainerHighest = Color(0xFFE9EBF3),
    outline = Color(0xFFD1D5DB), outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFEF4444),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA5B4FC), onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF312E81), onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF7DD3FC), secondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF6EE7B7), tertiaryContainer = Color(0xFF064E3B),
    background = Color(0xFF0E1016), onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0E1016), onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF1F2330), onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLowest = Color(0xFF151821),
    surfaceContainerLow = Color(0xFF171A24),
    surfaceContainer = Color(0xFF1A1D28),
    surfaceContainerHigh = Color(0xFF222634),
    surfaceContainerHighest = Color(0xFF2A2F3F),
    outline = Color(0xFF374151), outlineVariant = Color(0xFF2A2F3F),
    error = Color(0xFFF87171),
)

object StatusColors {
    val Overdue = Color(0xFFEF4444)
    val Critical = Color(0xFFF97316)
    val Warning = Color(0xFFEAB308)
    val Ok = Color(0xFF22C55E)

    fun forDays(days: Long?): Color = when {
        days == null -> Color(0xFF9CA3AF)
        days < 0 -> Overdue
        days <= 7 -> Critical
        days <= 30 -> Warning
        else -> Ok
    }
}

val Accents: List<List<Color>> = listOf(
    listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9)),
    listOf(Color(0xFFDB2777), Color(0xFFF97316)),
    listOf(Color(0xFF059669), Color(0xFF14B8A6)),
    listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
    listOf(Color(0xFF1F2937), Color(0xFF4B5563)),
    listOf(Color(0xFFEA580C), Color(0xFFEAB308)),
    listOf(Color(0xFF0284C7), Color(0xFF22D3EE)),
    listOf(Color(0xFFB91C1C), Color(0xFFF43F5E)),
    // Real car colours: white, silver, grey, black
    listOf(Color(0xFFFFFFFF), Color(0xFFE5E7EB)),
    listOf(Color(0xFFE5E7EB), Color(0xFF9CA3AF)),
    listOf(Color(0xFF6B7280), Color(0xFF374151)),
    listOf(Color(0xFF111827), Color(0xFF000000)),
)

/** White and silver cards need dark text. */
fun accentIsLight(index: Int) = index.mod(Accents.size) in 8..9
fun onAccent(index: Int) = if (accentIsLight(index)) Color(0xFF1B1D26) else Color.White

fun accentBrush(index: Int) = Brush.linearGradient(Accents[index.mod(Accents.size)])
fun accentColor(index: Int) = Accents[index.mod(Accents.size)][0]

private val AppTypography = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val PlateStyle = TextStyle(fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, fontSize = 14.sp)

@Composable
fun GarajTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
