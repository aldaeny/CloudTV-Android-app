package co.cloudtv.app.util

import android.content.Context
import android.content.res.Configuration
import co.cloudtv.app.data.LocalStore
import java.util.Locale

/** Applies the saved CLOUDTV language to the Activity context so resources and layout flip for RTL. */
object LocaleManager {
    fun wrap(base: Context): Context {
        val tag = LocalStore.savedLanguage(base)
            ?: if (Locale.getDefault().language == LocalStore.LANGUAGE_ARABIC) {
                LocalStore.LANGUAGE_ARABIC
            } else {
                LocalStore.LANGUAGE_ENGLISH
            }
        return wrap(base, tag)
    }

    fun wrap(base: Context, languageTag: String): Context {
        val locale = Locale.forLanguageTag(languageTag)
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return base.createConfigurationContext(configuration)
    }
}
