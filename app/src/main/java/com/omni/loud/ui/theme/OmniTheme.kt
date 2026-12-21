package com.omni.loud.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.omni.loud.R

object OmniColors {
    val Obsidian = Color(0xFF0A0D14)
    val RackSurface = Color(0xFF121722)
    val ConsoleBay = Color(0xFF192030)
    val ElevatedBay = Color(0xFF212B40)
    val Hairline = Color(0xFF2A354D)
    val HairlineStrong = Color(0xFF3A4866)

    val Cyan = Color(0xFF00E5FF)
    val CyanDim = Color(0xFF004F5E)
    val Violet = Color(0xFF8B5CF6)
    val VioletDim = Color(0xFF2E1E5C)
    val Emerald = Color(0xFF22C55E)
    val EmeraldDim = Color(0xFF103A24)
    val Amber = Color(0xFFFFB020)
    val AmberDim = Color(0xFF47300A)
    val Rose = Color(0xFFFF4D6D)
    val RoseDim = Color(0xFF4A1422)

    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9AA8C2)
    val TextMuted = Color(0xFF6B7894)
}

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val OmniDarkColorScheme = darkColorScheme(
    primary = OmniColors.Cyan,
    onPrimary = Color(0xFF002026),
    primaryContainer = OmniColors.CyanDim,
    onPrimaryContainer = Color(0xFFB5F7FF),
    secondary = OmniColors.Violet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = OmniColors.VioletDim,
    onSecondaryContainer = Color(0xFFE4D8FF),
    tertiary = OmniColors.Amber,
    onTertiary = Color(0xFF261700),
    tertiaryContainer = OmniColors.AmberDim,
    onTertiaryContainer = Color(0xFFFFDFA6),
    background = OmniColors.Obsidian,
    onBackground = OmniColors.TextPrimary,
    surface = OmniColors.RackSurface,
    onSurface = OmniColors.TextPrimary,
    surfaceVariant = OmniColors.ConsoleBay,
    onSurfaceVariant = OmniColors.TextSecondary,
    outline = OmniColors.Hairline,
    outlineVariant = OmniColors.HairlineStrong,
    error = OmniColors.Rose,
    onError = Color(0xFF2B000A),
    errorContainer = OmniColors.RoseDim,
    onErrorContainer = Color(0xFFFFD8DF)
)

val OmniTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp
    )
)

val OmniShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OmniLoudTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OmniDarkColorScheme,
        typography = OmniTypography,
        shapes = OmniShapes,
        content = content
    )
}
