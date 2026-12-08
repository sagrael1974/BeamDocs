package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentRowStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.DocumentThumbnailSlot
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel

/**
 * The thumbnail of a document card plus its corner badges: OCR top-left, the selection check
 * bottom-right. The favorite star is not here - it stands in the card's row, off the page. Under a
 * tray style ([BeamDocumentRowStyle.thumbnailSlot]) the page preview sits in a filled tray of its own;
 * the image is the same [BeamThumbnail] loader either way, so a failed read reports and settles as it
 * does for the square.
 */
@Composable
internal fun DocumentCardThumbnail(
    document: DocumentUiModel,
    isSelected: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    onThumbnailLoadFailed: () -> Unit = {},
    onThumbnailSettled: (() -> Unit)? = null
) {
    val tray = BeamDocumentRowStyle.current().thumbnailSlot == DocumentThumbnailSlot.Tray
    Box(modifier = if (tray) modifier.trayFrame() else modifier) {
        // A re-resolve returns the same readable path, so only the generation can restart a load
        // that already failed. It stays here and never reaches the image request.
        key(document.thumbnailGeneration) {
            BeamThumbnail(
                thumbnailUri = document.thumbnailUri,
                size = if (tray) BeamDocumentCard.pageHeight else size,
                modifier = if (tray) {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = BeamDocumentCard.pageWidth, height = BeamDocumentCard.pageHeight)
                } else {
                    Modifier
                },
                onLoadFailed = onThumbnailLoadFailed,
                onLoadSettled = onThumbnailSettled?.let { settled -> { _ -> settled() } },
                shape = if (tray) {
                    RoundedCornerShape(
                        topStart = BeamDocumentCard.pageTopRadius,
                        topEnd = BeamDocumentCard.pageTopRadius
                    )
                } else {
                    RoundedCornerShape(BeamUi.thumbnailRadius)
                }
            )
        }
        DocumentThumbnailStatusIndicators(ocrStatus = document.ocrStatus)
        if (isSelected) {
            SelectedThumbnailIndicator(
                modifier = Modifier.align(Alignment.BottomEnd),
                inset = if (tray) BeamDocumentCard.checkInset else BeamUi.space4,
                diameter = if (tray) BeamDocumentCard.check else BeamUi.iconMd
            )
        }
    }
}

/** Marks the tray of a card-style document, for the tests that measure it. */
internal const val DOCUMENT_CARD_TRAY_TAG = "document_card_tray"

/** The 48x58 tray: a neutral filled slot, clipped, with the page preview inside. */
@Composable
private fun Modifier.trayFrame(): Modifier = this
    .testTag(DOCUMENT_CARD_TRAY_TAG)
    .size(width = BeamDocumentCard.trayWidth, height = BeamDocumentCard.trayHeight)
    .clip(RoundedCornerShape(BeamDocumentCard.trayRadius))
    .background(BeamColors.current.surfaceRaised)

@Composable
private fun SelectedThumbnailIndicator(inset: Dp, diameter: Dp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .padding(inset)
            .size(diameter),
        color = MaterialTheme.colorScheme.primary,
        shape = CircleShape,
        border = BorderStroke(BeamUi.borderThin * 2, MaterialTheme.colorScheme.surface)
    ) {
        Icon(
            imageVector = BeamIcons.Check,
            contentDescription = null,
            modifier = Modifier.padding(BeamUi.space4 / 2),
            tint = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun BoxScope.DocumentThumbnailStatusIndicators(
    ocrStatus: OcrStatus,
    modifier: Modifier = Modifier
) {
    val ocrLabelRes = ocrThumbnailStatusLabelRes(ocrStatus) ?: return
    val palette = BeamColors.current
    val (icon, containerColor, contentColor) = when (ocrStatus) {
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> Triple(
            BeamIcons.Processing,
            palette.badgeProcessingContainer,
            palette.badgeProcessingContent
        )
        OcrStatus.FAILED -> Triple(
            BeamIcons.Error,
            palette.badgeErrorContainer,
            palette.badgeErrorContent
        )
        OcrStatus.NONE,
        OcrStatus.DONE,
        OcrStatus.NO_TEXT -> return
    }
    DocumentThumbnailCornerIcon(
        icon = icon,
        contentDescription = stringResource(ocrLabelRes),
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier.align(Alignment.TopStart)
    )
}

@Composable
private fun DocumentThumbnailCornerIcon(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .padding(BeamUi.space4)
            .size(BeamUi.iconLg)
            .semantics {
                this.contentDescription = contentDescription
            },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(
            BeamUi.borderHairline,
            borderColor ?: palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm),
                tint = contentColor
            )
        }
    }
}

private fun ocrThumbnailStatusLabelRes(status: OcrStatus): Int? = when (status) {
    OcrStatus.NONE -> null
    OcrStatus.PENDING -> R.string.ocr_status_running
    OcrStatus.PROCESSING -> R.string.ocr_status_running
    OcrStatus.DONE -> null
    OcrStatus.NO_TEXT -> null
    OcrStatus.FAILED -> R.string.ocr_status_failed
}
