package co.cloudtv.app.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Applies the saved language to activity contexts so resources and layout flip for RTL. */
object LocaleManager {
    private const val PREFS = "cloudtv_prefs"
    private const val KEY_LANGUAGE = "language"

    fun savedLanguage(base: Context): String? =
        base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, null)

    fun wrap(base: Context): Context {
        val saved = savedLanguage(base)
        val tag = saved ?: if (Locale.getDefault().language == "ar") "ar" else "en"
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
