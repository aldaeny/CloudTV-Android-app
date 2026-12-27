package co.cloudtv.app.ui.theme

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import co.cloudtv.app.data.local.AppLanguage
import java.util.Locale

private fun darkScheme() = darkColorScheme(
    primary = CloudColors.ActiveRed,
    onPrimary = Color.White,
    background = CloudPaletteDark.screenBackground,
    onBackground = CloudPaletteDark.textPrimary,
    surface = CloudPaletteDark.screenBackground,
    onSurface = CloudPaletteDark.textPrimary,
    surfaceVariant = CloudPaletteDark.cardPurpleBase,
    onSurfaceVariant = CloudPaletteDark.textSecondary,
    outline = CloudPaletteDark.borderSoft,
    error = CloudColors.ActiveRed,
    onError = Color.White,
)

private fun lightScheme() = lightColorScheme(
    primary = CloudColors.ActiveRed,
    onPrimary = Color.White,
    background = CloudPaletteLight.screenBackground,
    onBackground = CloudPaletteLight.textPrimary,
    surface = CloudPaletteLight.screenBackground,
    onSurface = CloudPaletteLight.textPrimary,
    surfaceVariant = CloudPaletteLight.cardPurpleBase,
    onSurfaceVariant = CloudPaletteLight.textSecondary,
    outline = CloudPaletteLight.borderSoft,
    error = CloudColors.ActiveRed,
    onError = Color.White,
)

/**
 * The CLOUDTV theme: dark identity by default, with a full light counterpart, and the
 * chosen app language applied at runtime. The language drives both the string resources
 * (through a configuration-scoped [android.content.res.Resources]) and the layout
 * direction — Arabic is RTL, English is LTR — without recreating the activity.
 */
@Composable
fun CloudTheme(
    language: AppLanguage = AppLanguage.ARABIC,
    dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (dark) CloudPaletteDark else CloudPaletteLight
    val scheme = remember(dark) { if (dark) darkScheme() else lightScheme() }
    val baseConfig = LocalConfiguration.current
    val context = LocalContext.current
    val localizedConfig = remember(language, baseConfig) {
        Configuration(baseConfig).apply { setLocale(Locale(language.tag)) }
    }
    val localizedResources = remember(language, baseConfig) {
        val config = Configuration(baseConfig).apply { setLocale(Locale(language.tag)) }
        context.createConfigurationContext(config).resources
    }
    CompositionLocalProvider(
        LocalCloudPalette provides palette,
        LocalConfiguration provides localizedConfig,
        LocalResources provides localizedResources,
        LocalLayoutDirection provides if (language.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}

/**
 * Forces the dark palette for a subtree drawn over artwork or video (hero artwork,
 * section cards, the embedded and fullscreen players) so the overlay text stays readable
 * in the light theme too.
 */
@Composable
fun OnCloudDark(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCloudPalette provides CloudPaletteDark, content = content)
}
