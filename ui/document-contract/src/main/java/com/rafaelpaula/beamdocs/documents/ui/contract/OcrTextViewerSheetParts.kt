package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus

/**
 * The recognized-text sheet's header and its Copy/Share toolbar, beside [OcrTextViewerSheetContent].
 * Look from board `B-OCR-Tekst` (`podglad-b-ocr-sheet`): the title in the display style with the
 * word count baseline-aligned at the end, and two equal unfilled actions, icon above label.
 */
@Composable
internal fun DocumentTextPanelHeader(
    modifier: Modifier = Modifier,
    title: String,
    substatus: String,
    ocrStatus: OcrStatus?,
    palette: PostScanPalette
) {
    val isRecognized = ocrStatus == OcrStatus.DONE
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline(),
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.text,
                maxLines = OcrSheetTitleMaxLines,
                overflow = TextOverflow.Ellipsis
            )
            if (isRecognized) {
                Text(
                    modifier = Modifier.alignByBaseline(),
                    text = substatus,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (ocrStatus != null) {
                OcrStatusPill(status = ocrStatus)
            }
        }
        if (!isRecognized) {
            Text(
                text = substatus,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Copy and Share as two equal cells; both are offered only for a non-blank prepared text. */
@Composable
internal fun DocumentTextActionToolbar(
    plainText: String,
    actions: OcrTextViewerActions,
    chrome: OcrTextViewerChrome,
    modifier: Modifier = Modifier
) {
    val hasText = plainText.isNotBlank()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BeamUi.space16, top = BeamUi.space12, end = BeamUi.space16),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DocumentTextActionButton(
            modifier = Modifier.weight(1f),
            icon = BeamIcons.Copy,
            label = chrome.copyLabel,
            onClick = { actions.onCopyAll(plainText) },
            enabled = hasText
        )
        if (actions.canShare) {
            DocumentTextActionButton(
                modifier = Modifier.weight(1f),
                icon = BeamIcons.Share,
                label = chrome.shareLabel,
                onClick = { actions.onShareText(plainText) },
                enabled = hasText
            )
        }
    }
}

@Composable
private fun DocumentTextActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean
) {
    TextButton(
        modifier = modifier.heightIn(min = OcrSheetActionMinHeight),
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(BeamRadius.xl),
        colors = ButtonDefaults.textButtonColors(contentColor = BeamColors.current.primaryLabel),
        contentPadding = PaddingValues(horizontal = BeamUi.space4, vertical = BeamUi.space8)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            Text(
                text = label,
                maxLines = OcrSheetActionLabelMaxLines,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
internal fun ocrViewerSubstatus(
    ocrStatus: OcrStatus?,
    wordCountText: String?
): String {
    val statusText = when (ocrStatus) {
        OcrStatus.DONE -> null
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> stringResource(R.string.detail_meta_ocr_running)
        OcrStatus.FAILED -> stringResource(R.string.detail_meta_ocr_failed)
        OcrStatus.NO_TEXT,
        OcrStatus.NONE -> stringResource(R.string.detail_meta_no_text)
        null -> null
    }
    return statusText ?: wordCountText.orEmpty()
}

/** The board's 60 dp action cells. */
private val OcrSheetActionMinHeight = BeamUi.space48 + BeamUi.space12

/** The display-size title wraps to a second line at large font rather than losing its end. */
private const val OcrSheetTitleMaxLines = 2

/** A long German label takes a third line at 200 % rather than losing its end; the cell grows. */
private const val OcrSheetActionLabelMaxLines = 3
