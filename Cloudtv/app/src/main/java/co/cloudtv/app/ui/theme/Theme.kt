package co.cloudtv.app.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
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
 * A context that keeps the activity as its base (so startActivity and assets behave
 * exactly as before) but exposes resources for the chosen app language. Compose's
 * stringResource reads LocalContext.current.resources, so this is what makes the in-app
 * language switch take effect immediately.
 */
private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

/**
 * The CLOUDTV theme: dark identity by default, with a full light counterpart, and the
 * chosen app language applied at runtime. The language drives both the string resources
 * and the layout direction — Arabic is RTL, English is LTR — without recreating the
 * activity.
 */
@Composable
fun CloudTheme(
    language: AppLanguage = AppLanguage.ARABIC,
    dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (dark) CloudPaletteDark else CloudPaletteLight
    val scheme = remember(dark) { if (dark) darkScheme() else lightScheme() }
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val localizedConfig = remember(language, baseConfig) {
        Configuration(baseConfig).apply { setLocale(Locale(language.tag)) }
    }
    val localizedResources = remember(language, baseConfig) {
        val config = Configuration(baseConfig).apply { setLocale(Locale(language.tag)) }
        baseContext.createConfigurationContext(config).resources
    }
    val localizedContext = remember(localizedResources) {
        LocalizedContextWrapper(baseContext, localizedResources)
    }
    CompositionLocalProvider(
        LocalCloudPalette provides palette,
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext,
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
