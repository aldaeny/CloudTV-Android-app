package co.cloudtv.app.data

/**
 * Debug/QA fixture used only when MainActivity receives the debug QA_SEED intent extra during
 * emulator screenshot and instrumented UI runs. It is never persisted and normal launches always
 * use the live CLOUDTV CMS catalog. The stream URL is the public Al Jazeera HLS test stream used
 * previously to verify emulator playback.
 */
object QaFixture {
    const val QA_STREAM_URL = "https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8"
    const val SPORTS_ONE_ID = "qa-sports-1"
    const val SPORTS_TWO_ID = "qa-sports-2"
    const val SPORTS_UNAVAILABLE_ID = "qa-sports-3"
    const val ALJAZEERA_ID = "qa-news-1"
    const val NEWS_24_ID = "qa-news-2"
    const val GENERAL_ID = "qa-general-1"

    fun catalog(): Catalog = Catalog(
        channels = listOf(
            Channel(SPORTS_ONE_ID, "Sports One HD", null, QA_STREAM_URL, "Sports", 1, true, true),
            Channel(SPORTS_TWO_ID, "Sports Two FHD", null, QA_STREAM_URL, "Sports", 2, true, true),
            Channel(SPORTS_UNAVAILABLE_ID, "Arena Sports 4K", null, null, "Sports", 3, true, false),
            Channel(ALJAZEERA_ID, "Al Jazeera HD", null, QA_STREAM_URL, "News", 1, true, true),
            Channel(NEWS_24_ID, "News 24 HD", null, null, "News", 2, true, false),
            Channel(GENERAL_ID, "General TV", null, null, "General", 1, true, false),
        ),
        heroSlides = emptyList(),
        settings = SiteSettings(),
    )

    val favoriteIds: Set<String> = setOf(SPORTS_ONE_ID, ALJAZEERA_ID)
}
