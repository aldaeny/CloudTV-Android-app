package co.cloudtv.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Colors measured or estimated from the four reference screenshots only. The previous
 * website identity was never used as a source. Entries marked "estimated" could not be
 * sampled precisely from the reference and are calibrated to match it visually.
 */
object CloudColors {
    // Main background: pure black lower area (measured).
    val ScreenBackground = Color(0xFF000000)

    // Upper burgundy gradient (estimated from reference image 4).
    val BurgundyTop = Color(0xFF330C12)
    val BurgundyMid = Color(0xFF21070B)

    // Card backgrounds: dark purple with a soft diagonal sweep (estimated).
    val CardPurpleBase = Color(0xFF221733)
    val CardPurpleHighlight = Color(0xFF40305F)
    val CardPurpleDeep = Color(0xFF150E1F)
    val CategoryCardTint = Color(0xFF1D1226)

    // Search field: translucent dark fill (estimated).
    val SearchFieldFill = Color(0x1FFFFFFF)

    // Borders: soft gray, very low opacity (estimated).
    val BorderSoft = Color(0x2EFFFFFF)
    val BorderFocus = Color(0xA6FFFFFF)

    // Typography (white measured, grays estimated).
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xB3FFFFFF)
    val TextTertiary = Color(0x80FFFFFF)

    // Active red state (estimated; circular play button and active tab label).
    val ActiveRed = Color(0xFFE8192C)

    // Glass panels: bottom bar and player bottom panel (estimated).
    val GlassDark = Color(0xCC101014)
    val GlassLight = Color(0x33000000)

    // Player overlay: translucent dark, never fully black.
    val PlayerOverlayTop = Color(0x99000000)
    val PlayerOverlayBottom = Color(0xB3000000)

    // Selected tab circle behind the active icon.
    val TabCircle = Color(0x26FFFFFF)

    // Big white play/pause circle in the fullscreen player (measured: white bg, dark icon).
    val WhiteCircle = Color(0xFFFFFFFF)
    val IconOnWhite = Color(0xFF141416)

    // Neutral logo placeholder tile (no real channel logos ship with the app).
    val LogoPlaceholder = Color(0xFF3A2F4A)
}
