package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.theme.CloudColors

/**
 * The reference background: pure black with a dark burgundy gradient that fades from the
 * top edge into black. No extra decoration, no artwork, no neon.
 */
@Composable
fun CloudBackground(
    modifier: Modifier = Modifier,
    withBurgundyTop: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground),
    ) {
        if (withBurgundyTop) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.48f)
                    .background(
                        Brush.verticalGradient(
                            0f to CloudColors.BurgundyTop,
                            0.55f to CloudColors.BurgundyMid,
                            1f to Color.Transparent,
                        ),
                    ),
            )
            // Soft top-center glow, matching the radial wash in the reference.
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.34f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                CloudColors.BurgundyTop.copy(alpha = 0.9f),
                                Color.Transparent,
                            ),
                            center = Offset(0.5f, 0f),
                            radius = 900f,
                        ),
                    ),
            )
        }
    }
}
