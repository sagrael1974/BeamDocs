package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.SubcomposeAsyncImage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * [onLoadFailed] fires when the loader could not read [thumbnailUri]. This component only reports
 * that; what it means is the caller's business.
 */
@Composable
fun BeamThumbnail(
    thumbnailUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    hasSignature: Boolean = false,
    contentDescription: String? = null,
    onLoadFailed: (() -> Unit)? = null
) {
    val palette = BeamColors.current
    val thumbnailShape = RoundedCornerShape(BeamUi.thumbnailRadius)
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
                onError = { onLoadFailed?.invoke() }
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

        if (hasSignature) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(BeamUi.thumbnailStatusMarkerPadding)
                    .size(BeamUi.thumbnailStatusMarkerSize)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .background(palette.success)
                    .border(BeamUi.borderThin, BeamSurface.surface, RoundedCornerShape(BeamRadius.pill))
            )
        }
    }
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
