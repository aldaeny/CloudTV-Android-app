package co.cloudtv.app.data

/**
 * The CLOUDTV channel lineup: the fixed 17-channel live dataset supplied by the owner.
 * This is the only content source of the app. No CMS, playlist, import or extra stream is
 * added at runtime, and no channel count or metadata is invented beyond this dataset.
 */
object BuiltInCatalog {

    private const val STREAM_BASE = "https://stream.cloudtv.co/hls"

    private data class Row(
        val id: String,
        val name: String,
        val category: String,
        val index: Int,
        val url: String,
    )

    private val rows: List<Row> = listOf(
        Row("ch1", "beIN SPORTS 1", "beIN SPORTS", 1, "$STREAM_BASE/ch1/index.m3u8"),
        Row("ch2", "beIN SPORTS 2", "beIN SPORTS", 2, "$STREAM_BASE/ch2/index.m3u8"),
        Row("ch3", "beIN SPORTS 3", "beIN SPORTS", 3, "$STREAM_BASE/ch3/index.m3u8"),
        Row("ch4", "beIN SPORTS 4", "beIN SPORTS", 4, "$STREAM_BASE/ch4/index.m3u8"),
        Row("ch5", "beIN SPORTS 5", "beIN SPORTS", 5, "$STREAM_BASE/ch5/index.m3u8"),
        Row("ch6", "beIN SPORTS 6", "beIN SPORTS", 6, "$STREAM_BASE/ch6/index.m3u8"),
        Row("ch7", "beIN SPORTS 7", "beIN SPORTS", 7, "$STREAM_BASE/ch7/index.m3u8"),
        Row("ch8", "beIN SPORTS 8", "beIN SPORTS", 8, "$STREAM_BASE/ch8/index.m3u8"),
        Row("ch9", "LaLiga 1", "LaLiga", 1, "$STREAM_BASE/ch9/index.m3u8"),
        Row("ch10", "LaLiga 2", "LaLiga", 2, "$STREAM_BASE/ch10/index.m3u8"),
        Row("ch11", "Starzplay Sports 1", "Starzplay Sports", 1, "$STREAM_BASE/ch11/index.m3u8"),
        Row("ch12", "Starzplay Sports 2", "Starzplay Sports", 2, "$STREAM_BASE/ch12/index.m3u8"),
        Row("ch13", "Thamanyah 1", "Thamanyah", 1, "$STREAM_BASE/ch13/index.m3u8"),
        Row("ch14", "Thamanyah 2", "Thamanyah", 2, "$STREAM_BASE/ch14/index.m3u8"),
        Row("ch15", "Thamanyah 3", "Thamanyah", 3, "$STREAM_BASE/ch15/index.m3u8"),
        Row("ch16", "AD SPORT 1 HD", "AD SPORTS", 1, "$STREAM_BASE/ch16/index.m3u8"),
        Row("aljazeera", "Al Jazeera", "News", 1, "https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8"),
    )

    val channels: List<Channel> = rows.map { row ->
        Channel(
            id = row.id,
            name = row.name,
            logoUrl = null,
            streamUrl = row.url,
            category = row.category,
            sortOrder = row.index,
            isActive = true,
            isPlayable = true,
        )
    }

    /** Ordered by category first appearance in the dataset, exactly like the CMS contract. */
    val catalog: Catalog = Catalog(
        channels = channels,
        heroSlides = emptyList(),
        settings = SiteSettings(),
    )
}
