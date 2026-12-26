package co.cloudtv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val cloudColorScheme = darkColorScheme(
    primary = CloudColors.ActiveRed,
    onPrimary = Color.White,
    background = CloudColors.ScreenBackground,
    onBackground = CloudColors.TextPrimary,
    surface = CloudColors.ScreenBackground,
    onSurface = CloudColors.TextPrimary,
    surfaceVariant = CloudColors.CardPurpleBase,
    onSurfaceVariant = CloudColors.TextSecondary,
    outline = CloudColors.BorderSoft,
    error = CloudColors.ActiveRed,
    onError = Color.White,
)

/**
 * The app identity is Arabic RTL by design: the layout direction always follows the
 * reference screenshots (right-to-left) regardless of the device language, while string
 * resources still localize between Arabic and English. Channel names in English render
 * correctly inside RTL rows.
 */
@Composable
fun CloudTheme(content: @Composable () -> Unit) {
    isSystemInDarkTheme() // The identity is always dark; kept for completeness.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = cloudColorScheme,
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}
