package co.cloudtv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import co.cloudtv.app.data.ThemeMode

val AccentOrange = Color(0xFFF58A2E)
val OnyxBackground = Color(0xFF0A0B0F)
val OnyxSurface = Color(0xFF12151C)
val OnyxSurfaceVariant = Color(0xFF1B202B)
val SoftText = Color(0xFFB9C0CC)

private val DarkColors = darkColorScheme(
    primary = AccentOrange,
    onPrimary = Color(0xFF1D0F02),
    primaryContainer = Color(0xFF3A2410),
    onPrimaryContainer = Color(0xFFFFDCC0),
    secondary = AccentOrange,
    onSecondary = Color(0xFF1D0F02),
    background = OnyxBackground,
    onBackground = Color(0xFFF5F7FA),
    surface = OnyxSurface,
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = OnyxSurfaceVariant,
    onSurfaceVariant = SoftText,
    outline = Color(0xFF333A48),
    error = Color(0xFFFF6B6B),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFC9660F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3CC),
    onPrimaryContainer = Color(0xFF3D1D00),
    secondary = Color(0xFFC9660F),
    onSecondary = Color.White,
    background = Color(0xFFF7F7FA),
    onBackground = Color(0xFF14161B),
    surface = Color.White,
    onSurface = Color(0xFF14161B),
    surfaceVariant = Color(0xFFEDEFF4),
    onSurfaceVariant = Color(0xFF4A5160),
    outline = Color(0xFFC5CAD3),
    error = Color(0xFFC62828),
)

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
