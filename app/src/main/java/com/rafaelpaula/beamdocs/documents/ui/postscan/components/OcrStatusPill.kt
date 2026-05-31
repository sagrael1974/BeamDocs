package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

@Composable
internal fun OcrStatusPill(status: OcrStatus) {
    val palette = postScanPalette()
    val data = when (status) {
        OcrStatus.NONE -> OcrStatusPillData(Icons.Default.HourglassEmpty, palette.textMuted, R.string.ocr_status_none)
        OcrStatus.PENDING -> OcrStatusPillData(Icons.Default.HourglassEmpty, palette.primary, R.string.ocr_status_pending)
        OcrStatus.PROCESSING -> OcrStatusPillData(Icons.Default.Sync, palette.primary, R.string.ocr_status_processing)
        OcrStatus.DONE -> OcrStatusPillData(Icons.Default.Description, palette.primary, R.string.ocr_status_done)
        OcrStatus.NO_TEXT -> OcrStatusPillData(Icons.Default.Error, palette.textMuted, R.string.ocr_status_no_text)
        OcrStatus.FAILED -> OcrStatusPillData(Icons.Default.Error, palette.danger, R.string.ocr_status_failed)
    }

    Surface(
        modifier = Modifier.heightIn(min = BeamUi.statusChipHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = when (status) {
            OcrStatus.DONE -> palette.primaryCont
            OcrStatus.FAILED -> palette.dangerCont
            else -> data.color.copy(alpha = 0.1f)
        },
        border = BorderStroke(BeamUi.borderThin, data.color.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.chipPaddingHorizontal,
                vertical = BeamUi.chipPaddingVertical
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status == OcrStatus.PROCESSING) {
                CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconSm), strokeWidth = BeamUi.borderThin * 2)
            } else {
                Icon(data.icon, contentDescription = null, modifier = Modifier.size(BeamUi.iconSm), tint = data.color)
            }
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = stringResource(data.labelRes),
                style = BeamType.statusLabel,
                color = data.color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal data class OcrStatusPillData(
    val icon: ImageVector,
    val color: Color,
    val labelRes: Int
)
