package co.cloudtv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import co.cloudtv.app.data.AppTheme

// Original CLOUDTV brand palette: official red, black and layered charcoal surfaces.
val CloudTvRed = Color(0xFFE50914)
val CloudTvBlack = Color(0xFF08090B)
val CloudTvSurface = Color(0xFF121418)
val CloudTvSurfaceHigh = Color(0xFF1B1E24)
val CloudTvOutline = Color(0xFF2B2F37)
val CloudTvTextSecondary = Color(0xFF9A9EA8)

// Reference-screen palette (supplied screenshots): burgundy wash on black for the category
// screen and dark purple artwork cards for categories/channels.
val CloudTvBurgundy = Color(0xFF4A1014)
val CloudTvCardPurple = Color(0xFF2C1B33)
val CloudTvCardPurpleDeep = Color(0xFF18101E)

val LocalIsTv = staticCompositionLocalOf { false }

private val DarkColors = darkColorScheme(
    primary = CloudTvRed,
    onPrimary = Color.White,
    secondary = CloudTvRed,
    onSecondary = Color.White,
    background = CloudTvBlack,
    onBackground = Color.White,
    surface = CloudTvSurface,
    onSurface = Color.White,
    surfaceVariant = CloudTvSurfaceHigh,
    onSurfaceVariant = CloudTvTextSecondary,
    outline = CloudTvOutline,
    error = Color(0xFFFF453A),
    onError = Color.White,
)

private val LightColors = lightColorScheme(
    primary = CloudTvRed,
    onPrimary = Color.White,
    secondary = CloudTvRed,
    onSecondary = Color.White,
    background = Color(0xFFF4F4F6),
    onBackground = Color(0xFF0B0B0C),
    surface = Color.White,
    onSurface = Color(0xFF0B0B0C),
    surfaceVariant = Color(0xFFE6E7EB),
    onSurfaceVariant = Color(0xFF5E626B),
    outline = Color(0xFFC9CBD2),
    error = Color(0xFFB3261E),
    onError = Color.White,
)

object AppText {
    val bigTitle = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
    val screenTitle = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
    val title3 = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
    val title2 = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val playerTitle = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val rowTitle = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal)
    val captionMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
    val caption2 = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Normal)
    val caption2Bold = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
    val sectionLabel = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
    val badge = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
}

@Composable
fun AppTheme.isDark(): Boolean = when (this) {
    AppTheme.DARK -> true
    AppTheme.LIGHT -> false
    AppTheme.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun CloudTvTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
