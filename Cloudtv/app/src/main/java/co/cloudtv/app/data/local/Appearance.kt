package co.cloudtv.app.data.local

/**
 * The two app languages. English is the app default and drives an LTR layout; Arabic is
 * selectable in Settings and drives RTL. The chosen language is persisted and applied at
 * runtime without restarting the app.
 */
enum class AppLanguage(val tag: String, val rtl: Boolean) {
    ARABIC("ar", true),
    ENGLISH("en", false),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }
    }
}

/** Light and dark appearance modes. Dark is the CLOUDTV identity default. */
enum class ThemeMode {
    DARK,
    LIGHT,
    ;

    companion object {
        fun fromName(name: String?): ThemeMode? = entries.firstOrNull { it.name == name }
    }
}
