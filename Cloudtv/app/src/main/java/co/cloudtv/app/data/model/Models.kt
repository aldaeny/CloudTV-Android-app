package co.cloudtv.app.data.model

/**
 * Core Live TV model. Channel content comes from the CLOUDTV CMS at runtime
 * (data/CatalogRepository); nothing is invented, and there is no VOD or EPG data
 * anywhere in the app. [logoAsset] is only set by the built-in seed catalog.
 */
data class Channel(
    val id: String,
    val name: String,
    val category: String,
    val streamUrl: String,
    val logoAsset: String? = null,
    /** Remote logo from the CMS; loaded with Coil, monogram placeholder when absent. */
    val logoUrl: String? = null,
    /** CMS `sort_order`; only used to pick a section's featured artwork, never for display. */
    val sortOrder: Int = Int.MAX_VALUE,
)

data class Category(
    val id: String,
    val title: String,
    val channels: List<Channel>,
    /**
     * CMS media artwork of the section's earliest channel in CMS `sort_order` that has
     * one (the CMS logo media are 16:9 channel art tiles). Null when the section has no
     * artwork at all; the card then paints the dark gradient tile. Never bundled or
     * invented.
     */
    val artworkUrl: String? = null,
) {
    val channelCount: Int get() = channels.size
}

/** One CMS hero slide for the featured banner. Only fields the CMS actually provides. */
data class HeroSlide(
    val id: String,
    val title: String? = null,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val buttonText: String? = null,
)

/** Site-wide settings returned by the CMS settings table. */
data class SiteSettings(
    val siteName: String? = null,
    val siteDescription: String? = null,
    val supportUrl: String? = null,
)
