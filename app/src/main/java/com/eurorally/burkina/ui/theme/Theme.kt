package com.eurorally.burkina.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.eurorally.burkina.R

object RallyColors {
    val Void = Color(0xFF0B0E14)
    val Panel = Color(0xDC101622)
    val PanelSolid = Color(0xFF121826)
    val SurfaceElevated = Color(0xFF1B2434)
    val BorderSubtle = Color(0x26FFFFFF)
    val BorderGold = Color(0x88E8B94E)
    val Gold = Color(0xFFE8B94E)
    val Cash = Color(0xFFFFD166)
    val PrimaryOrange = Color(0xFFFF4D00)
    val Nitro = Color(0xFF00E5FF)
    val Success = Color(0xFF22C55E)
    val Danger = Color(0xFFEF4444)
    val TextMain = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
    val FlagGreen = Color(0xFF168348)
    val FlagGold = Color(0xFFEDC341)
    val FlagRed = Color(0xFFD43B32)
}

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed, FontWeight.Bold)
)

val DmSans = FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.Bold)
)

private val DarkColorScheme = darkColorScheme(
    primary = RallyColors.Gold,
    onPrimary = Color(0xFF15130B),
    secondary = RallyColors.PrimaryOrange,
    onSecondary = Color.White,
    tertiary = RallyColors.Nitro,
    onTertiary = Color(0xFF071319),
    background = RallyColors.Void,
    onBackground = RallyColors.TextMain,
    surface = RallyColors.PanelSolid,
    onSurface = RallyColors.TextMain,
    surfaceVariant = RallyColors.SurfaceElevated,
    onSurfaceVariant = RallyColors.TextMuted,
    error = RallyColors.Danger,
    onError = Color.White,
    outline = RallyColors.BorderSubtle
)

val RallyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 46.sp,
        letterSpacing = 1.sp
    ),
    displayMedium = TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.8.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.6.sp
    ),
    titleMedium = TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.6.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.2.sp
    )
)

val RallyShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun EuroRallyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = RallyTypography,
        shapes = RallyShapes,
        content = content
    )
}
