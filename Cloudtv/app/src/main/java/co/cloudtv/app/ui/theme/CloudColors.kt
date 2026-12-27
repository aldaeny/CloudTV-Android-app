package co.cloudtv.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * One complete set of colour tokens for the CLOUDTV identity. [CloudPaletteDark] is the
 * original black/charcoal identity; [CloudPaletteLight] is the light counterpart built
 * from the same roles (same red accent, same hierarchy) so both themes stay CLOUDTV.
 */
@Immutable
data class CloudPalette(
    val dark: Boolean,
    val screenBackground: Color,
    val burgundyTop: Color,
    val burgundyMid: Color,
    val glowA: Color,
    val glowB: Color,
    val dotField: Color,
    val cardPurpleBase: Color,
    val cardPurpleHighlight: Color,
    val cardPurpleDeep: Color,
    val categoryCardTint: Color,
    val sheen: Color,
    val searchFieldFill: Color,
    val borderSoft: Color,
    val borderFocus: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val glassDark: Color,
    val glassLight: Color,
    val tabCircle: Color,
    val logoPlaceholder: Color,
    val dialogSurface: Color,
)

val CloudPaletteDark = CloudPalette(
    dark = true,
    screenBackground = Color(0xFF000000),
    burgundyTop = Color(0xFF330C12),
    burgundyMid = Color(0xFF21070B),
    glowA = Color(0xFFE8192C),
    glowB = Color(0xFF7A1E35),
    dotField = Color(0x26FFFFFF),
    cardPurpleBase = Color(0xFF221733),
    cardPurpleHighlight = Color(0xFF40305F),
    cardPurpleDeep = Color(0xFF150E1F),
    categoryCardTint = Color(0xFF1D1226),
    sheen = Color(0x2BFFFFFF),
    searchFieldFill = Color(0x1FFFFFFF),
    borderSoft = Color(0x2EFFFFFF),
    borderFocus = Color(0xA6FFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xB3FFFFFF),
    textTertiary = Color(0x80FFFFFF),
    glassDark = Color(0xCC101014),
    glassLight = Color(0x33000000),
    tabCircle = Color(0x26FFFFFF),
    logoPlaceholder = Color(0xFF3A2F4A),
    dialogSurface = Color(0xFF14141A),
)

val CloudPaletteLight = CloudPalette(
    dark = false,
    screenBackground = Color(0xFFF4F5F8),
    burgundyTop = Color(0xFFFFE3E7),
    burgundyMid = Color(0xFFFFF1F2),
    glowA = Color(0xFFFF5D6C),
    glowB = Color(0xFFFFB199),
    dotField = Color(0x1A15151A),
    cardPurpleBase = Color(0xFFEDE8F8),
    cardPurpleHighlight = Color(0xFFFFFFFF),
    cardPurpleDeep = Color(0xFFE2DAF3),
    categoryCardTint = Color(0xFFF1EDF9),
    sheen = Color(0x66FFFFFF),
    searchFieldFill = Color(0x12000000),
    borderSoft = Color(0x1F000000),
    borderFocus = Color(0xB315151A),
    textPrimary = Color(0xFF15151A),
    textSecondary = Color(0x9915151A),
    textTertiary = Color(0x6615151A),
    glassDark = Color(0xF2FFFFFF),
    glassLight = Color(0x1415151A),
    tabCircle = Color(0x14000000),
    logoPlaceholder = Color(0xFFCFC6E6),
    dialogSurface = Color(0xFFFFFFFF),
)

val LocalCloudPalette = staticCompositionLocalOf { CloudPaletteDark }

/**
 * Colour tokens read by every screen. The palette comes from [LocalCloudPalette], so
 * switching between [CloudPaletteDark] and [CloudPaletteLight] in [CloudTheme] recolours
 * the whole app; [OnCloudDark] forces the dark palette locally for UI drawn over artwork
 * or video.
 */
object CloudColors {

    // Identity constants: the red accent and player chrome never change with the theme.
    val ActiveRed = Color(0xFFE8192C)
    val WhiteCircle = Color(0xFFFFFFFF)
    val IconOnWhite = Color(0xFF141416)
    val PlayerOverlayTop = Color(0x99000000)
    val PlayerOverlayBottom = Color(0xB3000000)

    private val palette: CloudPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCloudPalette.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = palette.dark

    val ScreenBackground: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.screenBackground

    val BurgundyTop: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.burgundyTop

    val BurgundyMid: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.burgundyMid

    val GlowA: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.glowA

    val GlowB: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.glowB

    val DotField: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.dotField

    val CardPurpleBase: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.cardPurpleBase

    val CardPurpleHighlight: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.cardPurpleHighlight

    val CardPurpleDeep: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.cardPurpleDeep

    val CategoryCardTint: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.categoryCardTint

    val Sheen: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.sheen

    val SearchFieldFill: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.searchFieldFill

    val BorderSoft: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.borderSoft

    val BorderFocus: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.borderFocus

    val TextPrimary: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.textPrimary

    val TextSecondary: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.textSecondary

    val TextTertiary: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.textTertiary

    val GlassDark: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.glassDark

    val GlassLight: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.glassLight

    val TabCircle: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.tabCircle

    val LogoPlaceholder: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.logoPlaceholder

    val DialogSurface: Color
        @Composable
        @ReadOnlyComposable
        get() = palette.dialogSurface
}
