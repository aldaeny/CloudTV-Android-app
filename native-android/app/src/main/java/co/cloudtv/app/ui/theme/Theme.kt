package co.cloudtv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import co.cloudtv.app.data.ThemeMode

val AccentOrange = Color(0xFFF58A2E)

/** Brand red used by the CLOUDTV logo, the hero "Watch Now" pill and section bars. */
val BrandRed = Color(0xFFE53935)
val BrandRedDark = Color(0xFFB71C1C)

/** Deep maroon header background (top of the new Home) fading into black. */
val HeaderMaroon = Color(0xFF3A0A14)
val HeaderMaroonDark = Color(0xFF1C050A)

/** Yellow centre stripe of the hero artwork. */
val HeroYellow = Color(0xFFFFD600)

/**
 * Dark gradient pairs for the Home category cards, cycled by category id so
 * every section keeps a stable colour (purple, gold, red, blue, …).
 */
val CategoryCardPalettes: List<Pair<Color, Color>> = listOf(
    Color(0xFF4527A0) to Color(0xFF12082E),
    Color(0xFF6A1B9A) to Color(0xFF1B0533),
    Color(0xFF8D6E00) to Color(0xFF2A1F00),
    Color(0xFF37474F) to Color(0xFF0D1114),
    Color(0xFF8E0000) to Color(0xFF2B0000),
    Color(0xFF0D47A1) to Color(0xFF04122E),
    Color(0xFF00695C) to Color(0xFF00211C),
    Color(0xFF4E342E) to Color(0xFF170D0A),
)

fun categoryPalette(categoryId: String): Pair<Color, Color> =
    CategoryCardPalettes[(categoryId.hashCode() and Int.MAX_VALUE) % CategoryCardPalettes.size]

private val DarkColors = darkColorScheme(
    primary = AccentOrange,
    onPrimary = Color.White,
    secondary = AccentOrange,
    onSecondary = Color.White,
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFF3A3A3C),
    error = Color(0xFFFF453A),
)

private val LightColors = lightColorScheme(
    primary = AccentOrange,
    onPrimary = Color.White,
    secondary = AccentOrange,
    onSecondary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF6C6C70),
    outline = Color(0xFFC6C6C8),
    error = Color(0xFFD70015),
)

object AppText {
    val bigTitle = TextStyle(fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold)
    val screenTitle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
    val title3 = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)
    val title2 = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
    val rowTitle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)
    val footnote = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal)
    val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
    val captionMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val caption2 = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal)
    val caption2Bold = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val sectionLabel = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
}

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun CloudTvTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
