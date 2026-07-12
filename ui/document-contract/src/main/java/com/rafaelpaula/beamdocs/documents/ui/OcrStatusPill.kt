package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

@Composable
fun OcrStatusPill(
    status: OcrStatus,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val data = when (status) {
        OcrStatus.NONE -> OcrStatusPillData(
            icon = BeamIcons.Ocr,
            contentColor = palette.textMuted,
            containerColor = palette.documentPillContainer,
            borderColor = palette.documentPillBorder,
            labelRes = R.string.ocr_status_none
        )
        OcrStatus.PENDING -> OcrStatusPillData(
            icon = BeamIcons.Processing,
            contentColor = palette.badgeProcessingContent,
            containerColor = palette.badgeProcessingContainer,
            borderColor = palette.borderSoft,
            labelRes = R.string.ocr_status_pending
        )
        OcrStatus.PROCESSING -> OcrStatusPillData(
            icon = BeamIcons.Processing,
            contentColor = palette.badgeProcessingContent,
            containerColor = palette.badgeProcessingContainer,
            borderColor = palette.borderSoft,
            labelRes = R.string.ocr_status_processing
        )
        OcrStatus.DONE -> OcrStatusPillData(
            icon = BeamIcons.Success,
            contentColor = palette.badgeSuccessContent,
            containerColor = palette.badgeSuccessContainer,
            borderColor = palette.borderSoft,
            labelRes = R.string.ocr_status_done
        )
        OcrStatus.NO_TEXT -> OcrStatusPillData(
            icon = BeamIcons.Warning,
            contentColor = palette.textMuted,
            containerColor = palette.documentPillContainer,
            borderColor = palette.documentPillBorder,
            labelRes = R.string.ocr_status_no_text
        )
        OcrStatus.FAILED -> OcrStatusPillData(
            icon = BeamIcons.Error,
            contentColor = palette.badgeErrorContent,
            containerColor = palette.badgeErrorContainer,
            borderColor = palette.borderSoft,
            labelRes = R.string.ocr_status_failed
        )
    }

    Surface(
        modifier = modifier.heightIn(min = BeamUi.statusChipHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = data.containerColor,
        border = BorderStroke(BeamUi.borderHairline, data.borderColor)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.chipPaddingHorizontal,
                vertical = BeamUi.chipPaddingVertical
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                data.icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm),
                tint = data.contentColor
            )
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = stringResource(data.labelRes),
                style = BeamType.statusLabel,
                color = data.contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal data class OcrStatusPillData(
    val icon: ImageVector,
    val contentColor: Color,
    val containerColor: Color,
    val borderColor: Color,
    val labelRes: Int
)
