package co.cloudtv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object CloudTvColors {
    val Red = Color(0xFFE50914)
    val RedPress = Color(0xFFB80710)
    val RedSoft = Color(0x33E50914)
    val RedGlow = Color(0x66E50914)
    val Black = Color(0xFF08090B)
    val Background = Color(0xFF0A0B0E)
    val Surface = Color(0xFF121418)
    val SurfaceElevated = Color(0xFF191C22)
    val SurfaceHigh = Color(0xFF232730)
    val Border = Color(0xFF2C313B)
    val BorderSoft = Color(0xFF1E222A)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB4B9C3)
    val TextTertiary = Color(0xFF858C98)
    val Scrim = Color(0xCC000000)
    val Success = Color(0xFF3CCB7F)
    val Warning = Color(0xFFF2B33D)
    val Error = Color(0xFFFF5A5F)
}

val LocalIsTv = staticCompositionLocalOf { false }

private val CloudTvTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.8).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    ),
)

private val CloudTvColorScheme = darkColorScheme(
    primary = CloudTvColors.Red,
    onPrimary = Color.White,
    primaryContainer = CloudTvColors.RedPress,
    onPrimaryContainer = Color.White,
    secondary = CloudTvColors.SurfaceHigh,
    onSecondary = CloudTvColors.TextPrimary,
    secondaryContainer = CloudTvColors.SurfaceElevated,
    onSecondaryContainer = CloudTvColors.TextPrimary,
    tertiary = CloudTvColors.Warning,
    onTertiary = CloudTvColors.Black,
    background = CloudTvColors.Background,
    onBackground = CloudTvColors.TextPrimary,
    surface = CloudTvColors.Surface,
    onSurface = CloudTvColors.TextPrimary,
    surfaceVariant = CloudTvColors.SurfaceElevated,
    onSurfaceVariant = CloudTvColors.TextSecondary,
    outline = CloudTvColors.Border,
    outlineVariant = CloudTvColors.BorderSoft,
    error = CloudTvColors.Error,
    onError = Color.White,
    scrim = CloudTvColors.Scrim,
)

private val CloudTvShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CloudTvTheme(
    content: @Composable () -> Unit,
) {
    // CLOUDTV is always dark, matching the website's black / charcoal / red identity.
    @Suppress("UNUSED_VARIABLE")
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = CloudTvColorScheme,
        typography = CloudTvTypography,
        shapes = CloudTvShapes,
        content = content,
    )
}

@Composable
fun CloudTvTvTypography(): Typography = CloudTvTypography
