package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.SubcomposeAsyncImage
import com.rafaelpaula.beamdocs.core.ui.debug.StartupStateProbe
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * [onLoadFailed] fires when the loader could not read [thumbnailUri]. This component only reports
 * that; what it means is the caller's business. [onLoadSettled] fires once the image for
 * [thumbnailUri] loaded (`true`) or failed (`false`): either way the thumbnail shows its final state.
 * [shape] clips the page and carries its light-mode frame; a caller that places the page in a tray of
 * its own passes the page's corners.
 */
@Composable
fun BeamThumbnail(
    thumbnailUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onLoadFailed: (() -> Unit)? = null,
    onLoadSettled: ((success: Boolean) -> Unit)? = null,
    shape: Shape = RoundedCornerShape(BeamUi.thumbnailRadius)
) {
    val palette = BeamColors.current
    val thumbnailShape = shape
    val brightness = palette.thumbnailBrightness
    // The filter sits on the drawn image, not in the request, so Coil's cache key does not change.
    val dimming = remember(brightness) { thumbnailDimming(brightness) }
    Box(
        modifier = modifier
            .size(size)
            .clip(thumbnailShape)
            .background(palette.surfaceRaised),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUri != null) {
            SubcomposeAsyncImage(
                model = thumbnailUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = dimming,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(BeamSurface.surfaceRaised)
                    )
                },
                error = {
                    PdfPlaceholder()
                },
                onSuccess = {
                    StartupStateProbe.imageSettled(thumbnailUri)
                    onLoadSettled?.invoke(true)
                },
                onError = {
                    StartupStateProbe.imageSettled(thumbnailUri)
                    onLoadSettled?.invoke(false)
                    onLoadFailed?.invoke()
                }
            )
        } else {
            PdfPlaceholder()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (palette.isDark) Modifier else Modifier.border(
                        BeamUi.borderThin,
                        palette.documentThumbnailBorder,
                        thumbnailShape
                    )
                )
        )
    }
}

/** No filter at full brightness; below it, the page's RGB scaled by [brightness], alpha untouched. */
internal fun thumbnailDimming(brightness: Float): ColorFilter? =
    if (brightness >= 1f) {
        null
    } else {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(brightness, brightness, brightness, 1f) })
    }

@Composable
private fun PdfPlaceholder() {
    Icon(
        imageVector = BeamIcons.PdfDocument,
        contentDescription = null,
        tint = BeamColors.current.iconSecondary,
        modifier = Modifier.size(BeamUi.thumbnailPlaceholderIconSize)
    )
}
