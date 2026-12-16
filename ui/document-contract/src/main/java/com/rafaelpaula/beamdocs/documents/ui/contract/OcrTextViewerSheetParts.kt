package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus

/** The recognized-text sheet's header and its Copy/Share toolbar, beside [OcrTextViewerSheetContent]. */
@Composable
internal fun DocumentTextPanelHeader(
    modifier: Modifier = Modifier,
    title: String,
    substatus: String,
    ocrStatus: OcrStatus?,
    palette: PostScanPalette
) {
    val isRecognized = ocrStatus == OcrStatus.DONE
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isRecognized) {
            Text(
                text = substatus,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textMuted,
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
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DocumentTextActionToolbar(
    plainText: String,
    palette: PostScanPalette,
    actions: OcrTextViewerActions,
    chrome: OcrTextViewerChrome,
    modifier: Modifier = Modifier
) {
    val hasText = plainText.isNotBlank()
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
        contentColor = palette.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                thickness = BeamUi.borderHairline,
                color = palette.borderSoft.copy(alpha = 0.7f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.bottomNavShellHeight)
                    .padding(horizontal = BeamUi.space20),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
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
        modifier = modifier.heightIn(min = BeamUi.bottomNavItemHeight),
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = BeamUi.space4, vertical = BeamUi.space4)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium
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
