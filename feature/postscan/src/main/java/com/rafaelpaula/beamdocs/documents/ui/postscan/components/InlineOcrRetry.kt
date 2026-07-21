package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

@Composable
internal fun InlineOcrRecovery(
    status: OcrStatus,
    hasReadableText: Boolean,
    onRetry: () -> Unit,
    onContinueManually: () -> Unit
) {
    val copy = ocrRecoveryCopy(status = status, hasReadableText = hasReadableText)
    val palette = BeamColors.current
    val isNoText = status == OcrStatus.NO_TEXT
    val containerColor = if (isNoText) palette.warningCont else palette.errorCont
    val iconColor = if (isNoText) palette.warning else palette.error

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Icon(
                    imageVector = if (isNoText) BeamIcons.Warning else BeamIcons.Error,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconMd),
                    tint = iconColor
                )
                Text(
                    text = stringResource(copy.titleRes),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(copy.bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.minTouchTarget),
                    contentPadding = PaddingValues(horizontal = BeamUi.space12, vertical = BeamUi.space8)
                ) {
                    Icon(
                        imageVector = BeamIcons.Processing,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                    Spacer(Modifier.width(BeamUi.space8))
                    Text(
                        text = stringResource(R.string.ocr_retry),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onContinueManually,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.minTouchTarget),
                    contentPadding = PaddingValues(horizontal = BeamUi.space12, vertical = BeamUi.space8)
                ) {
                    Text(
                        text = stringResource(R.string.ocr_continue_manually),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

internal data class OcrRecoveryCopy(
    val titleRes: Int,
    val bodyRes: Int
)

internal fun ocrRecoveryCopy(
    status: OcrStatus,
    hasReadableText: Boolean
): OcrRecoveryCopy = when (status) {
    OcrStatus.NO_TEXT -> OcrRecoveryCopy(
        titleRes = R.string.ocr_recovery_no_text_title,
        bodyRes = R.string.ocr_recovery_no_text_body
    )
    OcrStatus.FAILED -> {
        if (hasReadableText) {
            OcrRecoveryCopy(
                titleRes = R.string.ocr_recovery_partial_title,
                bodyRes = R.string.ocr_recovery_partial_body
            )
        } else {
            OcrRecoveryCopy(
                titleRes = R.string.ocr_recovery_failed_title,
                bodyRes = R.string.ocr_recovery_failed_body
            )
        }
    }
    else -> OcrRecoveryCopy(
        titleRes = R.string.ocr_status_failed,
        bodyRes = R.string.ocr_status_failed_body
    )
}
